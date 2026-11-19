package io.rudione.chatone.presentation.chat.drops

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.drops.DropRewardEvent

@Immutable
data class DropNotice(
    val event: DropRewardEvent,
    val seq: Long,
    val popupVisible: Boolean,
    val claiming: Boolean = false
) {
    val ready: Boolean get() = event.ready
}

@Immutable
data class DropsBadge(val available: Int = 0, val claimable: Int = 0)
