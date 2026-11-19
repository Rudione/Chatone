package io.rudione.chatone.domain.laboratory.badges

import androidx.compose.runtime.Immutable

enum class BadgeMethod { WATCH, SUBSCRIBE, GIFT, CLIP, BITS, EVENT, TURBO }

enum class BadgeCost { FREE, PAID, MIXED, UNKNOWN }

enum class BadgeFilter { ALL, FREE, PAID, ENDING_SOON, MISSING }

@Immutable
data class AvailableBadge(
    val setId: String,
    val version: String,
    val title: String,
    val description: String,
    val imageUrl: String?,
    val methods: List<BadgeMethod>,
    val cost: BadgeCost,
    val categoryName: String?,
    val startsAtMs: Long?,
    val endsAtMs: Long?,
    val collectors: Long?,
    val watchMinutes: Int?,
    val owned: Boolean = false
) {
    val key: String get() = "$setId/$version"
}
