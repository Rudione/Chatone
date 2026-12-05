package io.rudione.chatone.presentation.laboratory.downloads

import io.rudione.chatone.base.UIEffect

sealed interface LabDownloadsEffect : UIEffect {
    data class Open(val id: String) : LabDownloadsEffect
}
