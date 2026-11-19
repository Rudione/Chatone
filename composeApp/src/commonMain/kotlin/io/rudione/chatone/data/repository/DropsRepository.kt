package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.TwitchPubSubClient
import io.rudione.chatone.data.remote.drops.DropsApi
import io.rudione.chatone.domain.drops.DropClaimFailure
import io.rudione.chatone.domain.drops.DropClaimResult
import io.rudione.chatone.domain.drops.DropRewardEvent
import io.rudione.chatone.domain.drops.DropsLogic
import io.rudione.chatone.domain.drops.DropsSnapshot
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

interface DropsGateway {
    val snapshots: StateFlow<Map<String, DropsSnapshot>>
    val rewards: SharedFlow<DropRewardEvent>
    suspend fun ensure(channelId: String, channelLogin: String, force: Boolean = false)
    suspend fun refreshSession(channelId: String, channelLogin: String)
    suspend fun claim(channelId: String, dropId: String): DropClaimResult
}

class DropsRepository(
    private val api: DropsApi,
    private val sessions: ViewerSessionProvider,
    pubSub: TwitchPubSubClient,
    scope: CoroutineScope,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : DropsGateway {

    private val _snapshots = MutableStateFlow<Map<String, DropsSnapshot>>(emptyMap())
    override val snapshots: StateFlow<Map<String, DropsSnapshot>> = _snapshots.asStateFlow()

    private val _rewards = MutableSharedFlow<DropRewardEvent>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val rewards: SharedFlow<DropRewardEvent> = _rewards.asSharedFlow()

    private val loadLock = Mutex()
    private val marks = SynchronizedObject()
    private val claiming = HashSet<String>()
    private val announced = HashSet<String>()

    init {
        scope.launch {
            pubSub.events.collect { event ->
                when (event) {
                    is IrcEvent.DropProgressed -> applyAll { DropsLogic.withWatchedMinutes(it, event.dropId, event.watchedMinutes) }
                    is IrcEvent.DropClaimable -> {
                        applyAll { DropsLogic.withClaimable(it, event.dropId, event.instanceId) }
                        announce(event.dropId, ready = true)
                    }
                    else -> Unit
                }
            }
        }
    }

    override suspend fun ensure(channelId: String, channelLogin: String, force: Boolean) {
        if (channelId.isBlank() || channelLogin.isBlank()) return
        loadLock.withLock {
            val cached = _snapshots.value[channelId]
            if (!force && cached != null && now() - cached.loadedAtMs < TTL_MS) return
            val token = token()
            val loaded = guarded { api.channelDrops(channelLogin, token) } ?: return
            val previous = _snapshots.value[channelId]
            var next = DropsSnapshot(channelId = channelId, campaigns = loaded.campaigns, loadedAtMs = now())
            loaded.progress?.let { next = DropsLogic.withProgress(next, it) }
            _snapshots.update { it + (channelId to next) }
            if (previous != null && previous.progressKnown && next.progressKnown) {
                DropsLogic.newlyClaimed(previous, next).forEach { announce(it, ready = false) }
            }
            DropsLogic.claimable(next, now()).forEach { (_, drop) -> announce(drop.id, ready = true) }
        }
    }

    override suspend fun refreshSession(channelId: String, channelLogin: String) {
        val token = token() ?: return
        val session = guarded { api.session(channelId, channelLogin, token) } ?: return
        applyAll { DropsLogic.withWatchedMinutes(it, session.dropId, session.watchedMinutes) }
    }

    override suspend fun claim(channelId: String, dropId: String): DropClaimResult {
        val snapshot = _snapshots.value[channelId] ?: return DropClaimResult.Failed(DropClaimFailure.NOT_READY)
        val instanceId = snapshot.progress[dropId]?.instanceId ?: return DropClaimResult.Failed(DropClaimFailure.NOT_READY)
        val token = token() ?: return DropClaimResult.Failed(DropClaimFailure.NO_ACCESS)
        if (!synchronized(marks) { claiming.add(dropId) }) return DropClaimResult.Failed(DropClaimFailure.NOT_READY)
        return try {
            val result = guarded { api.claim(instanceId, token) } ?: DropClaimResult.Failed(DropClaimFailure.NETWORK)
            if (result is DropClaimResult.Claimed) {
                applyAll { DropsLogic.withClaimed(it, dropId) }
                announce(dropId, ready = false)
            }
            result
        } finally {
            synchronized(marks) { claiming.remove(dropId) }
        }
    }

    private fun applyAll(transform: (DropsSnapshot) -> DropsSnapshot) {
        _snapshots.update { current ->
            var changed = false
            val next = current.mapValues { (_, snapshot) -> transform(snapshot).also { if (it !== snapshot) changed = true } }
            if (changed) next else current
        }
    }

    private fun announce(dropId: String, ready: Boolean) {
        val key = "$dropId:${if (ready) "ready" else "earned"}"
        val entry = _snapshots.value.values.firstNotNullOfOrNull { snapshot ->
            DropsLogic.campaignOf(snapshot, dropId)?.let { snapshot to it }
        } ?: return
        if (!synchronized(marks) { announced.add(key) }) return
        val (snapshot, campaign) = entry
        val drop = campaign.drops.first { it.id == dropId }
        _rewards.tryEmit(DropRewardEvent(snapshot.channelId, dropId, campaign.name, drop.rewards, ready))
    }

    private suspend fun token(): String? = sessions.current()?.gqlToken?.takeIf { it.isNotBlank() }

    private suspend fun <T> guarded(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Drops request failed: ${e::class.simpleName}", tag = TAG)
        null
    }

    private companion object {
        const val TAG = "Drops"
        const val TTL_MS = 5L * 60_000L
    }
}
