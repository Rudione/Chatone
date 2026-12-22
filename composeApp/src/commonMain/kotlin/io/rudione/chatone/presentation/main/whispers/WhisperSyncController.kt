package io.rudione.chatone.presentation.main.whispers

import io.rudione.chatone.util.system.delayUntilForeground
import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.WhisperThreadsApi
import io.rudione.chatone.data.repository.ViewerSession
import io.rudione.chatone.data.repository.ViewerSessionProvider
import io.rudione.chatone.domain.model.WhisperConversation
import io.rudione.chatone.domain.whisper.WhisperInbox
import io.rudione.chatone.domain.whisper.WhisperThread
import io.rudione.chatone.util.Result
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

class WhisperSyncController(
    private val api: WhisperThreadsApi,
    private val sessions: ViewerSessionProvider,
    private val helix: TwitchApiClient,
    private val scope: CoroutineScope,
    private val view: View
) {
    interface View {
        val activeUserId: String?
        val panelOpen: Boolean
        val conversations: List<WhisperConversation>
        fun apply(transform: (List<WhisperConversation>) -> List<WhisperConversation>)
    }

    private val refreshLock = Mutex()
    private val threadIds = mutableMapOf<String, String>()
    private val openJobs = mutableMapOf<String, Job>()
    private val avatarLookups = mutableSetOf<String>()
    private var accountId: String? = null
    private var pollJob: Job? = null
    private var pendingRefresh: Job? = null
    private var pausedUntil = 0L

    fun start() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                refresh()
                delayUntilForeground(if (view.panelOpen) PANEL_POLL_MS else IDLE_POLL_MS)
            }
        }
    }

    fun refreshSoon(delayMs: Long = REFRESH_DELAY_MS) {
        pendingRefresh?.cancel()
        pendingRefresh = scope.launch {
            delay(delayMs)
            refresh()
        }
    }

    fun open(userId: String) {
        if (userId.isBlank() || openJobs[userId]?.isActive == true) return
        openJobs[userId] = scope.launch {
            val session = sessionOrNull() ?: return@launch
            loadThread(session, userId)
            fillAvatars(session)
        }
    }

    fun onIncoming(userId: String) {
        if (userId == view.activeUserId && view.panelOpen) open(userId) else refreshSoon()
        scope.launch { sessionOrNull()?.let { fillAvatars(it) } }
    }

    private suspend fun refresh() = refreshLock.withLock {
        if (now() < pausedUntil) return@withLock
        val session = sessionOrNull() ?: return@withLock
        when (val result = api.threads(session.gqlToken, session.userId)) {
            is Result.Success -> merge(result.data)
            is Result.Error -> pause(result.exception)
            Result.Loading -> Unit
        }
        fillAvatars(session)
    }

    private suspend fun loadThread(session: ViewerSession, userId: String) {
        val threadId = threadIds[userId] ?: WhisperInbox.threadIdOf(session.userId, userId)
        val thread = when (val result = api.thread(session.gqlToken, threadId, session.userId)) {
            is Result.Success -> result.data
            is Result.Error -> return Napier.w("Whisper thread load failed: ${result.exception.message}", tag = TAG)
            Result.Loading -> return
        }
        merge(listOf(thread))
        val lastId = thread.lastMessageId ?: return
        if (thread.unreadCount <= 0 || userId != view.activeUserId) return
        when (val marked = api.markRead(session.gqlToken, thread.id, lastId)) {
            is Result.Error -> Napier.w("Whisper mark-read failed: ${marked.exception.message}", tag = TAG)
            else -> Unit
        }
    }

    private fun merge(threads: List<WhisperThread>) {
        threads.forEach { threadIds[it.peer.id] = it.id }
        val active = view.activeUserId.takeIf { view.panelOpen }
        view.apply { WhisperInbox.applyThreads(it, threads, active) }
    }

    private suspend fun fillAvatars(session: ViewerSession) {
        val missing = view.conversations
            .filter { it.avatarUrl.isBlank() && it.userId.isNotBlank() && it.userId !in avatarLookups }
            .map { it.userId }
            .take(HELIX_BATCH)
        if (missing.isEmpty()) return
        avatarLookups += missing
        val users = (helix.getUsers(accessToken = session.helixToken, ids = missing) as? Result.Success)?.data?.data ?: run {
            avatarLookups -= missing.toSet()
            return
        }
        val byId = users.associateBy { it.id }
        view.apply { list ->
            list.map { conversation ->
                val user = byId[conversation.userId] ?: return@map conversation
                conversation.copy(
                    avatarUrl = conversation.avatarUrl.ifBlank { user.profileImageUrl },
                    username = conversation.username.ifBlank { user.login },
                    displayName = conversation.displayName.ifBlank { user.displayName }
                )
            }
        }
    }

    private suspend fun sessionOrNull(): ViewerSession? {
        val session = sessions.current() ?: return null
        if (session.userId != accountId) {
            accountId = session.userId
            threadIds.clear()
            avatarLookups.clear()
            pausedUntil = 0L
        }
        return session
    }

    private fun pause(error: Throwable) {
        Napier.w("Whisper sync paused: ${error.message}", tag = TAG)
        pausedUntil = now() + PAUSE_MS
    }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private companion object {
        const val TAG = "WhisperSync"
        const val PANEL_POLL_MS = 20_000L
        const val IDLE_POLL_MS = 60_000L
        const val REFRESH_DELAY_MS = 1_500L
        const val PAUSE_MS = 5 * 60_000L
        const val HELIX_BATCH = 100
    }
}
