package io.rudione.chatone.presentation.rewardqueue

import io.rudione.chatone.util.system.delayUntilForeground
import androidx.lifecycle.viewModelScope
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.reward_queue_done_all
import chatone.composeapp.generated.resources.reward_queue_done_complete
import chatone.composeapp.generated.resources.reward_queue_done_reject
import chatone.composeapp.generated.resources.reward_queue_error_access
import chatone.composeapp.generated.resources.reward_queue_error_resolve
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.repository.RewardQueueGateway
import io.rudione.chatone.domain.rewards.QueueFailure
import io.rudione.chatone.domain.rewards.QueueFilter
import io.rudione.chatone.domain.rewards.QueueOrder
import io.rudione.chatone.domain.rewards.QueueRedemption
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.domain.rewards.RewardQueueException
import io.rudione.chatone.domain.rewards.RewardQueueReducer
import io.rudione.chatone.domain.rewards.RewardQueueSignal
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.uiText
import io.rudione.chatone.util.Result
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

class RewardQueueViewModel(
    channelId: String,
    channelLogin: String,
    private val gateway: RewardQueueGateway
) : BaseViewModel<RewardQueueState, RewardQueueEvent, RewardQueueEffect>(
    RewardQueueState(channelId = channelId, channelLogin = channelLogin)
) {
    private val channel = channelId
    private val login = channelLogin
    private var pageJob: Job? = null

    init {
        subscribeToEvents()
        listen()
        refreshOverview()
        loadPage(reset = true)
        poll()
    }

    override suspend fun onEvent(event: RewardQueueEvent) {
        when (event) {
            is RewardQueueEvent.SelectReward -> changeFilter(reload = true) { it.copy(rewardId = event.rewardId, userId = null) }
            is RewardQueueEvent.Search -> changeFilter(reload = false) { it.copy(query = event.query.take(MAX_QUERY)) }
            RewardQueueEvent.ToggleTextOnly -> changeFilter(reload = false) { it.copy(withTextOnly = !it.withTextOnly) }
            RewardQueueEvent.ToggleOrder -> changeFilter(reload = true) {
                it.copy(order = if (it.order == QueueOrder.OLDEST) QueueOrder.NEWEST else QueueOrder.OLDEST)
            }
            is RewardQueueEvent.FilterUser -> changeFilter(reload = false) { it.copy(userId = event.userId) }
            RewardQueueEvent.Refresh -> {
                refreshOverview()
                loadPage(reset = true)
            }
            RewardQueueEvent.LoadMore -> loadPage(reset = false)
            is RewardQueueEvent.ToggleSelect -> update { st ->
                st.copy(selected = if (event.redemptionId in st.selected) st.selected - event.redemptionId else st.selected + event.redemptionId)
            }
            RewardQueueEvent.SelectAllVisible -> update { st -> st.copy(selected = st.visible.mapTo(HashSet()) { it.id }) }
            RewardQueueEvent.ClearSelection -> update { it.copy(selected = emptySet()) }
            is RewardQueueEvent.Resolve -> resolve(setOf(event.redemptionId), event.resolution)
            is RewardQueueEvent.ResolveSelected -> resolve(state.value.selected, event.resolution)
            is RewardQueueEvent.ResolveAll -> resolveAll(event.resolution)
        }
    }

    private fun changeFilter(reload: Boolean, transform: (QueueFilter) -> QueueFilter) {
        update { st ->
            val next = transform(st.filter)
            st.copy(
                filter = next,
                selected = emptySet(),
                items = if (reload && next.rewardId != st.filter.rewardId) emptyList() else st.items,
                cursor = if (reload) null else st.cursor
            )
        }
        if (reload) loadPage(reset = true)
    }

    private fun listen() {
        viewModelScope.launch {
            gateway.signals.filter { it.channelId == channel }.collect { signal ->
                when (signal) {
                    is RewardQueueSignal.Redeemed -> {
                        val redemption = signal.redemption
                        update { st ->
                            val matches = st.filter.rewardId == null || st.filter.rewardId == redemption.rewardId
                            st.copy(
                                items = if (matches) RewardQueueReducer.merge(st.items, listOf(redemption), st.filter.order) else st.items,
                                overview = RewardQueueReducer.adjustCounts(st.overview, mapOf(redemption.rewardId to 1)),
                                fresh = st.fresh + redemption.id
                            )
                        }
                        viewModelScope.launch {
                            delay(FRESH_MS)
                            update { it.copy(fresh = it.fresh - redemption.id) }
                        }
                    }
                    is RewardQueueSignal.Resolved -> drop(signal.redemptionIds)
                }
            }
        }
    }

    private fun poll() {
        viewModelScope.launch {
            while (true) {
                delayUntilForeground(POLL_MS)
                refreshOverview()
                quietRefresh()
            }
        }
    }

    private fun refreshOverview() {
        viewModelScope.launch {
            val result = gateway.overview(channel, login) as? Result.Success ?: return@launch
            update { it.copy(overview = result.data) }
        }
    }

    private fun loadPage(reset: Boolean) {
        val snapshot = state.value
        val cursor = if (reset) null else snapshot.cursor?.takeIf { snapshot.hasMore } ?: return
        if (!reset && snapshot.loadingMore) return
        val filter = snapshot.filter
        update { if (reset) it.copy(loading = it.items.isEmpty(), failed = false) else it.copy(loadingMore = true) }
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            when (val result = gateway.page(channel, login, filter.rewardId, filter.order, cursor)) {
                is Result.Success -> update { st ->
                    if (st.filter.rewardId != filter.rewardId || st.filter.order != filter.order) return@update st
                    val page = result.data
                    st.copy(
                        items = if (reset) RewardQueueReducer.sorted(page.items, filter.order) else RewardQueueReducer.merge(st.items, page.items, filter.order),
                        cursor = page.cursor,
                        hasMore = page.hasMore,
                        loading = false,
                        loadingMore = false,
                        failed = false
                    )
                }
                is Result.Error -> {
                    update { it.copy(loading = false, loadingMore = false, failed = it.items.isEmpty()) }
                    if (state.value.items.isNotEmpty()) report(result.exception)
                }
                Result.Loading -> Unit
            }
        }
    }

    private suspend fun quietRefresh() {
        val filter = state.value.filter
        val result = gateway.page(channel, login, filter.rewardId, filter.order, null) as? Result.Success ?: return
        update { st ->
            if (st.filter.rewardId != filter.rewardId || st.filter.order != filter.order) return@update st
            val fresh = result.data.items
            val freshIds = fresh.mapTo(HashSet()) { it.id }
            val boundary = fresh.lastOrNull()?.redeemedAtMs
            val kept = st.items.filter { item ->
                item.id in freshIds || st.hasMore && boundary != null && when (filter.order) {
                    QueueOrder.OLDEST -> item.redeemedAtMs > boundary
                    QueueOrder.NEWEST -> item.redeemedAtMs < boundary
                }
            }
            st.copy(items = RewardQueueReducer.merge(kept, fresh, filter.order))
        }
    }

    private fun resolve(ids: Set<String>, resolution: QueueResolution) {
        val snapshot = state.value
        val targets = ids.filter { it !in snapshot.resolving }.toSet()
        if (targets.isEmpty()) return
        val removed = snapshot.items.filter { it.id in targets }
        update { it.copy(resolving = it.resolving + targets, bulkBusy = targets.size > 1) }
        viewModelScope.launch {
            when (val result = gateway.resolve(channel, targets, resolution)) {
                is Result.Success -> {
                    drop(targets, removed)
                    update { it.copy(resolving = it.resolving - targets, bulkBusy = false) }
                    val text = if (resolution == QueueResolution.COMPLETE) Res.string.reward_queue_done_complete else Res.string.reward_queue_done_reject
                    sendEffect(RewardQueueEffect.Toast(uiText(text, targets.size), if (resolution == QueueResolution.COMPLETE) ToastTone.SUCCESS else ToastTone.NEUTRAL))
                }
                is Result.Error -> {
                    update { it.copy(resolving = it.resolving - targets, bulkBusy = false) }
                    report(result.exception)
                }
                Result.Loading -> update { it.copy(resolving = it.resolving - targets, bulkBusy = false) }
            }
        }
    }

    private fun resolveAll(resolution: QueueResolution) {
        val snapshot = state.value
        if (snapshot.bulkBusy) return
        if (snapshot.filter.narrowed) {
            resolve(snapshot.visible.mapTo(LinkedHashSet()) { it.id }, resolution)
            return
        }
        val rewardId = snapshot.filter.rewardId
        update { it.copy(bulkBusy = true) }
        viewModelScope.launch {
            when (val result = gateway.resolveAll(channel, rewardId, resolution)) {
                is Result.Success -> {
                    update { st ->
                        val gone = st.items.filter { rewardId == null || it.rewardId == rewardId }
                        st.copy(items = st.items - gone.toSet(), selected = emptySet(), bulkBusy = false, cursor = null, hasMore = false)
                    }
                    refreshOverview()
                    sendEffect(RewardQueueEffect.Toast(uiText(Res.string.reward_queue_done_all), ToastTone.SUCCESS))
                }
                is Result.Error -> {
                    update { it.copy(bulkBusy = false) }
                    report(result.exception)
                }
                Result.Loading -> update { it.copy(bulkBusy = false) }
            }
        }
    }

    private fun drop(ids: Set<String>, known: List<QueueRedemption>? = null) {
        update { st ->
            val removed = known ?: st.items.filter { it.id in ids }
            val deltas = removed.groupingBy { it.rewardId }.eachCount().mapValues { -it.value }
            st.copy(
                items = RewardQueueReducer.withoutIds(st.items, ids),
                selected = st.selected - ids,
                overview = RewardQueueReducer.adjustCounts(st.overview, deltas)
            )
        }
    }

    private fun report(error: Throwable) {
        val message = when ((error as? RewardQueueException)?.failure) {
            QueueFailure.NO_ACCESS -> uiText(Res.string.reward_queue_error_access)
            else -> uiText(Res.string.reward_queue_error_resolve)
        }
        sendEffect(RewardQueueEffect.Toast(message, ToastTone.ERROR))
    }

    private companion object {
        const val POLL_MS = 30_000L
        const val FRESH_MS = 4_000L
        const val MAX_QUERY = 80
    }
}
