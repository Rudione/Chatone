package io.rudione.chatone.domain.rewards

data class QueueReward(
    val id: String,
    val title: String,
    val prompt: String,
    val cost: Int,
    val backgroundColor: Long?,
    val imageUrl: String?,
    val pending: Int,
    val capped: Boolean,
    val paused: Boolean,
    val enabled: Boolean
)

data class QueueOverview(
    val rewards: List<QueueReward>,
    val totalPending: Int,
    val capped: Boolean
)

data class QueueUser(
    val id: String,
    val login: String,
    val displayName: String,
    val color: String?
) {
    val label: String get() = displayName.ifBlank { login }
}

data class QueueRedemption(
    val id: String,
    val rewardId: String,
    val rewardTitle: String,
    val user: QueueUser,
    val input: String?,
    val redeemedAtMs: Long
)

data class QueuePage(val items: List<QueueRedemption>, val cursor: String?, val hasMore: Boolean)

enum class QueueResolution { COMPLETE, REJECT }

enum class QueueOrder { OLDEST, NEWEST }

enum class QueueFailure { NO_ACCESS, NETWORK, UNKNOWN }

class RewardQueueException(val failure: QueueFailure, message: String?) : Exception(message)

data class QueueFilter(
    val rewardId: String? = null,
    val query: String = "",
    val withTextOnly: Boolean = false,
    val userId: String? = null,
    val order: QueueOrder = QueueOrder.OLDEST
) {
    val narrowed: Boolean get() = query.isNotBlank() || withTextOnly || userId != null

    fun matches(item: QueueRedemption): Boolean {
        if (rewardId != null && item.rewardId != rewardId) return false
        if (userId != null && item.user.id != userId) return false
        if (withTextOnly && item.input.isNullOrBlank()) return false
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return item.user.login.contains(needle, ignoreCase = true) ||
            item.user.displayName.contains(needle, ignoreCase = true) ||
            item.rewardTitle.contains(needle, ignoreCase = true) ||
            item.input?.contains(needle, ignoreCase = true) == true
    }
}

sealed interface RewardQueueSignal {
    val channelId: String

    data class Redeemed(override val channelId: String, val redemption: QueueRedemption) : RewardQueueSignal

    data class Resolved(override val channelId: String, val redemptionIds: Set<String>) : RewardQueueSignal
}

object RewardQueueReducer {

    fun merge(current: List<QueueRedemption>, incoming: List<QueueRedemption>, order: QueueOrder): List<QueueRedemption> {
        if (incoming.isEmpty()) return current
        val byId = LinkedHashMap<String, QueueRedemption>(current.size + incoming.size)
        current.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return sorted(byId.values, order)
    }

    fun sorted(items: Collection<QueueRedemption>, order: QueueOrder): List<QueueRedemption> = when (order) {
        QueueOrder.OLDEST -> items.sortedBy { it.redeemedAtMs }
        QueueOrder.NEWEST -> items.sortedByDescending { it.redeemedAtMs }
    }

    fun withoutIds(items: List<QueueRedemption>, ids: Set<String>): List<QueueRedemption> =
        if (ids.isEmpty()) items else items.filter { it.id !in ids }

    fun adjustCounts(overview: QueueOverview?, deltas: Map<String, Int>): QueueOverview? {
        if (overview == null || deltas.isEmpty()) return overview
        val rewards = overview.rewards.map { reward ->
            val delta = deltas[reward.id] ?: return@map reward
            reward.copy(pending = (reward.pending + delta).coerceAtLeast(0))
        }
        return overview.copy(rewards = rewards, totalPending = rewards.sumOf { it.pending })
    }
}
