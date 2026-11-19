package io.rudione.chatone.presentation.laboratory.badges

import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.laboratory.badges.AvailableBadge
import io.rudione.chatone.domain.laboratory.badges.BadgeFilter

data class LabBadgesState(
    val all: List<AvailableBadge> = emptyList(),
    val visible: List<AvailableBadge> = emptyList(),
    val counts: Map<BadgeFilter, Int> = emptyMap(),
    val filter: BadgeFilter = BadgeFilter.ALL,
    val expanded: Set<String> = emptySet(),
    val loading: Boolean = true,
    val failed: Boolean = false,
    val nowMs: Long = 0L
) : UiState
