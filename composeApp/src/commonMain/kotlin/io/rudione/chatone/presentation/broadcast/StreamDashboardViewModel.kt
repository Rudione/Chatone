package io.rudione.chatone.presentation.broadcast

import androidx.lifecycle.viewModelScope
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_error_access
import chatone.composeapp.generated.resources.stream_dashboard_error_forbidden
import chatone.composeapp.generated.resources.stream_dashboard_error_frequent
import chatone.composeapp.generated.resources.stream_dashboard_error_invalid
import chatone.composeapp.generated.resources.stream_dashboard_error_network
import chatone.composeapp.generated.resources.stream_dashboard_marker_done
import chatone.composeapp.generated.resources.stream_dashboard_marker_failed
import chatone.composeapp.generated.resources.stream_dashboard_saved
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.domain.broadcast.BroadcastGateway
import io.rudione.chatone.domain.broadcast.BroadcastLanguages
import io.rudione.chatone.domain.broadcast.BroadcastLoad
import io.rudione.chatone.domain.broadcast.BroadcastRules
import io.rudione.chatone.domain.broadcast.BroadcastSettings
import io.rudione.chatone.domain.broadcast.BroadcastWrite
import io.rudione.chatone.domain.broadcast.BroadcastWriteFailure
import io.rudione.chatone.domain.broadcast.TagAddition
import io.rudione.chatone.domain.broadcast.apply
import io.rudione.chatone.domain.broadcast.applyChanges
import io.rudione.chatone.domain.broadcast.rebase
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.uiText
import io.rudione.chatone.util.link.TwitchLinks
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class StreamDashboardViewModel(
    channelId: String,
    channelLogin: String,
    private val gateway: BroadcastGateway
) : BaseViewModel<StreamDashboardState, StreamDashboardEvent, StreamDashboardEffect>(
    StreamDashboardState(channelId = channelId, channelLogin = channelLogin)
) {
    private val channel = channelId
    private var searchJob: Job? = null
    private var loadJob: Job? = null

    init {
        subscribeToEvents()
        load(quiet = false)
        observeLive(channelLogin)
        observeUpdates()
    }

    override suspend fun onEvent(event: StreamDashboardEvent) {
        when (event) {
            is StreamDashboardEvent.EditTitle -> editDraft { it.copy(title = BroadcastRules.cleanTitle(event.value)) }
            is StreamDashboardEvent.SearchCategory -> search(event.query)
            is StreamDashboardEvent.PickCategory -> {
                searchJob?.cancel()
                update { it.copy(categoryQuery = "", categoryResults = emptyList(), searching = false) }
                editDraft { it.copy(category = event.category) }
            }
            is StreamDashboardEvent.EditTagInput -> update {
                it.copy(tagInput = event.value.take(BroadcastRules.MAX_TAG_LENGTH + 1), tagHint = null)
            }
            StreamDashboardEvent.AddTag -> addTag()
            is StreamDashboardEvent.RemoveTag -> editDraft { draft ->
                draft.copy(tags = draft.tags.filterNot { it.equals(event.tag, ignoreCase = true) })
            }
            is StreamDashboardEvent.PickLanguage -> if (BroadcastLanguages.isSupported(event.code)) {
                editDraft { it.copy(language = event.code) }
            }
            is StreamDashboardEvent.ToggleLabel -> editDraft { draft ->
                draft.copy(labels = if (event.label in draft.labels) draft.labels - event.label else draft.labels + event.label)
            }
            is StreamDashboardEvent.SetBranded -> editDraft { it.copy(brandedContent = event.value) }
            is StreamDashboardEvent.EditMarker -> update { it.copy(markerText = BroadcastRules.cleanMarker(event.value)) }
            StreamDashboardEvent.PlaceMarker -> placeMarker()
            StreamDashboardEvent.Reset -> update { it.copy(draft = it.base, tagInput = "", tagHint = null) }
            StreamDashboardEvent.Save -> save()
            StreamDashboardEvent.Retry -> load(quiet = false)
        }
    }

    private fun editDraft(transform: (BroadcastSettings) -> BroadcastSettings) {
        update { state -> state.draft?.let { state.copy(draft = transform(it)) } ?: state }
    }

    private fun load(quiet: Boolean) {
        loadJob?.cancel()
        if (!quiet) update { it.copy(phase = DashboardPhase.LOADING) }
        loadJob = viewModelScope.launch {
            when (val result = gateway.load(channel)) {
                is BroadcastLoad.Loaded -> update { state ->
                    val oldBase = state.base
                    val draft = state.draft
                    state.copy(
                        phase = DashboardPhase.READY,
                        denial = null,
                        base = result.settings,
                        draft = if (oldBase != null && draft != null) draft.rebase(oldBase, result.settings) else result.settings
                    )
                }
                is BroadcastLoad.Denied -> update { it.copy(phase = DashboardPhase.DENIED, denial = result.reason) }
                BroadcastLoad.Failed -> if (!quiet) update { it.copy(phase = DashboardPhase.FAILED) }
            }
        }
    }

    private fun observeLive(channelLogin: String) {
        viewModelScope.launch {
            gateway.live(channelLogin).collect { live -> update { it.copy(live = live) } }
        }
    }

    private fun observeUpdates() {
        viewModelScope.launch {
            gateway.updates(channel).collect { incoming ->
                update { state ->
                    val base = state.base ?: return@update state
                    val draft = state.draft ?: return@update state
                    val next = base.applyChanges(incoming.changes) { id -> TwitchLinks.boxArtUrl(id).orEmpty() }
                    if (next == base) state else state.copy(base = next, draft = draft.rebase(base, next))
                }
            }
        }
    }

    private fun search(query: String) {
        val clean = query.take(BroadcastRules.MAX_SEARCH)
        searchJob?.cancel()
        if (clean.isBlank()) {
            update { it.copy(categoryQuery = clean, categoryResults = emptyList(), searching = false) }
            return
        }
        update { it.copy(categoryQuery = clean, searching = true) }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val results = gateway.searchCategories(clean)
            update { it.copy(categoryResults = results, searching = false) }
        }
    }

    private fun addTag() {
        val state = state.value
        val draft = state.draft ?: return
        when (val result = BroadcastRules.addTag(draft.tags, state.tagInput)) {
            is TagAddition.Added -> update { it.copy(draft = draft.copy(tags = result.tags), tagInput = "", tagHint = null) }
            TagAddition.Invalid -> update { it.copy(tagHint = TagHint.INVALID) }
            TagAddition.Duplicate -> update { it.copy(tagHint = TagHint.DUPLICATE) }
            TagAddition.Full -> update { it.copy(tagHint = TagHint.FULL) }
        }
    }

    private fun save() {
        val state = state.value
        val base = state.base ?: return
        if (!state.canSave) return
        val patch = state.patch
        update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val result = gateway.save(channel, base, patch)) {
                BroadcastWrite.Done -> {
                    update { it.copy(saving = false, base = base.apply(patch), savedPulse = it.savedPulse + 1) }
                    sendEffect(StreamDashboardEffect.Toast(uiText(Res.string.stream_dashboard_saved), ToastTone.SUCCESS))
                }
                is BroadcastWrite.Failed -> {
                    update { it.copy(saving = false) }
                    sendEffect(StreamDashboardEffect.Toast(uiText(failureText(result.reason)), ToastTone.ERROR))
                }
            }
        }
    }

    private fun placeMarker() {
        val state = state.value
        if (state.markerBusy || state.live == null) return
        update { it.copy(markerBusy = true) }
        viewModelScope.launch {
            val placed = gateway.placeMarker(channel, state.markerText)
            update { it.copy(markerBusy = false, markerText = if (placed) "" else it.markerText) }
            sendEffect(
                if (placed) StreamDashboardEffect.Toast(uiText(Res.string.stream_dashboard_marker_done), ToastTone.SUCCESS)
                else StreamDashboardEffect.Toast(uiText(Res.string.stream_dashboard_marker_failed), ToastTone.ERROR)
            )
        }
    }

    private fun failureText(reason: BroadcastWriteFailure) = when (reason) {
        BroadcastWriteFailure.INVALID -> Res.string.stream_dashboard_error_invalid
        BroadcastWriteFailure.UNAUTHORIZED -> Res.string.stream_dashboard_error_access
        BroadcastWriteFailure.FORBIDDEN -> Res.string.stream_dashboard_error_forbidden
        BroadcastWriteFailure.TOO_FREQUENT -> Res.string.stream_dashboard_error_frequent
        BroadcastWriteFailure.NETWORK -> Res.string.stream_dashboard_error_network
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 280L
    }
}
