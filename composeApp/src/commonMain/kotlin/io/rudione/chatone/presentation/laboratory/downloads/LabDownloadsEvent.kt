package io.rudione.chatone.presentation.laboratory.downloads

import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.domain.download.DownloadKindFilter
import kotlinx.datetime.LocalDate

sealed interface LabDownloadsEvent : UiEvent {
    data class SelectKind(val kind: DownloadKindFilter) : LabDownloadsEvent
    data class SelectDay(val day: LocalDate?) : LabDownloadsEvent
    data class Open(val id: String) : LabDownloadsEvent
    data class Cancel(val id: String) : LabDownloadsEvent
    data class Retry(val id: String) : LabDownloadsEvent
    data class AskDelete(val id: String) : LabDownloadsEvent
    data object ConfirmDelete : LabDownloadsEvent
    data object DismissDelete : LabDownloadsEvent
}
