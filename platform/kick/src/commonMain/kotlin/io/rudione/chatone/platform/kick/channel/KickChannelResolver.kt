package io.rudione.chatone.platform.kick.channel

import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.platform.kick.api.KickWebApi
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

internal class KickChannelResolver(
    private val api: KickWebApi,
    private val scope: CoroutineScope,
    private val nowMs: () -> Long
) {
    private class Cached(val channel: KickChannel, val storedAtMs: Long)

    private val lock = SynchronizedObject()
    private val cache = LinkedHashMap<String, Cached>()
    private val inFlight = HashMap<String, Deferred<PlatformOutcome<KickChannel>>>()

    suspend fun resolve(slug: String, maxAgeMs: Long = DEFAULT_MAX_AGE_MS): PlatformOutcome<KickChannel> {
        val flight = synchronized(lock) {
            cache[slug]?.takeIf { nowMs() - it.storedAtMs <= maxAgeMs }?.let { return PlatformOutcome.Success(it.channel) }
            inFlight.getOrPut(slug) {
                scope.async(start = CoroutineStart.LAZY) { fetch(slug) }.also { deferred ->
                    deferred.invokeOnCompletion { synchronized(lock) { if (inFlight[slug] === deferred) inFlight.remove(slug) } }
                }
            }
        }
        return flight.await()
    }

    private suspend fun fetch(slug: String): PlatformOutcome<KickChannel> =
        when (val response = api.channel(slug)) {
            is PlatformOutcome.Failure -> response
            is PlatformOutcome.Success -> KickChannelMapper.map(response.value)
                ?.also { channel -> store(slug, channel) }
                ?.let { PlatformOutcome.Success(it) }
                ?: PlatformOutcome.Failure(PlatformFailure.Unexpected(INVALID_CHANNEL))
        }

    private fun store(slug: String, channel: KickChannel) {
        synchronized(lock) {
            val entry = Cached(channel, nowMs())
            cache.remove(slug)
            cache[slug] = entry
            if (channel.ref.slug != slug) cache[channel.ref.slug] = entry
            while (cache.size > CAPACITY) cache.remove(cache.keys.first())
        }
    }

    private companion object {
        const val CAPACITY = 64
        const val DEFAULT_MAX_AGE_MS = 10 * 60 * 1000L
        const val INVALID_CHANNEL = "invalid_channel"
    }
}
