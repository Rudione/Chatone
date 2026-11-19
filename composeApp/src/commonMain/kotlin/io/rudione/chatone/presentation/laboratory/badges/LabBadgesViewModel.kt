package io.rudione.chatone.presentation.laboratory.badges

import androidx.lifecycle.viewModelScope
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.repository.AvailableBadgesGateway
import io.rudione.chatone.domain.laboratory.badges.BadgeCatalog
import io.rudione.chatone.domain.laboratory.badges.BadgeFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.Clock

class LabBadgesViewModel(
    private val gateway: AvailableBadgesGateway,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : BaseViewModel<LabBadgesState, LabBadgesEvent, LabBadgesEffect>(LabBadgesState()) {

    private var loadJob: Job? = null

    init {
        subscribeToEvents()
        load(force = false)
    }

    override suspend fun onEvent(event: LabBadgesEvent) {
        when (event) {
            is LabBadgesEvent.SelectFilter -> update { reduce(it.copy(filter = event.filter, expanded = emptySet())) }
            is LabBadgesEvent.Toggle -> update { state ->
                state.copy(expanded = if (event.key in state.expanded) state.expanded - event.key else state.expanded + event.key)
            }
            LabBadgesEvent.Refresh -> load(force = true)
        }
    }

    private fun load(force: Boolean) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            update { it.copy(loading = it.all.isEmpty(), failed = false) }
            val badges = gateway.load(force)
            update { state ->
                if (badges == null) state.copy(loading = false, failed = state.all.isEmpty())
                else reduce(state.copy(all = badges, loading = false, failed = false))
            }
        }
    }

    private fun reduce(state: LabBadgesState): LabBadgesState {
        val time = now()
        return state.copy(
            visible = BadgeCatalog.apply(state.all, state.filter, time),
            counts = BadgeFilter.entries.associateWith { filter -> BadgeCatalog.apply(state.all, filter, time).size },
            nowMs = time
        )
    }
}
