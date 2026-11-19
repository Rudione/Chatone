package io.rudione.chatone.domain.points

interface RedemptionLog {
    fun record(redemption: RewardRedemption)
    fun recent(channelId: String, sinceMs: Long): List<RewardRedemption>
}

object RedemptionBackfill {
    const val WINDOW_MS = 24L * 60 * 60 * 1000

    fun select(
        candidates: List<RewardRedemption>,
        sinceMs: Long,
        knownIds: Set<String>
    ): List<RewardRedemption> {
        val seen = HashSet<String>()
        return candidates
            .asSequence()
            .filter { it.id.isNotBlank() && !it.carriesChatMessage && it.redeemedAtMs >= sinceMs }
            .filter { it.id !in knownIds && seen.add(it.id) }
            .sortedBy { it.redeemedAtMs }
            .toList()
    }
}
