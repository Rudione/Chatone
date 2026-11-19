package io.rudione.chatone.presentation.drops

import io.rudione.chatone.base.UIEffect
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.UiText

sealed interface DropsEffect : UIEffect {
    data class Toast(val message: UiText, val tone: ToastTone) : DropsEffect
}
