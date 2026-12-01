package io.rudione.chatone.data.platform.rewards

import kotlinx.atomicfu.atomic
import kotlin.time.Clock
import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.rewards.ChannelReward
import io.rudione.chatone.domain.platform.rewards.ChannelRewards
import io.rudione.chatone.domain.platform.rewards.RewardRedemption
import io.rudione.chatone.domain.rewards.QueueFailure
import io.rudione.chatone.domain.rewards.QueueOrder
import io.rudione.chatone.domain.rewards.QueueOverview
import io.rudione.chatone.domain.rewards.QueuePage
import io.rudione.chatone.domain.rewards.QueueRedemption
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.domain.rewards.QueueReward
import io.rudione.chatone.domain.rewards.QueueUser
import io.rudione.chatone.domain.rewards.RewardQueueException
import io.rudione.chatone.util.Result
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PlatformRewardQueue(
    private val registry: PlatformRegistry,
    private val accounts: PlatformAccountRepository,
    private val nowMs: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private class Manageable(val owner: AccountRef, val atMs: Long, val ids: Set<String>)

    private val manageable = atomic<Manageable?>(null)
    private val _pendingCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val pendingCounts: StateFlow<Map<String, Int>> = _pendingCounts.asStateFlow()

    suspend fun overview(channelId: String): Result<QueueOverview> {
        val (owner, rewards) = access(channelId) ?: return noAccess()
        val list = when (val result = rewards.rewards(owner)) {
            is PlatformOutcome.Success -> result.value.filter { it.manageable }
            is PlatformOutcome.Failure -> return failure(result.failure)
        }
        manageable.value = Manageable(owner, nowMs(), list.mapTo(HashSet()) { it.id })
        val counts = HashMap<String, Int>()
        var cursor: String? = null
        var pages = 0
        do {
            val page = when (val result = rewards.pending(owner, null, cursor)) {
                is PlatformOutcome.Success -> result.value
                is PlatformOutcome.Failure -> return failure(result.failure)
            }
            page.items.forEach { counts[it.rewardId] = (counts[it.rewardId] ?: 0) + 1 }
            cursor = page.cursor
            pages++
        } while (cursor != null && pages < MAX_COUNT_PAGES)
        val capped = cursor != null
        val queueRewards = list.map { it.toQueueReward(counts[it.id] ?: 0, capped) }
        val total = queueRewards.sumOf { it.pending }
        _pendingCounts.update { it + (channelId to total) }
        return Result.Success(QueueOverview(queueRewards, total, capped))
    }

    suspend fun page(channelId: String, rewardId: String?, order: QueueOrder, cursor: String?): Result<QueuePage> {
        val (owner, rewards) = access(channelId) ?: return noAccess()
        val manageable = manageableIds(owner, rewards) ?: return noAccess()
        return when (val result = rewards.pending(owner, rewardId, cursor)) {
            is PlatformOutcome.Failure -> failure(result.failure)
            is PlatformOutcome.Success -> {
                val items = result.value.items.filter { it.rewardId in manageable }.map { it.toQueueRedemption() }
                val sorted = if (order == QueueOrder.OLDEST) items.sortedBy { it.redeemedAtMs } else items.sortedByDescending { it.redeemedAtMs }
                Result.Success(QueuePage(sorted, result.value.cursor, result.value.cursor != null))
            }
        }
    }

    suspend fun resolve(channelId: String, ids: Collection<String>, resolution: QueueResolution): Result<Unit> {
        val (owner, rewards) = access(channelId) ?: return noAccess()
        val unique = ids.distinct()
        if (unique.isEmpty()) return Result.Success(Unit)
        var resolved = 0
        for (chunk in unique.chunked(rewards.maxResolveBatch)) {
            when (val result = rewards.resolve(owner, chunk, accept = resolution == QueueResolution.COMPLETE)) {
                is PlatformOutcome.Success -> resolved += chunk.size - result.value.size
                is PlatformOutcome.Failure -> {
                    shift(channelId, -resolved)
                    return failure(result.failure)
                }
            }
        }
        shift(channelId, -resolved)
        return if (resolved == 0) Result.Error(RewardQueueException(QueueFailure.UNKNOWN, "Nothing resolved")) else Result.Success(Unit)
    }

    suspend fun resolveAll(channelId: String, rewardId: String?, resolution: QueueResolution): Result<Unit> {
        val (owner, rewards) = access(channelId) ?: return noAccess()
        val manageable = manageableIds(owner, rewards) ?: return noAccess()
        val ids = ArrayList<String>()
        var cursor: String? = null
        var pages = 0
        do {
            val page = when (val result = rewards.pending(owner, rewardId, cursor)) {
                is PlatformOutcome.Success -> result.value
                is PlatformOutcome.Failure -> return failure(result.failure)
            }
            page.items.filter { it.rewardId in manageable }.mapTo(ids) { it.id }
            cursor = page.cursor
            pages++
        } while (cursor != null && pages < MAX_RESOLVE_PAGES)
        return if (ids.isEmpty()) Result.Success(Unit) else resolve(channelId, ids, resolution)
    }

    private fun access(channelId: String): Pair<AccountRef, ChannelRewards>? =
        registry.rewardOwner(accounts, channelId)?.let { it.account to it.rewards }

    private suspend fun manageableIds(owner: AccountRef, rewards: ChannelRewards): Set<String>? {
        manageable.value?.takeIf { it.owner == owner && nowMs() - it.atMs < MANAGEABLE_TTL_MS }?.let { return it.ids }
        val ids = (rewards.rewards(owner) as? PlatformOutcome.Success)?.value?.filter { it.manageable }?.mapTo(HashSet()) { it.id } ?: return null
        manageable.value = Manageable(owner, nowMs(), ids)
        return ids
    }

    private fun shift(channelId: String, delta: Int) {
        if (delta == 0) return
        _pendingCounts.update { counts ->
            val current = counts[channelId] ?: return@update counts
            counts + (channelId to (current + delta).coerceAtLeast(0))
        }
    }

    private fun ChannelReward.toQueueReward(pending: Int, capped: Boolean) = QueueReward(
        id = id,
        title = title,
        prompt = description,
        cost = cost.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        backgroundColor = backgroundColor,
        imageUrl = null,
        pending = pending,
        capped = capped,
        paused = paused,
        enabled = enabled
    )

    private fun RewardRedemption.toQueueRedemption() = QueueRedemption(
        id = id,
        rewardId = rewardId,
        rewardTitle = rewardTitle,
        user = QueueUser(user.userId, user.login, user.displayName, user.color),
        input = input,
        redeemedAtMs = redeemedAtMs
    )

    private fun <T> noAccess(): Result<T> = Result.Error(RewardQueueException(QueueFailure.NO_ACCESS, "No owner account"))

    private fun <T> failure(failure: PlatformFailure): Result<T> = Result.Error(
        RewardQueueException(
            when (failure) {
                PlatformFailure.Network, is PlatformFailure.RateLimited -> QueueFailure.NETWORK
                PlatformFailure.Unauthorized, PlatformFailure.Forbidden -> QueueFailure.NO_ACCESS
                else -> QueueFailure.UNKNOWN
            },
            failure::class.simpleName
        )
    )

    private companion object {
        const val MAX_COUNT_PAGES = 4
        const val MAX_RESOLVE_PAGES = 20
        const val MANAGEABLE_TTL_MS = 60_000L
    }
}
