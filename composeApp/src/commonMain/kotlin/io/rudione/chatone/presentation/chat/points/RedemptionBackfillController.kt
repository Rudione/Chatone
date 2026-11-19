package io.rudione.chatone.presentation.chat.points

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.repository.RewardQueueGateway
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.points.RedemptionBackfill
import io.rudione.chatone.domain.points.RedemptionLog
import io.rudione.chatone.domain.points.RewardRedemption
import io.rudione.chatone.domain.rewards.QueueOrder
import io.rudione.chatone.domain.rewards.QueueRedemption
import io.rudione.chatone.presentation.chat.ChatState
import io.rudione.chatone.util.Result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.Clock

internal class RedemptionBackfillController(
    private val scope: CoroutineScope,
    private val log: RedemptionLog,
    private val queue: RewardQueueGateway,
    private val getState: () -> ChatState,
    private val publish: (channelLogin: String, redemptions: List<RewardRedemption>) -> Unit,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private var queueJob: Job? = null

    fun record(redemption: RewardRedemption) = log.record(redemption)

    fun restoreFromLog(channelLogin: String) {
        val state = getState()
        if (!state.channelLogin.equals(channelLogin, ignoreCase = true) || state.channelId.isEmpty()) return
        val since = windowStart(state)
        val picks = RedemptionBackfill.select(log.recent(state.channelId, since), since, knownIds(state))
        if (picks.isNotEmpty()) publish(state.channelLogin, picks)
    }

    fun restoreFromQueue() {
        val state = getState()
        if (!state.canModerate || state.channelId.isEmpty() || state.channelLogin.isEmpty()) return
        queueJob?.cancel()
        queueJob = scope.launch {
            val page = try {
                queue.page(state.channelId, state.channelLogin, rewardId = null, order = QueueOrder.NEWEST, cursor = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Napier.w("Reward queue backfill failed: ${e::class.simpleName}", tag = TAG)
                return@launch
            }
            val items = (page as? Result.Success)?.data?.items ?: return@launch
            val current = getState()
            if (current.channelId != state.channelId) return@launch
            val since = windowStart(current)
            val picks = RedemptionBackfill.select(items.map { it.toRedemption(current.channelId) }, since, knownIds(current))
            if (picks.isEmpty()) return@launch
            picks.forEach(log::record)
            publish(current.channelLogin, picks)
        }
    }

    fun reset() {
        queueJob?.cancel()
        queueJob = null
    }

    private fun windowStart(state: ChatState): Long {
        val floor = now() - RedemptionBackfill.WINDOW_MS
        val oldest = state.messages.firstOrNull()?.timestamp ?: return floor
        return maxOf(floor, oldest)
    }

    private fun knownIds(state: ChatState): Set<String> = state.messages.mapNotNullTo(HashSet()) { message ->
        (message as? DisplayMessage.RewardRedemptionMsg)?.id?.removePrefix(MESSAGE_PREFIX)
    }

    private fun QueueRedemption.toRedemption(channelId: String): RewardRedemption {
        val reward = getState().channelRewards.firstOrNull { it.id == rewardId }
        return RewardRedemption(
            id = id,
            channelId = channelId,
            rewardId = rewardId,
            rewardTitle = rewardTitle.ifBlank { reward?.title.orEmpty() },
            cost = reward?.cost ?: 0L,
            userId = user.id,
            login = user.login,
            displayName = user.label,
            userInput = input,
            redeemedAtMs = redeemedAtMs,
            imageUrl = reward?.imageUrl,
            backgroundColor = reward?.backgroundColor,
            queued = true
        )
    }

    companion object {
        const val MESSAGE_PREFIX = "reward_"
        private const val TAG = "RedemptionBackfill"
    }
}
