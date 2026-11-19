package io.rudione.chatone.presentation.drops

import io.rudione.chatone.base.UiEvent

sealed interface DropsEvent : UiEvent {
    data object Refresh : DropsEvent
    data class Claim(val dropId: String) : DropsEvent
    data class Toggle(val campaignId: String) : DropsEvent
}
