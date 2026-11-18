package io.rudione.chatone.domain.unban

import io.rudione.chatone.domain.model.Badge

enum class UnbanRequestStatus {
    PENDING, APPROVED, DENIED, ACKNOWLEDGED, CANCELED;

    val isResolved: Boolean get() = this != PENDING

    companion object {
        fun of(raw: String?): UnbanRequestStatus = when (raw?.lowercase()) {
            "approved" -> APPROVED
            "denied" -> DENIED
            "acknowledged" -> ACKNOWLEDGED
            "canceled", "cancelled" -> CANCELED
            else -> PENDING
        }
    }
}

enum class UnbanFilter { PENDING, RESOLVED }

data class UnbanRequest(
    val id: String,
    val channelId: String,
    val userId: String,
    val userLogin: String,
    val userName: String,
    val text: String,
    val status: UnbanRequestStatus,
    val createdAtMs: Long,
    val avatarUrl: String? = null,
    val resolvedAtMs: Long? = null,
    val resolverName: String? = null,
    val resolutionText: String? = null
) {
    val label: String get() = userName.ifBlank { userLogin }
}

data class UnbanRequestPage(
    val requests: List<UnbanRequest>,
    val cursor: String?
)

data class BanRecord(
    val reason: String?,
    val bannedAtMs: Long?,
    val moderatorName: String?,
    val expiresAtMs: Long?
)

data class UnbanRequestContext(
    val accountCreatedAtMs: Long? = null,
    val followedAtMs: Long? = null,
    val subscriptionTier: Int? = null,
    val subscribedMonths: Int? = null,
    val giftedBy: String? = null,
    val ban: BanRecord? = null,
    val banCount: Int? = null,
    val timeoutCount: Int? = null,
    val chatColor: String? = null,
    val badges: List<Badge> = emptyList()
)

data class ModeratorComment(
    val id: String,
    val authorName: String,
    val authorColor: String?,
    val text: String,
    val createdAtMs: Long?
)

data class ChatHistoryLine(
    val id: String,
    val text: String,
    val sentAtMs: Long?,
    val deleted: Boolean
)

data class HistoryPage<T>(val items: List<T>, val cursor: String?, val hasMore: Boolean)

sealed interface UnbanRequestSignal {
    val channelId: String

    data class Created(val request: UnbanRequest) : UnbanRequestSignal {
        override val channelId: String get() = request.channelId
    }

    data class Resolved(
        override val channelId: String,
        val requestId: String,
        val status: UnbanRequestStatus,
        val moderatorName: String?,
        val resolutionText: String?,
        val resolvedAtMs: Long
    ) : UnbanRequestSignal
}

enum class UnbanFailure { NO_ACCESS, ALREADY_RESOLVED, NETWORK, UNKNOWN }

class UnbanException(val failure: UnbanFailure, message: String?) : Exception(message)

object UnbanQueue {

    fun merge(current: List<UnbanRequest>, incoming: List<UnbanRequest>): List<UnbanRequest> {
        if (incoming.isEmpty()) return current
        val byId = LinkedHashMap<String, UnbanRequest>(current.size + incoming.size)
        current.forEach { byId[it.id] = it }
        incoming.forEach { fresh -> byId[fresh.id] = byId[fresh.id]?.let { fresh.withKnownDetails(it) } ?: fresh }
        return byId.values.sortedByDescending { it.createdAtMs }
    }

    fun apply(current: List<UnbanRequest>, signal: UnbanRequestSignal, filter: UnbanFilter): List<UnbanRequest> = when (signal) {
        is UnbanRequestSignal.Created ->
            if (filter == UnbanFilter.PENDING) merge(current, listOf(signal.request)) else current
        is UnbanRequestSignal.Resolved -> current.map { request ->
            if (request.id != signal.requestId) request
            else request.copy(
                status = signal.status,
                resolverName = signal.moderatorName ?: request.resolverName,
                resolutionText = signal.resolutionText ?: request.resolutionText,
                resolvedAtMs = signal.resolvedAtMs
            )
        }
    }

    fun visible(requests: List<UnbanRequest>, filter: UnbanFilter): List<UnbanRequest> = when (filter) {
        UnbanFilter.PENDING -> requests.filter { !it.status.isResolved }
        UnbanFilter.RESOLVED -> requests.filter { it.status.isResolved }
    }

    private fun UnbanRequest.withKnownDetails(known: UnbanRequest): UnbanRequest = copy(
        avatarUrl = avatarUrl ?: known.avatarUrl,
        resolverName = resolverName ?: known.resolverName,
        resolutionText = resolutionText ?: known.resolutionText
    )
}

fun UnbanQueue.replacePending(current: List<UnbanRequest>, fresh: List<UnbanRequest>, complete: Boolean): List<UnbanRequest> {
    val freshIds = fresh.mapTo(HashSet(fresh.size)) { it.id }
    val oldest = fresh.minOfOrNull { it.createdAtMs }
    val kept = current.filter { request ->
        request.status.isResolved || request.id in freshIds ||
            (!complete && oldest != null && request.createdAtMs < oldest)
    }
    return merge(kept, fresh)
}
