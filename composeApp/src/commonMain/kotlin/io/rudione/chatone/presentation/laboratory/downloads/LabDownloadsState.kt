package io.rudione.chatone.presentation.laboratory.downloads

import androidx.compose.runtime.Immutable
import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.download.DownloadKindFilter
import io.rudione.chatone.domain.download.MediaDownload
import kotlinx.datetime.LocalDate

@Immutable
data class LabDownloadsState(
    val visible: List<MediaDownload> = emptyList(),
    val kind: DownloadKindFilter = DownloadKindFilter.ALL,
    val day: LocalDate? = null,
    val days: List<LocalDate> = emptyList(),
    val counts: Map<DownloadKindFilter, Int> = emptyMap(),
    val totalBytes: Long = 0L,
    val hasAny: Boolean = false,
    val confirmDelete: MediaDownload? = null
) : UiState
