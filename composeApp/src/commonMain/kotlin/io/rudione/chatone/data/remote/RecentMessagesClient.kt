package io.rudione.chatone.data.remote

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.rudione.chatone.data.chat.core.ChannelKey
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.atomicfu.atomic
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException

@Serializable
data class RecentMessagesResponse(
    val messages: List<String> = emptyList(),
    val error: String? = null,
    @SerialName("error_code") val errorCode: String? = null
)

data class RecentHistoryEvent(val timestamp: Long, val event: IrcEvent)

sealed interface RecentMessagesResult {
    data class Success(
        val messages: List<ChatMessage>,
        val deletedMessageIds: Set<String> = emptySet(),
        val events: List<RecentHistoryEvent> = emptyList()
    ) : RecentMessagesResult

    data object Pending : RecentMessagesResult

    data object Unavailable : RecentMessagesResult

    data object Failed : RecentMessagesResult
}

class RecentMessagesClient(
    private val httpClient: HttpClient,
    private val providers: List<RecentMessagesProvider> = RecentMessagesProvider.defaults
) {
    private val preferred = atomic(0)

    fun rankedProviders(): List<RecentMessagesProvider> {
        val start = preferred.value.mod(providers.size)
        return providers.subList(start, providers.size) + providers.subList(0, start)
    }

    suspend fun getRecentMessages(channel: String, limit: Int = 100): RecentMessagesResult {
        var best: RecentMessagesResult = RecentMessagesResult.Failed
        for (provider in rankedProviders()) {
            val result = fetch(provider, channel, limit)
            if (result is RecentMessagesResult.Success && result.messages.isNotEmpty()) return result
            if (strength(result) > strength(best)) best = result
        }
        return best
    }

    suspend fun fetch(provider: RecentMessagesProvider, channel: String, limit: Int): RecentMessagesResult {
        val channelName = ChannelKey.of(channel) ?: return RecentMessagesResult.Unavailable
        val result = request(provider, channelName, limit.coerceIn(1, MAX_LIMIT))
        rank(provider, result)
        return result
    }

    private suspend fun request(provider: RecentMessagesProvider, channelName: String, limit: Int): RecentMessagesResult = try {
        val response = httpClient.get(provider.urlFor(channelName)) {
            parameter("limit", limit)
            timeout {
                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                connectTimeoutMillis = CONNECT_TIMEOUT_MS
            }
        }.body<RecentMessagesResponse>()
        when {
            response.messages.isNotEmpty() -> IrcHistoryParser.parse(response.messages)
            response.error == null -> RecentMessagesResult.Success(emptyList())
            response.errorCode in PERMANENT_ERROR_CODES -> RecentMessagesResult.Unavailable
            else -> RecentMessagesResult.Pending
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("${provider.name} history failed for $channelName: ${e::class.simpleName}", tag = TAG)
        RecentMessagesResult.Failed
    }

    private fun rank(provider: RecentMessagesProvider, result: RecentMessagesResult) {
        val index = providers.indexOf(provider)
        if (index < 0) return
        when {
            result is RecentMessagesResult.Success && result.messages.isNotEmpty() -> preferred.value = index
            result is RecentMessagesResult.Failed -> preferred.compareAndSet(index, (index + 1) % providers.size)
        }
    }

    private fun strength(result: RecentMessagesResult): Int = when (result) {
        is RecentMessagesResult.Success -> 3
        RecentMessagesResult.Unavailable -> 2
        RecentMessagesResult.Pending -> 1
        RecentMessagesResult.Failed -> 0
    }

    private companion object {
        const val TAG = "RecentMessages"
        const val REQUEST_TIMEOUT_MS = 6_000L
        const val CONNECT_TIMEOUT_MS = 4_000L
        const val MAX_LIMIT = 800

        val PERMANENT_ERROR_CODES = setOf(
            "channel_ignored",
            "channel_not_found",
            "invalid_channel_name"
        )
    }
}
