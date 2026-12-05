package io.rudione.chatone.data.download

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import io.rudione.chatone.domain.download.DownloadFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.io.Sink

internal class DownloadError(val failure: DownloadFailure) : Exception(failure.name)

internal class DownloadTransfer(private val httpClient: HttpClient) {

    suspend fun bytes(url: String, maxBytes: Long): ByteArray = retrying {
        val response = httpClient.get(url) { timeout { requestTimeoutMillis = SEGMENT_TIMEOUT_MS } }
        if (!response.status.isSuccess()) throw DownloadError(failureOf(response.status.value))
        if ((response.contentLength() ?: 0L) > maxBytes) throw DownloadError(DownloadFailure.SOURCE)
        response.bodyAsBytes().also { if (it.size > maxBytes) throw DownloadError(DownloadFailure.SOURCE) }
    }

    suspend fun stream(url: String, sink: Sink, onProgress: (written: Long, total: Long?) -> Unit) {
        try {
            httpClient.prepareGet(url) { timeout { requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS } }.execute { response ->
                if (!response.status.isSuccess()) throw DownloadError(failureOf(response.status.value))
                val total = response.contentLength()
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(CHUNK_BYTES)
                var written = 0L
                while (true) {
                    val read = channel.readAvailable(buffer, 0, buffer.size)
                    if (read < 0) break
                    if (read == 0) continue
                    write(sink, buffer, read)
                    written += read
                    onProgress(written, total)
                }
                if (total != null && written < total) throw DownloadError(DownloadFailure.NETWORK)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: DownloadError) {
            throw e
        } catch (e: Exception) {
            throw DownloadError(DownloadFailure.NETWORK)
        }
    }

    fun write(sink: Sink, bytes: ByteArray, length: Int = bytes.size) {
        try {
            sink.write(bytes, 0, length)
        } catch (e: Exception) {
            throw DownloadError(DownloadFailure.STORAGE)
        }
    }

    private fun failureOf(status: Int): DownloadFailure =
        if (status >= 500 || status == 429) DownloadFailure.NETWORK else DownloadFailure.SOURCE

    private suspend fun <T> retrying(block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: DownloadError) {
                if (e.failure != DownloadFailure.NETWORK || ++attempt >= ATTEMPTS) throw e
            } catch (e: Exception) {
                if (++attempt >= ATTEMPTS) throw DownloadError(DownloadFailure.NETWORK)
            }
            delay(BACKOFF_MS * attempt)
        }
    }

    private companion object {
        const val CHUNK_BYTES = 64 * 1024
        const val ATTEMPTS = 4
        const val BACKOFF_MS = 1_500L
        const val SEGMENT_TIMEOUT_MS = 90_000L
    }
}
