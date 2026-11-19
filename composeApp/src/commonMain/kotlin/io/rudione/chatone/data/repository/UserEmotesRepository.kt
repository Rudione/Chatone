package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.dto.UserEmoteData
import io.rudione.chatone.data.remote.emote.toGenericEmote
import io.rudione.chatone.domain.model.GenericEmote
import io.rudione.chatone.util.Result
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

data class UserEmotesRequest(
    val accessToken: String,
    val userId: String,
    val broadcasterId: String?
)

interface UserEmotesGateway {
    suspend fun usableEmotes(request: UserEmotesRequest, force: Boolean = false): List<GenericEmote>?
    fun invalidate(userId: String)
}

class UserEmotesRepository(
    private val apiClient: TwitchApiClient,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : UserEmotesGateway {

    private class Entry(val emotes: List<GenericEmote>, val fetchedAtMs: Long, val epoch: Int)

    private val lock = SynchronizedObject()
    private val cache = HashMap<String, Entry>()
    private val epochs = HashMap<String, Int>()
    private val fetchLock = Mutex()

    override suspend fun usableEmotes(request: UserEmotesRequest, force: Boolean): List<GenericEmote>? {
        if (request.accessToken.isBlank() || request.userId.isBlank()) return null
        val key = keyOf(request)
        if (!force) fresh(key, request.userId)?.let { return it }
        return fetchLock.withLock {
            if (!force) fresh(key, request.userId)?.let { return@withLock it }
            val epoch = synchronized(lock) { epochs[request.userId] ?: 0 }
            val loaded = fetch(request) ?: return@withLock synchronized(lock) { cache[key]?.emotes }
            synchronized(lock) { cache[key] = Entry(loaded, now(), epoch) }
            loaded
        }
    }

    override fun invalidate(userId: String) {
        if (userId.isBlank()) return
        synchronized(lock) { epochs[userId] = (epochs[userId] ?: 0) + 1 }
    }

    private fun fresh(key: String, userId: String): List<GenericEmote>? = synchronized(lock) {
        val entry = cache[key] ?: return@synchronized null
        val current = entry.epoch == (epochs[userId] ?: 0) && now() - entry.fetchedAtMs <= TTL_MS
        if (current) entry.emotes else null
    }

    private suspend fun fetch(request: UserEmotesRequest): List<GenericEmote>? = try {
        val raw = ArrayList<UserEmoteData>()
        var template = ""
        var cursor: String? = null
        var pages = 0
        var failed = false
        do {
            val page = apiClient.getUserEmotes(request.accessToken, request.userId, request.broadcasterId, cursor)
            if (page !is Result.Success) {
                failed = pages == 0
                break
            }
            if (template.isEmpty()) template = page.data.template
            raw += page.data.data
            cursor = page.data.pagination?.cursor?.takeIf { it.isNotEmpty() }
            pages++
        } while (cursor != null && pages < MAX_PAGES)
        if (failed) null else raw.toGenericEmotes(request.accessToken, template)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("User emotes failed: ${e.message}", tag = TAG)
        null
    }

    private suspend fun List<UserEmoteData>.toGenericEmotes(token: String, template: String): List<GenericEmote> {
        if (isEmpty()) return emptyList()
        val owners = HashMap<String, String>()
        mapNotNull { it.ownerId.takeIf(String::isNotBlank) }.distinct().chunked(USERS_PER_CALL).forEach { chunk ->
            val users = apiClient.getUsers(token, ids = chunk)
            if (users is Result.Success) users.data.data.forEach { owners[it.id] = it.displayName }
        }
        return distinctBy { it.id }.map { it.toGenericEmote(template, owners[it.ownerId].orEmpty()) }
    }

    private fun keyOf(request: UserEmotesRequest): String = "${request.userId}|${request.broadcasterId.orEmpty()}"

    private companion object {
        const val TAG = "UserEmotes"
        const val TTL_MS = 30L * 60_000L
        const val MAX_PAGES = 20
        const val USERS_PER_CALL = 100
    }
}
