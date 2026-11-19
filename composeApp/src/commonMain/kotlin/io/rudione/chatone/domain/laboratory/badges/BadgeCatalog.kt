package io.rudione.chatone.domain.laboratory.badges

object BadgeCatalog {
    const val ENDING_SOON_MS = 3L * 24 * 60 * 60 * 1000

    private val MINUTES = Regex("""(\d{1,4})\s*(?:minutes?|mins?)\b""", RegexOption.IGNORE_CASE)
    private val HOURS = Regex("""(\d{1,2})\s*hours?\b""", RegexOption.IGNORE_CASE)
    private val ONE_HOUR = Regex("""\b(?:an|one)\s+hour\b""", RegexOption.IGNORE_CASE)

    fun watchMinutes(description: String): Int? {
        MINUTES.find(description)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        HOURS.find(description)?.groupValues?.get(1)?.toIntOrNull()?.let { return it * 60 }
        return if (ONE_HOUR.containsMatchIn(description)) 60 else null
    }

    fun methodOf(raw: String): BadgeMethod? = when (raw.trim().lowercase()) {
        "watch" -> BadgeMethod.WATCH
        "subscribe" -> BadgeMethod.SUBSCRIBE
        "gift subs", "gift" -> BadgeMethod.GIFT
        "clip" -> BadgeMethod.CLIP
        "bits" -> BadgeMethod.BITS
        "twitchcon" -> BadgeMethod.EVENT
        "turbo" -> BadgeMethod.TURBO
        else -> null
    }

    fun costOf(raw: List<String>): BadgeCost {
        val values = raw.map { it.trim().lowercase() }.toSet()
        val free = "free" in values
        val paid = "paid" in values
        return when {
            free && paid -> BadgeCost.MIXED
            free -> BadgeCost.FREE
            paid -> BadgeCost.PAID
            else -> BadgeCost.UNKNOWN
        }
    }

    fun endingSoon(badge: AvailableBadge, nowMs: Long): Boolean {
        val ends = badge.endsAtMs ?: return false
        return ends > nowMs && ends - nowMs <= ENDING_SOON_MS
    }

    fun apply(badges: List<AvailableBadge>, filter: BadgeFilter, nowMs: Long): List<AvailableBadge> {
        val active = badges.filter { badge -> badge.endsAtMs == null || badge.endsAtMs > nowMs }
        val filtered = when (filter) {
            BadgeFilter.ALL -> active
            BadgeFilter.FREE -> active.filter { it.cost == BadgeCost.FREE || it.cost == BadgeCost.MIXED }
            BadgeFilter.PAID -> active.filter { it.cost == BadgeCost.PAID || it.cost == BadgeCost.MIXED }
            BadgeFilter.ENDING_SOON -> active.filter { endingSoon(it, nowMs) }
            BadgeFilter.MISSING -> active.filter { !it.owned }
        }
        return filtered.sortedWith(
            compareBy<AvailableBadge> { it.owned }
                .thenBy { it.endsAtMs ?: Long.MAX_VALUE }
                .thenByDescending { it.collectors ?: 0L }
                .thenBy { it.title.lowercase() }
        )
    }

    fun withOwned(badges: List<AvailableBadge>, ownedKeys: Set<String>): List<AvailableBadge> =
        if (ownedKeys.isEmpty()) badges else badges.map { badge ->
            val owned = "${badge.setId}/${badge.version}" in ownedKeys
            if (owned == badge.owned) badge else badge.copy(owned = owned)
        }
}
