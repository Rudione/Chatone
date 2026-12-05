package io.rudione.chatone.presentation.laboratory.downloads

import androidx.lifecycle.viewModelScope
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.domain.download.DownloadKindFilter
import io.rudione.chatone.domain.download.DownloadLibrary
import io.rudione.chatone.domain.download.MediaDownload
import io.rudione.chatone.domain.download.MediaDownloads
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class LabDownloadsViewModel(
    private val downloads: MediaDownloads,
    private val zone: () -> TimeZone = { TimeZone.currentSystemDefault() }
) : BaseViewModel<LabDownloadsState, LabDownloadsEvent, LabDownloadsEffect>(LabDownloadsState()) {

    private val filter = MutableStateFlow(Filter(DownloadKindFilter.ALL, null))

    init {
        subscribeToEvents()
        viewModelScope.launch {
            combine(downloads.items, filter, ::Snapshot).collect { snapshot -> update { reduce(it, snapshot) } }
        }
    }

    override suspend fun onEvent(event: LabDownloadsEvent) {
        when (event) {
            is LabDownloadsEvent.SelectKind -> filter.value = Filter(event.kind, null)
            is LabDownloadsEvent.SelectDay -> filter.value = filter.value.copy(day = event.day)
            is LabDownloadsEvent.Open -> downloads.find(event.id)?.takeIf { it.playable }?.let { sendEffect(LabDownloadsEffect.Open(it.id)) }
            is LabDownloadsEvent.Cancel -> downloads.cancel(event.id)
            is LabDownloadsEvent.Retry -> downloads.retry(event.id)
            is LabDownloadsEvent.AskDelete -> update { it.copy(confirmDelete = downloads.find(event.id)) }
            LabDownloadsEvent.ConfirmDelete -> {
                state.value.confirmDelete?.let { downloads.delete(it.id) }
                update { it.copy(confirmDelete = null) }
            }
            LabDownloadsEvent.DismissDelete -> update { it.copy(confirmDelete = null) }
        }
    }

    private fun reduce(state: LabDownloadsState, snapshot: Snapshot): LabDownloadsState {
        val zone = zone()
        val items = snapshot.items
        val days = DownloadLibrary.days(items, snapshot.filter.kind, zone)
        val day = snapshot.filter.day?.takeIf { it in days }
        return state.copy(
            visible = DownloadLibrary.visible(items, snapshot.filter.kind, day, zone),
            kind = snapshot.filter.kind,
            day = day,
            days = days,
            counts = DownloadLibrary.counts(items),
            totalBytes = DownloadLibrary.totalBytes(items),
            hasAny = items.isNotEmpty()
        )
    }

    private data class Filter(val kind: DownloadKindFilter, val day: LocalDate?)

    private class Snapshot(val items: List<MediaDownload>, val filter: Filter)
}
