package io.rudione.chatone.presentation.unban

import io.rudione.chatone.util.system.delayUntilForeground
import androidx.lifecycle.viewModelScope
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.unban_error_already_resolved
import chatone.composeapp.generated.resources.unban_error_comment
import chatone.composeapp.generated.resources.unban_error_load
import chatone.composeapp.generated.resources.unban_error_no_access
import chatone.composeapp.generated.resources.unban_error_resolve
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.repository.UnbanRequestsGateway
import io.rudione.chatone.domain.unban.ChatHistoryLine
import io.rudione.chatone.domain.unban.ModeratorComment
import io.rudione.chatone.domain.unban.UnbanException
import io.rudione.chatone.domain.unban.UnbanFailure
import io.rudione.chatone.domain.unban.UnbanFilter
import io.rudione.chatone.domain.unban.UnbanQueue
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.domain.unban.UnbanRequestContext
import io.rudione.chatone.domain.unban.UnbanRequestSignal
import io.rudione.chatone.domain.unban.UnbanRequestStatus
import io.rudione.chatone.domain.unban.replacePending
import io.rudione.chatone.presentation.text.UiText
import io.rudione.chatone.presentation.text.uiText
import io.rudione.chatone.util.Result
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.time.Clock

class UnbanRequestsViewModel(
    channelId: String,
    channelLogin: String,
    private val gateway: UnbanRequestsGateway,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : BaseViewModel<UnbanRequestsState, UnbanRequestsEvent, UnbanRequestsEffect>(
    UnbanRequestsState(channelId = channelId, channelLogin = channelLogin)
) {
    private val channel = channelId
    private var contextJob: Job? = null
    private var historyJob: Job? = null
    private var listJob: Job? = null
    private var prefetchJob: Job? = null
    private val prefetched = mutableMapOf<String, Prefetched>()

    private data class Prefetched(
        val context: UnbanRequestContext? = null,
        val messages: UnbanHistory<ChatHistoryLine>? = null,
        val comments: UnbanHistory<ModeratorComment>? = null
    )

    init {
        subscribeToEvents()
        gateway.watch(channelId)
        listen()
        load(reset = true)
        poll()
    }

    override suspend fun onEvent(event: UnbanRequestsEvent) {
        when (event) {
            is UnbanRequestsEvent.SelectFilter -> selectFilter(event.filter)
            is UnbanRequestsEvent.Select -> select(event.requestId)
            UnbanRequestsEvent.CloseDetail -> closeDetail()
            UnbanRequestsEvent.Refresh -> load(reset = true)
            UnbanRequestsEvent.LoadMore -> load(reset = false)
            is UnbanRequestsEvent.SelectTab -> update { st -> st.copy(detail = st.detail?.copy(tab = event.tab)) }
            UnbanRequestsEvent.LoadMoreHistory -> loadHistory(more = true)
            is UnbanRequestsEvent.EditNote -> update { st -> st.copy(detail = st.detail?.copy(note = event.text.take(MAX_TEXT))) }
            is UnbanRequestsEvent.EditComment -> update { st -> st.copy(detail = st.detail?.copy(commentDraft = event.text.take(MAX_TEXT))) }
            UnbanRequestsEvent.SendComment -> sendComment()
            is UnbanRequestsEvent.Resolve -> resolve(event.approve)
        }
    }

    private fun listen() {
        viewModelScope.launch {
            gateway.signals.filter { it.channelId == channel }.collect { signal ->
                update { st -> st.copy(requests = UnbanQueue.apply(st.requests, signal, UnbanFilter.PENDING)) }
                when (signal) {
                    is UnbanRequestSignal.Created -> {
                        mark(signal.request.id, linger = false)
                        if (signal.request.avatarUrl == null) quietRefresh()
                    }
                    is UnbanRequestSignal.Resolved -> mark(signal.requestId, linger = true)
                }
            }
        }
    }

    private fun poll() {
        viewModelScope.launch {
            while (true) {
                delayUntilForeground(POLL_MS)
                quietRefresh()
            }
        }
    }

    private fun selectFilter(filter: UnbanFilter) {
        if (state.value.filter == filter) return
        update { it.copy(filter = filter, cursor = null, failed = false) }
        load(reset = true)
    }

    private fun load(reset: Boolean) {
        val snapshot = state.value
        val cursor = if (reset) null else snapshot.cursor ?: return
        if (!reset && snapshot.loadingMore) return
        val filter = snapshot.filter
        update { if (reset) it.copy(loading = it.visible.isEmpty(), failed = false) else it.copy(loadingMore = true) }
        listJob?.cancel()
        listJob = viewModelScope.launch {
            when (val result = gateway.list(channel, filter, cursor)) {
                is Result.Success -> update { st ->
                    val page = result.data
                    val merged = if (filter == UnbanFilter.PENDING && reset) {
                        UnbanQueue.replacePending(st.requests, page.requests, complete = page.cursor == null)
                    } else UnbanQueue.merge(st.requests, page.requests)
                    st.copy(requests = merged, cursor = page.cursor, loading = false, loadingMore = false, failed = false)
                }.also { if (filter == UnbanFilter.PENDING && reset) prefetch() }
                is Result.Error -> {
                    update { it.copy(loading = false, loadingMore = false, failed = it.visible.isEmpty()) }
                    if (state.value.visible.isNotEmpty()) report(result.exception, fallback = uiText(Res.string.unban_error_load))
                }
                Result.Loading -> Unit
            }
        }
    }

    private suspend fun quietRefresh() {
        val result = gateway.list(channel, UnbanFilter.PENDING, null) as? Result.Success ?: return
        update { st ->
            st.copy(requests = UnbanQueue.replacePending(st.requests, result.data.requests, complete = result.data.cursor == null))
        }
    }

    private fun prefetch() {
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            state.value.visible.take(PREFETCH_COUNT).forEach { request ->
                if (prefetched[request.id]?.messages != null) return@forEach
                val context = async { gateway.context(channel, state.value.channelLogin, request) }
                val messages = (gateway.messages(channel, request.userId, null) as? Result.Success)?.data
                val known = prefetched[request.id] ?: Prefetched()
                prefetched[request.id] = known.copy(
                    context = known.context ?: context.await(),
                    messages = known.messages ?: messages?.let { UnbanHistory(it.items, it.cursor, it.hasMore) }
                )
            }
        }
    }

    private fun select(requestId: String) {
        val request = state.value.requests.firstOrNull { it.id == requestId } ?: return
        if (state.value.detail?.requestId == requestId) return
        val cached = prefetched[requestId]
        update {
            it.copy(
                detail = UnbanDetail(
                    requestId = requestId,
                    context = cached?.context,
                    messages = cached?.messages ?: UnbanHistory(loading = true),
                    comments = cached?.comments ?: UnbanHistory(loading = true)
                )
            )
        }
        contextJob?.cancel()
        if (cached?.context == null) {
            contextJob = viewModelScope.launch {
                val context = gateway.context(channel, state.value.channelLogin, request)
                editDetail(requestId) { it.copy(context = context) }
            }
        }
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            if (cached?.messages == null) launch { loadPage(requestId, request, UnbanDetailTab.MESSAGES, more = false) }
            if (cached?.comments == null) launch { loadPage(requestId, request, UnbanDetailTab.COMMENTS, more = false) }
        }
    }

    private fun closeDetail() {
        contextJob?.cancel()
        historyJob?.cancel()
        update { it.copy(detail = null) }
    }

    private fun loadHistory(more: Boolean) {
        val detail = state.value.detail ?: return
        val request = state.value.selected ?: return
        if (!more) return
        viewModelScope.launch { loadPage(detail.requestId, request, detail.tab, more = true) }
    }

    private suspend fun loadPage(requestId: String, request: UnbanRequest, tab: UnbanDetailTab, more: Boolean) {
        val detail = state.value.detail?.takeIf { it.requestId == requestId } ?: return
        when (tab) {
            UnbanDetailTab.MESSAGES -> {
                val history = detail.messages
                if (more && (!history.hasMore || history.loading)) return
                editDetail(requestId) { it.copy(messages = it.messages.copy(loading = true, failed = false)) }
                val result = gateway.messages(channel, request.userId, if (more) history.cursor else null)
                editDetail(requestId) { current ->
                    val page = (result as? Result.Success)?.data
                    current.copy(
                        messages = if (page == null) current.messages.copy(loading = false, failed = true)
                        else current.messages.copy(
                            items = if (more) appendNew(current.messages.items, page.items) { it.id } else page.items,
                            cursor = page.cursor,
                            hasMore = page.hasMore,
                            loading = false
                        )
                    )
                }
            }
            UnbanDetailTab.COMMENTS -> {
                val history = detail.comments
                if (more && (!history.hasMore || history.loading)) return
                editDetail(requestId) { it.copy(comments = it.comments.copy(loading = true, failed = false)) }
                val result = gateway.comments(channel, request.userId, if (more) history.cursor else null)
                editDetail(requestId) { current ->
                    val page = (result as? Result.Success)?.data
                    current.copy(
                        comments = if (page == null) current.comments.copy(loading = false, failed = true)
                        else current.comments.copy(
                            items = if (more) appendNew(current.comments.items, page.items) { it.id } else page.items,
                            cursor = page.cursor,
                            hasMore = page.hasMore,
                            loading = false
                        )
                    )
                }
            }
        }
    }

    private fun sendComment() {
        val detail = state.value.detail ?: return
        val request = state.value.selected ?: return
        val text = detail.commentDraft.trim()
        if (text.isEmpty() || detail.sendingComment) return
        editDetail(detail.requestId) { it.copy(sendingComment = true) }
        viewModelScope.launch {
            when (val result = gateway.addComment(channel, request.userId, text)) {
                is Result.Success -> editDetail(detail.requestId) {
                    it.copy(
                        sendingComment = false,
                        commentDraft = "",
                        comments = it.comments.copy(items = listOf(result.data) + it.comments.items, failed = false)
                    )
                }
                is Result.Error -> {
                    editDetail(detail.requestId) { it.copy(sendingComment = false) }
                    report(result.exception, fallback = uiText(Res.string.unban_error_comment))
                }
                Result.Loading -> Unit
            }
        }
    }

    private fun resolve(approve: Boolean) {
        val snapshot = state.value
        val detail = snapshot.detail ?: return
        val request = snapshot.selected ?: return
        if (request.status.isResolved || request.id in snapshot.resolving) return
        val note = detail.note.trim().ifBlank { null }
        update { it.copy(resolving = it.resolving + (request.id to approve)) }
        viewModelScope.launch {
            when (val result = gateway.resolve(request, approve, note)) {
                is Result.Success -> {
                    val status = if (approve) UnbanRequestStatus.APPROVED else UnbanRequestStatus.DENIED
                    update { st ->
                        st.copy(
                            resolving = st.resolving - request.id,
                            requests = st.requests.map {
                                if (it.id != request.id) it
                                else it.copy(status = status, resolvedAtMs = now(), resolutionText = note ?: it.resolutionText)
                            },
                            detail = st.detail?.let { d -> if (d.requestId == request.id) d.copy(note = "") else d }
                        )
                    }
                    mark(request.id, linger = true)
                    sendEffect(UnbanRequestsEffect.Resolved(approve, request.label))
                }
                is Result.Error -> {
                    update { it.copy(resolving = it.resolving - request.id) }
                    report(result.exception, fallback = uiText(Res.string.unban_error_resolve))
                    if ((result.exception as? UnbanException)?.failure == UnbanFailure.ALREADY_RESOLVED) quietRefresh()
                }
                Result.Loading -> update { it.copy(resolving = it.resolving - request.id) }
            }
        }
    }

    private fun mark(requestId: String, linger: Boolean) {
        update { if (linger) it.copy(lingering = it.lingering + requestId) else it.copy(fresh = it.fresh + requestId) }
        viewModelScope.launch {
            delay(if (linger) LINGER_MS else FRESH_MS)
            update { if (linger) it.copy(lingering = it.lingering - requestId) else it.copy(fresh = it.fresh - requestId) }
        }
    }

    private fun editDetail(requestId: String, transform: (UnbanDetail) -> UnbanDetail) {
        update { st -> st.detail?.takeIf { it.requestId == requestId }?.let { st.copy(detail = transform(it)) } ?: st }
        val detail = state.value.detail?.takeIf { it.requestId == requestId } ?: return
        prefetched[requestId] = Prefetched(
            context = detail.context,
            messages = detail.messages.takeIf { !it.loading && !it.failed },
            comments = detail.comments.takeIf { !it.loading && !it.failed }
        )
    }

    private fun <T> appendNew(current: List<T>, page: List<T>, id: (T) -> String): List<T> {
        val known = current.mapTo(HashSet(current.size)) { id(it) }
        return current + page.filter { id(it) !in known }
    }

    private fun report(error: Throwable, fallback: UiText) {
        val message = when ((error as? UnbanException)?.failure) {
            UnbanFailure.NO_ACCESS -> uiText(Res.string.unban_error_no_access)
            UnbanFailure.ALREADY_RESOLVED -> uiText(Res.string.unban_error_already_resolved)
            else -> fallback
        }
        sendEffect(UnbanRequestsEffect.ShowError(message))
    }

    private companion object {
        const val POLL_MS = 45_000L
        const val LINGER_MS = 2_600L
        const val FRESH_MS = 4_000L
        const val MAX_TEXT = 500
        const val PREFETCH_COUNT = 2
    }
}
