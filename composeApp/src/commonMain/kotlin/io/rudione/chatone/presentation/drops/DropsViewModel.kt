package io.rudione.chatone.presentation.drops

import io.rudione.chatone.util.system.delayUntilForeground
import androidx.lifecycle.viewModelScope
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_claim_done
import chatone.composeapp.generated.resources.drops_claim_failed
import chatone.composeapp.generated.resources.drops_claim_needs_link
import chatone.composeapp.generated.resources.drops_claim_no_access
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.repository.DropsCatalogGateway
import io.rudione.chatone.data.repository.DropsGateway
import io.rudione.chatone.domain.drops.DropClaimFailure
import io.rudione.chatone.domain.drops.DropClaimResult
import io.rudione.chatone.domain.drops.DropsCatalog
import io.rudione.chatone.domain.drops.DropsCatalogLogic
import io.rudione.chatone.domain.drops.DropsLogic
import io.rudione.chatone.domain.drops.DropsSnapshot
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.uiText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Clock

class DropsViewModel(
    channelId: String,
    channelLogin: String,
    private val gateway: DropsGateway,
    private val catalog: DropsCatalogGateway,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : BaseViewModel<DropsState, DropsEvent, DropsEffect>(DropsState(channelId = channelId, channelLogin = channelLogin)) {

    private val channel = channelId
    private val login = channelLogin
    private var snapshot: DropsSnapshot? = null
    private var account: DropsCatalog? = null

    init {
        subscribeToEvents()
        observe()
        load(force = false)
        tick()
        poll()
    }

    override suspend fun onEvent(event: DropsEvent) {
        when (event) {
            DropsEvent.Refresh -> load(force = true)
            is DropsEvent.Claim -> claim(event.dropId)
            is DropsEvent.Toggle -> toggle(event.campaignId)
        }
    }

    private fun observe() {
        viewModelScope.launch {
            gateway.snapshots.map { it[channel] }.distinctUntilChanged().collect { next ->
                val previous = snapshot
                snapshot = next
                present(liveChanged = previous != null && next != null && previous.progress != next.progress)
            }
        }
        viewModelScope.launch {
            catalog.catalog.collect { next ->
                account = next
                present(liveChanged = false)
            }
        }
    }

    private fun load(force: Boolean) {
        viewModelScope.launch {
            update { it.copy(loading = it.campaigns.isEmpty() && !it.hasCatalog, failed = false) }
            gateway.ensure(channel, login, force)
            update { it.copy(loading = false, failed = snapshot == null && !it.hasCatalog) }
        }
        viewModelScope.launch { catalog.ensure(force) }
    }

    private fun tick() {
        viewModelScope.launch {
            while (true) {
                present(liveChanged = false)
                delayUntilForeground(TICK_MS)
            }
        }
    }

    private fun poll() {
        viewModelScope.launch {
            var cycles = 0
            while (true) {
                delayUntilForeground(SESSION_POLL_MS)
                gateway.refreshSession(channel, login)
                cycles++
                if (cycles % FULL_REFRESH_EVERY == 0) {
                    gateway.ensure(channel, login, force = true)
                    catalog.ensure(force = true)
                }
            }
        }
    }

    private fun present(liveChanged: Boolean) {
        val time = now()
        val current = snapshot
        val views = DropsPresenter.present(current, time)
        update { state ->
            state.copy(
                campaigns = views,
                catalog = DropsPresenter.presentCatalog(
                    catalog = account,
                    exclude = current?.campaigns?.mapTo(HashSet()) { it.id }.orEmpty(),
                    toggled = state.toggled,
                    fetching = state.fetching,
                    nowMs = time
                ),
                progressKnown = current?.progressKnown == true,
                loading = state.loading && current == null && account == null,
                nowMs = time,
                liveSeq = if (liveChanged) state.liveSeq + 1 else state.liveSeq
            )
        }
    }

    private fun toggle(campaignId: String) {
        update { state ->
            val toggled = if (campaignId in state.toggled) state.toggled - campaignId else state.toggled + campaignId
            state.copy(toggled = toggled)
        }
        present(liveChanged = false)
        val current = account ?: return
        val opened = (state.value.catalog.joined + state.value.catalog.others).any { it.campaign.id == campaignId && it.expanded }
        if (!opened || !DropsCatalogLogic.needsDetail(current, campaignId) || campaignId in state.value.fetching) return
        update { it.copy(fetching = it.fetching + campaignId) }
        present(liveChanged = false)
        viewModelScope.launch {
            catalog.loadCampaign(campaignId)
            update { it.copy(fetching = it.fetching - campaignId) }
            present(liveChanged = false)
        }
    }

    private fun claim(dropId: String) {
        if (dropId in state.value.claiming) return
        update { it.copy(claiming = it.claiming + dropId) }
        viewModelScope.launch {
            val onChannel = snapshot?.let { DropsLogic.campaignOf(it, dropId) } != null
            val result = if (onChannel) gateway.claim(channel, dropId) else catalog.claim(dropId)
            update { it.copy(claiming = it.claiming - dropId) }
            val effect = when (result) {
                DropClaimResult.Claimed -> DropsEffect.Toast(uiText(Res.string.drops_claim_done), ToastTone.SUCCESS)
                is DropClaimResult.Failed -> DropsEffect.Toast(
                    when (result.reason) {
                        DropClaimFailure.NEEDS_ACCOUNT_LINK -> uiText(Res.string.drops_claim_needs_link)
                        DropClaimFailure.NO_ACCESS -> uiText(Res.string.drops_claim_no_access)
                        else -> uiText(Res.string.drops_claim_failed)
                    },
                    ToastTone.ERROR
                )
            }
            sendEffect(effect)
        }
    }

    private companion object {
        const val TICK_MS = 30_000L
        const val SESSION_POLL_MS = 60_000L
        const val FULL_REFRESH_EVERY = 5
    }
}
