package io.rudione.chatone.presentation.chat.drops

import io.rudione.chatone.util.system.delayUntilForeground
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_claim_failed
import chatone.composeapp.generated.resources.drops_claim_needs_link
import chatone.composeapp.generated.resources.drops_claim_no_access
import io.rudione.chatone.data.repository.DropsGateway
import io.rudione.chatone.domain.drops.DropClaimFailure
import io.rudione.chatone.domain.drops.DropClaimResult
import io.rudione.chatone.domain.drops.DropRewardEvent
import io.rudione.chatone.domain.drops.DropsLogic
import io.rudione.chatone.domain.drops.DropsSnapshot
import io.rudione.chatone.presentation.chat.ChatState
import io.rudione.chatone.presentation.text.UiText
import io.rudione.chatone.presentation.text.uiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Clock

internal class DropNoticeController(
    private val scope: CoroutineScope,
    private val gateway: DropsGateway,
    private val getState: () -> ChatState,
    private val update: ((ChatState) -> ChatState) -> Unit,
    private val onError: (UiText) -> Unit,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private var seq = 0L
    private var popupJob: Job? = null
    private var lifeJob: Job? = null
    private var refreshJob: Job? = null

    fun start() {
        scope.launch { gateway.snapshots.collect(::syncBadge) }
        scope.launch {
            gateway.rewards.collect { event ->
                if (event.channelId.isNotEmpty() && event.channelId == getState().channelId) show(event)
            }
        }
    }

    fun onChannelReady(channelId: String, channelLogin: String) {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            gateway.ensure(channelId, channelLogin)
            syncBadge(gateway.snapshots.value)
            while (isActive) {
                delayUntilForeground(REFRESH_MS)
                val snapshot = gateway.snapshots.value[channelId] ?: break
                if (DropsLogic.activeCampaigns(snapshot, now()).isEmpty()) break
                gateway.ensure(channelId, channelLogin, force = true)
            }
        }
    }

    fun reset() {
        refreshJob?.cancel()
        popupJob?.cancel()
        lifeJob?.cancel()
        refreshJob = null
    }

    fun giftTapped() {
        val notice = getState().dropNotice ?: return
        update { it.copy(dropNotice = notice.copy(popupVisible = true)) }
        hidePopupLater(notice.seq, REOPEN_MS)
        expireLater(notice.seq, REOPEN_MS + EXPIRY_GRACE_MS)
    }

    fun dismissPopup() {
        val notice = getState().dropNotice ?: return
        popupJob?.cancel()
        update { state -> state.copy(dropNotice = state.dropNotice?.takeIf { it.seq == notice.seq }?.copy(popupVisible = false)) }
    }

    fun claim(dropId: String) {
        val state = getState()
        val notice = state.dropNotice
        if (notice?.claiming == true) return
        if (notice != null && notice.event.dropId == dropId) {
            update { it.copy(dropNotice = notice.copy(claiming = true)) }
            popupJob?.cancel()
            lifeJob?.cancel()
        }
        scope.launch {
            val result = gateway.claim(state.channelId, dropId)
            if (result is DropClaimResult.Failed) {
                update { current ->
                    current.copy(dropNotice = current.dropNotice?.takeIf { it.event.dropId == dropId }?.copy(claiming = false))
                }
                onError(messageOf(result.reason))
                getState().dropNotice?.let { expireLater(it.seq, REOPEN_MS) }
            }
        }
    }

    private fun show(event: DropRewardEvent) {
        seq++
        val notice = DropNotice(event = event, seq = seq, popupVisible = true)
        update { it.copy(dropNotice = notice) }
        hidePopupLater(notice.seq, if (event.ready) READY_POPUP_MS else EARNED_POPUP_MS)
        expireLater(notice.seq, if (event.ready) READY_LIFE_MS else EARNED_LIFE_MS)
    }

    private fun hidePopupLater(noticeSeq: Long, delayMs: Long) {
        popupJob?.cancel()
        popupJob = scope.launch {
            delay(delayMs)
            update { state ->
                val current = state.dropNotice
                if (current == null || current.seq != noticeSeq || current.claiming) state
                else state.copy(dropNotice = current.copy(popupVisible = false))
            }
        }
    }

    private fun expireLater(noticeSeq: Long, delayMs: Long) {
        lifeJob?.cancel()
        lifeJob = scope.launch {
            delay(delayMs)
            update { state ->
                val current = state.dropNotice
                if (current == null || current.seq != noticeSeq || current.claiming) state
                else state.copy(dropNotice = null)
            }
        }
    }

    private fun syncBadge(snapshots: Map<String, DropsSnapshot>) {
        update { state ->
            val snapshot = snapshots[state.channelId]
            val badge = if (snapshot == null) DropsBadge() else {
                val time = now()
                DropsBadge(DropsLogic.availableCount(snapshot, time), DropsLogic.claimable(snapshot, time).size)
            }
            if (badge == state.dropsBadge) state else state.copy(dropsBadge = badge)
        }
    }

    private fun messageOf(reason: DropClaimFailure): UiText = when (reason) {
        DropClaimFailure.NEEDS_ACCOUNT_LINK -> uiText(Res.string.drops_claim_needs_link)
        DropClaimFailure.NO_ACCESS -> uiText(Res.string.drops_claim_no_access)
        DropClaimFailure.NOT_READY, DropClaimFailure.NETWORK -> uiText(Res.string.drops_claim_failed)
    }

    private companion object {
        const val EARNED_POPUP_MS = 3_500L
        const val EARNED_LIFE_MS = 10_000L
        const val READY_POPUP_MS = 6_000L
        const val READY_LIFE_MS = 12_000L
        const val REOPEN_MS = 6_000L
        const val EXPIRY_GRACE_MS = 1_500L
        const val REFRESH_MS = 5L * 60_000L
    }
}
