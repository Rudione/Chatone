package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.RewardQueueApi
import io.rudione.chatone.data.remote.TwitchPubSubClient
import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.domain.rewards.QueueFailure
import io.rudione.chatone.domain.rewards.QueueOrder
import io.rudione.chatone.domain.rewards.QueueOverview
import io.rudione.chatone.domain.rewards.QueuePage
import io.rudione.chatone.domain.rewards.QueueRedemption
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.domain.rewards.QueueUser
import io.rudione.chatone.domain.rewards.RewardQueueException
import io.rudione.chatone.domain.rewards.RewardQueueSignal
import io.rudione.chatone.util.Result
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface RewardQueueGateway {
    val signals: Flow<RewardQueueSignal>
    val pendingCounts: StateFlow<Map<String, Int>>
    suspend fun overview(channelId: String, channelLogin: String): Result<QueueOverview>
    suspend fun page(channelId: String, channelLogin: String, rewardId: String?, order: QueueOrder, cursor: String?): Result<QueuePage>
    suspend fun resolve(channelId: String, ids: Collection<String>, resolution: QueueResolution): Result<Unit>
    suspend fun resolveAll(channelId: String, rewardId: String?, resolution: QueueResolution): Result<Unit>
}

class RewardQueueRepository(
    private val api: RewardQueueApi,
    pubSub: TwitchPubSubClient,
    private val sessions: ViewerSessionProvider,
    scope: CoroutineScope
) : RewardQueueGateway {

    private val echoes = LinkedHashSet<String>()
    private val echoLock = Mutex()
    private val _pendingCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val pendingCounts: StateFlow<Map<String, Int>> = _pendingCounts.asStateFlow()

    override val signals: Flow<RewardQueueSignal> = pubSub.events.mapNotNull { event ->
        when (event) {
            is IrcEvent.RewardRedeemed -> event.redemption.takeIf { it.queued && it.channelId.isNotBlank() }?.let { redemption ->
                RewardQueueSignal.Redeemed(
                    channelId = redemption.channelId,
                    redemption = QueueRedemption(
                        id = redemption.id,
                        rewardId = redemption.rewardId,
                        rewardTitle = redemption.rewardTitle,
                        user = QueueUser(redemption.userId, redemption.login, redemption.displayName, null),
                        input = redemption.userInput?.takeIf { it.isNotBlank() },
                        redeemedAtMs = redemption.redeemedAtMs
                    )
                )
            }
            is IrcEvent.RedemptionResolved -> RewardQueueSignal.Resolved(event.channelId, setOf(event.redemptionId))
            else -> null
        }
    }

    init {
        scope.launch {
            signals.collect { signal ->
                val delta = when (signal) {
                    is RewardQueueSignal.Redeemed -> 1
                    is RewardQueueSignal.Resolved -> -echoLock.withLock { signal.redemptionIds.count { !echoes.remove(it) } }
                }
                shift(signal.channelId, delta)
            }
        }
    }

    override suspend fun overview(channelId: String, channelLogin: String): Result<QueueOverview> {
        val token = sessions.current()?.gqlToken ?: return noAccount()
        val result = api.overview(channelLogin, channelId, token)
        if (result is Result.Success) _pendingCounts.update { it + (channelId to result.data.totalPending) }
        return result
    }

    override suspend fun page(
        channelId: String,
        channelLogin: String,
        rewardId: String?,
        order: QueueOrder,
        cursor: String?
    ): Result<QueuePage> {
        val token = sessions.current()?.gqlToken ?: return noAccount()
        return api.page(channelLogin, channelId, rewardId, order, cursor, token)
    }

    override suspend fun resolve(channelId: String, ids: Collection<String>, resolution: QueueResolution): Result<Unit> {
        val token = sessions.current()?.gqlToken ?: return noAccount()
        val result = api.resolve(channelId, ids, resolution, token)
        if (result is Result.Success) {
            echoLock.withLock {
                echoes += ids
                while (echoes.size > ECHO_MEMORY) echoes.remove(echoes.first())
            }
            shift(channelId, -ids.size)
        }
        return result
    }

    override suspend fun resolveAll(channelId: String, rewardId: String?, resolution: QueueResolution): Result<Unit> {
        val token = sessions.current()?.gqlToken ?: return noAccount()
        return api.resolveAll(channelId, rewardId, resolution, token)
    }

    private fun shift(channelId: String, delta: Int) {
        _pendingCounts.update { counts ->
            val current = counts[channelId] ?: return@update counts
            counts + (channelId to (current + delta).coerceAtLeast(0))
        }
    }

    private fun <T> noAccount(): Result<T> = Result.Error(RewardQueueException(QueueFailure.NO_ACCESS, "No account"))

    private companion object {
        const val ECHO_MEMORY = 512
    }
}
