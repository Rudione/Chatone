package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.IvrApiClient
import io.rudione.chatone.data.remote.ModLogActionType
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.TwitchGqlClient
import io.rudione.chatone.data.remote.UnbanRequestsApi
import io.github.aakira.napier.Napier
import io.rudione.chatone.domain.model.Badge
import io.rudione.chatone.domain.unban.BanRecord
import io.rudione.chatone.domain.unban.ChatHistoryLine
import io.rudione.chatone.domain.unban.HistoryPage
import io.rudione.chatone.domain.unban.ModeratorComment
import io.rudione.chatone.domain.unban.UnbanException
import io.rudione.chatone.domain.unban.UnbanFailure
import io.rudione.chatone.domain.unban.UnbanFilter
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.domain.unban.UnbanRequestContext
import io.rudione.chatone.domain.unban.UnbanRequestPage
import io.rudione.chatone.domain.unban.UnbanRequestSignal
import io.rudione.chatone.domain.unban.UnbanRequestStatus
import io.rudione.chatone.util.Result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface UnbanRequestsGateway {
    val signals: Flow<UnbanRequestSignal>
    val pendingCounts: StateFlow<Map<String, Int>>
    fun watch(channelId: String)
    suspend fun list(channelId: String, filter: UnbanFilter, cursor: String?): Result<UnbanRequestPage>
    suspend fun context(channelId: String, channelLogin: String, request: UnbanRequest): UnbanRequestContext
    suspend fun messages(channelId: String, userId: String, cursor: String?): Result<HistoryPage<ChatHistoryLine>>
    suspend fun comments(channelId: String, userId: String, cursor: String?): Result<HistoryPage<ModeratorComment>>
    suspend fun addComment(channelId: String, userId: String, text: String): Result<ModeratorComment>
    suspend fun resolve(request: UnbanRequest, approve: Boolean, note: String?): Result<Unit>
}

class UnbanRequestsRepository(
    private val api: UnbanRequestsApi,
    private val helix: TwitchApiClient,
    private val gql: TwitchGqlClient,
    private val ivr: IvrApiClient,
    private val sessions: ViewerSessionProvider,
    private val hub: AutoModHub,
    scope: CoroutineScope
) : UnbanRequestsGateway {

    private val avatars = mutableMapOf<String, String>()
    private val _pendingCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val pendingCounts: StateFlow<Map<String, Int>> = _pendingCounts.asStateFlow()
    override val signals: Flow<UnbanRequestSignal> = hub.unbanSignals

    init {
        scope.launch {
            hub.unbanSignals.collect { signal ->
                val delta = if (signal is UnbanRequestSignal.Created) 1 else -1
                _pendingCounts.update { counts ->
                    val current = counts[signal.channelId] ?: return@update counts
                    counts + (signal.channelId to (current + delta).coerceAtLeast(0))
                }
            }
        }
    }

    override fun watch(channelId: String) = hub.watchUnbanRequests(channelId)

    override suspend fun list(channelId: String, filter: UnbanFilter, cursor: String?): Result<UnbanRequestPage> {
        val session = sessions.current() ?: return noAccount()
        val result = when (filter) {
            UnbanFilter.PENDING -> api.list(session.helixToken, channelId, session.userId, UnbanRequestStatus.PENDING, cursor)
            UnbanFilter.RESOLVED -> coroutineScope {
                val approved = async { api.list(session.helixToken, channelId, session.userId, UnbanRequestStatus.APPROVED, null) }
                val denied = async { api.list(session.helixToken, channelId, session.userId, UnbanRequestStatus.DENIED, null) }
                val pages = listOf(approved.await(), denied.await())
                pages.firstOrNull { it is Result.Error }?.takeIf { pages.all { page -> page !is Result.Success } }
                    ?: Result.Success(
                        UnbanRequestPage(
                            requests = pages.flatMap { (it as? Result.Success)?.data?.requests.orEmpty() }
                                .sortedByDescending { it.resolvedAtMs ?: it.createdAtMs },
                            cursor = null
                        )
                    )
            }
        }
        if (result !is Result.Success) return result
        val withAvatars = result.data.copy(requests = withAvatars(session.helixToken, result.data.requests))
        if (filter == UnbanFilter.PENDING && cursor == null) {
            _pendingCounts.update { it + (channelId to withAvatars.requests.size) }
        }
        return Result.Success(withAvatars)
    }

    override suspend fun context(channelId: String, channelLogin: String, request: UnbanRequest): UnbanRequestContext {
        val session = sessions.current() ?: return UnbanRequestContext()
        return coroutineScope {
            val dossier = async { guarded { gql.getUserDossier(request.userLogin, channelId, session.gqlToken) } }
            val subAge = async { guarded { ivr.getSubAge(request.userLogin, channelLogin) } }
            val modLog = async { guarded { gql.getModLogSummary(channelId, request.userId, session.gqlToken) } }
            val color = async { guarded { (helix.getUserChatColor(session.helixToken, request.userId) as? Result.Success)?.data } }
            val badges = async { guarded { gql.getUserDisplayBadges(request.userLogin, channelLogin, session.gqlToken) }.orEmpty() }
            val helixBan = if (session.userId == channelId) {
                async { guarded { (api.banOf(session.helixToken, channelId, request.userId) as? Result.Success)?.data } }
            } else null
            val profile = dossier.await()
            val sub = subAge.await()
            val summary = modLog.await()
            UnbanRequestContext(
                accountCreatedAtMs = profile?.createdAtEpochMs,
                followedAtMs = profile?.followedChannelAtEpochMs ?: UnbanRequestsApi.epochOf(sub?.followedAt),
                subscriptionTier = tierOf(profile?.subscriptionTier) ?: tierOf(sub?.tier),
                subscribedMonths = sub?.cumulativeMonths?.takeIf { it > 0 },
                giftedBy = sub?.gifterName,
                ban = helixBan?.await() ?: summary?.actions?.firstOrNull { it.type == ModLogActionType.BAN }?.let { action ->
                    BanRecord(reason = action.label, bannedAtMs = action.timestampMs, moderatorName = action.moderatorLogin, expiresAtMs = null)
                },
                banCount = summary?.counts?.get(ModLogActionType.BAN),
                timeoutCount = summary?.counts?.get(ModLogActionType.TIMEOUT),
                chatColor = color.await(),
                badges = badges.await().map { Badge(id = it.setId, version = it.version, imageUrl = it.imageUrl, tooltip = it.title, setId = it.setId) }
            )
        }
    }

    override suspend fun messages(channelId: String, userId: String, cursor: String?): Result<HistoryPage<ChatHistoryLine>> {
        val session = sessions.current() ?: return noAccount()
        var next = cursor
        repeat(EMPTY_PAGE_SKIPS + 1) {
            val page = guarded { gql.getUsercardMessagesBySender(channelId, userId, next, session.gqlToken) }
                ?: return Result.Error(UnbanException(UnbanFailure.NETWORK, null))
            val more = page.hasNextPage && !page.nextCursor.isNullOrBlank()
            if (page.messages.isNotEmpty() || !more) {
                return Result.Success(
                    HistoryPage(
                        items = page.messages.map { ChatHistoryLine(it.id, it.text, it.sentAtEpochMs, it.isDeleted) },
                        cursor = page.nextCursor,
                        hasMore = more
                    )
                )
            }
            next = page.nextCursor
        }
        return Result.Success(HistoryPage(emptyList(), next, hasMore = !next.isNullOrBlank()))
    }

    override suspend fun comments(channelId: String, userId: String, cursor: String?): Result<HistoryPage<ModeratorComment>> {
        val session = sessions.current() ?: return noAccount()
        return api.comments(session.gqlToken, channelId, userId, cursor)
    }

    override suspend fun addComment(channelId: String, userId: String, text: String): Result<ModeratorComment> {
        val session = sessions.current() ?: return noAccount()
        return api.addComment(session.gqlToken, channelId, userId, text)
    }

    override suspend fun resolve(request: UnbanRequest, approve: Boolean, note: String?): Result<Unit> {
        val session = sessions.current() ?: return noAccount()
        val helixResult = if (session.hasScope(MANAGE_SCOPE)) {
            api.resolveWithHelix(session.helixToken, request.channelId, session.userId, request.id, approve, note)
        } else null
        val result = if (helixResult == null || helixResult.isFailure(UnbanFailure.NO_ACCESS)) {
            api.resolveWithGql(session.gqlToken, request.id, approve, note)
        } else helixResult
        if (result is Result.Success) {
            _pendingCounts.update { counts ->
                val current = counts[request.channelId] ?: return@update counts
                counts + (request.channelId to (current - 1).coerceAtLeast(0))
            }
        }
        return result
    }

    private suspend fun withAvatars(token: String, requests: List<UnbanRequest>): List<UnbanRequest> {
        val missing = requests.map { it.userId }.filter { it !in avatars }.distinct()
        missing.chunked(USERS_PER_CALL).forEach { ids ->
            val users = (helix.getUsers(token, ids = ids) as? Result.Success)?.data?.data.orEmpty()
            users.forEach { user -> if (user.profileImageUrl.isNotBlank()) avatars[user.id] = user.profileImageUrl }
        }
        return requests.map { request -> request.copy(avatarUrl = request.avatarUrl ?: avatars[request.userId]) }
    }

    private fun tierOf(raw: String?): Int? {
        val value = raw?.filter { it.isDigit() }?.toIntOrNull() ?: return null
        return when {
            value >= 1000 -> value / 1000
            value in 1..3 -> value
            else -> null
        }
    }

    private fun Result<Unit>.isFailure(failure: UnbanFailure): Boolean =
        ((this as? Result.Error)?.exception as? UnbanException)?.failure == failure

    private fun <T> noAccount(): Result<T> = Result.Error(UnbanException(UnbanFailure.NO_ACCESS, "No account"))

    private suspend fun <T> guarded(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Unban context call failed: ${e.message}", tag = TAG)
        null
    }

    private companion object {
        const val TAG = "UnbanRequests"
        const val MANAGE_SCOPE = "moderator:manage:unban_requests"
        const val EMPTY_PAGE_SKIPS = 3
        const val USERS_PER_CALL = 100
    }
}
