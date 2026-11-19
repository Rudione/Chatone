package io.rudione.chatone.presentation.chat.emote

import io.rudione.chatone.data.repository.UserEmotesGateway
import io.rudione.chatone.data.repository.UserEmotesRequest
import io.rudione.chatone.domain.model.GenericEmote
import io.rudione.chatone.presentation.chat.ChatState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Clock

internal class OwnEmotesController(
    private val scope: CoroutineScope,
    private val gateway: UserEmotesGateway,
    private val getState: () -> ChatState,
    private val update: ((ChatState) -> ChatState) -> Unit,
    private val onChanged: (userId: String) -> Unit,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private var loadJob: Job? = null
    private var grantJob: Job? = null
    private var lastForcedAtMs = Long.MIN_VALUE / 2

    fun sync() {
        load(force = false)
    }

    fun onOwnEcho(emoteIds: Collection<String>) {
        if (emoteIds.isEmpty()) return
        val state = getState()
        val known = HashSet<String>(state.twitchSubscriberEmotes.size + state.twitchGlobalEmotes.size)
        state.twitchSubscriberEmotes.mapTo(known) { it.id }
        state.twitchGlobalEmotes.mapTo(known) { it.id }
        if (emoteIds.all { it in known }) return
        refresh()
    }

    fun onEntitlementGranted() {
        val userId = getState().currentUserId
        if (userId.isEmpty()) return
        gateway.invalidate(userId)
        grantJob?.cancel()
        grantJob = scope.launch {
            GRANT_RETRIES_MS.forEach { wait ->
                delay(wait)
                lastForcedAtMs = Long.MIN_VALUE / 2
                load(force = true)?.join()
            }
        }
    }

    fun reset() {
        loadJob?.cancel()
        grantJob?.cancel()
        loadJob = null
        grantJob = null
    }

    private fun refresh() {
        val time = now()
        if (time - lastForcedAtMs < FORCE_GAP_MS) return
        lastForcedAtMs = time
        load(force = true)
    }

    private fun load(force: Boolean): Job? {
        val snapshot = getState()
        if (snapshot.currentAccessToken.isEmpty() || snapshot.currentUserId.isEmpty()) return null
        val request = UserEmotesRequest(
            accessToken = snapshot.currentAccessToken,
            userId = snapshot.currentUserId,
            broadcasterId = snapshot.channelId.takeIf { it.isNotEmpty() }
        )
        if (!force && loadJob?.isActive == true) return loadJob
        loadJob?.cancel()
        return scope.launch {
            val emotes = gateway.usableEmotes(request, force) ?: return@launch
            apply(request, emotes)
        }.also { loadJob = it }
    }

    private fun apply(request: UserEmotesRequest, emotes: List<GenericEmote>) {
        var changed = false
        update { state ->
            val sameSession = state.currentUserId == request.userId &&
                state.channelId == request.broadcasterId.orEmpty()
            if (!sameSession || state.twitchSubscriberEmotes == emotes) return@update state
            changed = state.twitchSubscriberEmotes.idsDiffer(emotes)
            state.copy(twitchSubscriberEmotes = emotes)
        }
        if (changed) onChanged(request.userId)
    }

    private fun List<GenericEmote>.idsDiffer(other: List<GenericEmote>): Boolean =
        size != other.size || mapTo(HashSet()) { it.id } != other.mapTo(HashSet()) { it.id }

    companion object {
        private const val FORCE_GAP_MS = 45_000L
        private val GRANT_RETRIES_MS = listOf(4_000L, 25_000L)

        private val SELF_GRANT_NOTICES = setOf("sub", "resub", "giftpaidupgrade", "anongiftpaidupgrade", "primepaidupgrade")

        fun grantsEmotes(msgId: String, tags: Map<String, String>, userId: String, login: String): Boolean {
            if (userId.isEmpty() && login.isEmpty()) return false
            return when (msgId.lowercase()) {
                "subgift" -> tags["msg-param-recipient-id"]?.let { it == userId } == true ||
                    tags["msg-param-recipient-user-name"].equals(login, ignoreCase = true) && login.isNotEmpty()
                in SELF_GRANT_NOTICES -> tags["user-id"]?.let { it == userId } == true ||
                    tags["login"].equals(login, ignoreCase = true) && login.isNotEmpty()
                else -> false
            }
        }
    }
}
