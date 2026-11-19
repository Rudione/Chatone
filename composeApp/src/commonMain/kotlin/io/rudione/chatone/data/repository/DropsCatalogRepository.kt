package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.TwitchPubSubClient
import io.rudione.chatone.data.remote.drops.DropsApi
import io.rudione.chatone.data.remote.drops.DropsCatalogApi
import io.rudione.chatone.domain.drops.DropClaimFailure
import io.rudione.chatone.domain.drops.DropClaimResult
import io.rudione.chatone.domain.drops.DropsCatalog
import io.rudione.chatone.domain.drops.DropsCatalogLogic
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

interface DropsCatalogGateway {
    val catalog: StateFlow<DropsCatalog?>
    suspend fun ensure(force: Boolean = false)
    suspend fun loadCampaign(campaignId: String)
    suspend fun claim(dropId: String): DropClaimResult
}

class DropsCatalogRepository(
    private val api: DropsCatalogApi,
    private val claims: DropsApi,
    private val sessions: ViewerSessionProvider,
    pubSub: TwitchPubSubClient,
    scope: CoroutineScope,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : DropsCatalogGateway {

    private val _catalog = MutableStateFlow<DropsCatalog?>(null)
    override val catalog: StateFlow<DropsCatalog?> = _catalog.asStateFlow()

    private val loadLock = Mutex()
    private val marks = SynchronizedObject()
    private val busy = HashSet<String>()

    init {
        scope.launch {
            pubSub.events.collect { event ->
                when (event) {
                    is IrcEvent.DropProgressed -> patch { DropsCatalogLogic.withWatchedMinutes(it, event.dropId, event.watchedMinutes) }
                    is IrcEvent.DropClaimable -> patch { DropsCatalogLogic.withClaimable(it, event.dropId, event.instanceId) }
                    else -> Unit
                }
            }
        }
    }

    override suspend fun ensure(force: Boolean) {
        loadLock.withLock {
            val session = sessions.current()?.takeIf { it.gqlToken.isNotBlank() }
            if (session == null) {
                _catalog.value = null
                return
            }
            val cached = _catalog.value?.takeIf { it.ownerId == session.userId }
            if (!force && cached != null && now() - cached.loadedAtMs < TTL_MS) return
            val loaded = guarded { api.accountDrops(session.gqlToken) }
            if (loaded == null) {
                if (cached == null) _catalog.value = null
                return
            }
            _catalog.value = DropsCatalogLogic.build(session.userId, loaded, now())
        }
    }

    override suspend fun loadCampaign(campaignId: String) {
        val current = _catalog.value ?: return
        if (!DropsCatalogLogic.needsDetail(current, campaignId)) return
        val token = token() ?: return
        if (!mark("detail:$campaignId")) return
        try {
            val detail = guarded { api.campaignDetail(campaignId, token) } ?: return
            patch { DropsCatalogLogic.withDetail(it, detail) }
        } finally {
            unmark("detail:$campaignId")
        }
    }

    override suspend fun claim(dropId: String): DropClaimResult {
        val instanceId = _catalog.value?.progress?.get(dropId)?.instanceId
            ?: return DropClaimResult.Failed(DropClaimFailure.NOT_READY)
        val token = token() ?: return DropClaimResult.Failed(DropClaimFailure.NO_ACCESS)
        if (!mark("claim:$dropId")) return DropClaimResult.Failed(DropClaimFailure.NOT_READY)
        return try {
            val result = guarded { claims.claim(instanceId, token) } ?: DropClaimResult.Failed(DropClaimFailure.NETWORK)
            if (result is DropClaimResult.Claimed) patch { DropsCatalogLogic.withClaimed(it, dropId) }
            result
        } finally {
            unmark("claim:$dropId")
        }
    }

    private fun patch(transform: (DropsCatalog) -> DropsCatalog) {
        _catalog.update { current -> current?.let(transform) }
    }

    private fun mark(key: String): Boolean = synchronized(marks) { busy.add(key) }

    private fun unmark(key: String) {
        synchronized(marks) { busy.remove(key) }
    }

    private suspend fun token(): String? = sessions.current()?.gqlToken?.takeIf { it.isNotBlank() }

    private suspend fun <T> guarded(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Drops catalog request failed: ${e::class.simpleName}", tag = TAG)
        null
    }

    private companion object {
        const val TAG = "DropsCatalog"
        const val TTL_MS = 5L * 60_000L
    }
}
