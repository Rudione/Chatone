package io.rudione.chatone.platform.kick.api

import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.preparePost
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.HttpStatement
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentLength
import io.ktor.http.content.TextContent
import io.ktor.utils.io.readBuffer
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.util.network.isRetryableFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.io.readByteArray
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

internal class KickHttp(private val client: HttpClient, private val json: Json) {

    suspend fun <T> get(url: String, strategy: DeserializationStrategy<T>, maxBytes: Int, bearer: String? = null): PlatformOutcome<T> =
        execute(strategy, maxBytes) {
            client.prepareGet(url) {
                accept(ContentType.Application.Json)
                bearer?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            }
        }

    suspend fun <T> post(
        url: String,
        body: JsonObject,
        strategy: DeserializationStrategy<T>,
        maxBytes: Int,
        bearer: String? = null
    ): PlatformOutcome<T> =
        execute(strategy, maxBytes) {
            client.preparePost(url) {
                accept(ContentType.Application.Json)
                bearer?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                setBody(TextContent(body.toString(), ContentType.Application.Json))
            }
        }

    suspend fun <T> send(
        method: HttpMethod,
        url: String,
        body: JsonObject?,
        strategy: DeserializationStrategy<T>,
        maxBytes: Int,
        bearer: String
    ): PlatformOutcome<T> =
        execute(strategy, maxBytes) {
            client.prepareRequest(url) {
                this.method = method
                accept(ContentType.Application.Json)
                header(HttpHeaders.Authorization, "Bearer $bearer")
                body?.let { setBody(TextContent(it.toString(), ContentType.Application.Json)) }
            }
        }

    suspend fun call(method: HttpMethod, url: String, body: JsonObject?, bearer: String): PlatformOutcome<Unit> = try {
        withTimeout(REQUEST_TIMEOUT_MS) {
            client.prepareRequest(url) {
                this.method = method
                accept(ContentType.Application.Json)
                header(HttpHeaders.Authorization, "Bearer $bearer")
                body?.let { setBody(TextContent(it.toString(), ContentType.Application.Json)) }
            }.execute { response ->
                failureOf(response)?.let { PlatformOutcome.Failure(it) } ?: PlatformOutcome.Success(Unit)
            }
        }
    } catch (e: TimeoutCancellationException) {
        PlatformOutcome.Failure(PlatformFailure.Network)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PlatformOutcome.Failure(if (isRetryableFailure(e)) PlatformFailure.Network else PlatformFailure.Unexpected(e::class.simpleName ?: ERROR))
    }

    suspend fun postWithoutBody(url: String): Boolean = try {
        withTimeout(REQUEST_TIMEOUT_MS) {
            client.preparePost(url).execute { response -> response.status.value in 200..299 }
        }
    } catch (e: TimeoutCancellationException) {
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    private suspend fun <T> execute(
        strategy: DeserializationStrategy<T>,
        maxBytes: Int,
        prepare: suspend () -> HttpStatement
    ): PlatformOutcome<T> = try {
        withTimeout(REQUEST_TIMEOUT_MS) {
            prepare().execute { response ->
                failureOf(response)?.let { return@execute PlatformOutcome.Failure(it) }
                val text = response.readLimited(maxBytes)
                    ?: return@execute PlatformOutcome.Failure(PlatformFailure.Unexpected(TOO_LARGE))
                PlatformOutcome.Success(json.decodeFromString(strategy, text))
            }
        }
    } catch (e: TimeoutCancellationException) {
        PlatformOutcome.Failure(PlatformFailure.Network)
    } catch (e: CancellationException) {
        throw e
    } catch (e: SerializationException) {
        PlatformOutcome.Failure(PlatformFailure.Unexpected(PARSE))
    } catch (e: IllegalArgumentException) {
        PlatformOutcome.Failure(PlatformFailure.Unexpected(PARSE))
    } catch (e: Exception) {
        PlatformOutcome.Failure(if (isRetryableFailure(e)) PlatformFailure.Network else PlatformFailure.Unexpected(e::class.simpleName ?: ERROR))
    }

    private fun failureOf(response: HttpResponse): PlatformFailure? {
        val code = response.status.value
        return when {
            code in 200..299 -> null
            code == 401 -> PlatformFailure.Unauthorized
            code == 403 -> PlatformFailure.Forbidden
            code == 404 -> PlatformFailure.NotFound
            code == 429 -> PlatformFailure.RateLimited(
                response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.coerceIn(1, MAX_RETRY_AFTER_S)?.times(1_000)
            )
            code >= 500 -> PlatformFailure.Network
            else -> PlatformFailure.Unexpected("http_$code")
        }
    }

    private suspend fun HttpResponse.readLimited(maxBytes: Int): String? {
        val declared = contentLength()
        if (declared != null && declared > maxBytes) return null
        val bytes = bodyAsChannel().readBuffer(maxBytes.toLong() + 1).readByteArray()
        if (bytes.size > maxBytes) return null
        return bytes.decodeToString()
    }

    private companion object {
        const val REQUEST_TIMEOUT_MS = 15_000L
        const val MAX_RETRY_AFTER_S = 600L
        const val TOO_LARGE = "too_large"
        const val PARSE = "parse"
        const val ERROR = "error"
    }
}
