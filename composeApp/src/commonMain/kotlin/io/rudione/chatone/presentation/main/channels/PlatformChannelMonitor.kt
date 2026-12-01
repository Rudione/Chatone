package io.rudione.chatone.presentation.main.channels

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.channel.ChannelProfile
import io.rudione.chatone.domain.platform.getOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal class PlatformChannelMonitor(private val registry: PlatformRegistry) {

    suspend fun profiles(keys: Collection<String>): Map<String, ChannelProfile> {
        val channels = keys.asSequence()
            .filterNot(ChannelRef::isTwitchKey)
            .mapNotNull(ChannelRef::fromKey)
            .distinct()
            .take(MAX_CHANNELS)
            .toList()
        if (channels.isEmpty()) return emptyMap()
        val result = HashMap<String, ChannelProfile>(channels.size)
        channels.chunked(CONCURRENCY).forEach { batch ->
            coroutineScope {
                batch.map { channel ->
                    async { channel.key to registry[channel.platform]?.directory?.profile(channel)?.getOrNull() }
                }.awaitAll()
            }.forEach { (key, profile) -> if (profile != null) result[key] = profile }
        }
        return result
    }

    private companion object {
        const val MAX_CHANNELS = 100
        const val CONCURRENCY = 4
    }
}
