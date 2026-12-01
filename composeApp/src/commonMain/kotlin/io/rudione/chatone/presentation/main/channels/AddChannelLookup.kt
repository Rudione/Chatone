package io.rudione.chatone.presentation.main.channels

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.channel.ChannelLink
import io.rudione.chatone.domain.platform.channel.ChannelProfile
import io.rudione.chatone.domain.platform.getOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class AddChannelLookup(
    private val registry: PlatformRegistry,
    private val scope: CoroutineScope,
    private val onPreview: (preview: ChannelProfile?, loading: Boolean) -> Unit
) {
    private var job: Job? = null

    fun platformFor(query: String, selected: PlatformId): PlatformId {
        if (ChannelLink.parse(query) == null) return selected
        return registry.locate(query, selected)?.platform ?: selected
    }

    fun resolve(query: String, platform: PlatformId): ChannelRef? = registry.locate(query, platform)

    fun lookup(query: String, platform: PlatformId) {
        job?.cancel()
        val channel = if (platform == PlatformId.Twitch) null else resolve(query, platform)
        if (channel == null || channel.platform == PlatformId.Twitch) {
            onPreview(null, false)
            return
        }
        job = scope.launch {
            onPreview(null, true)
            delay(DEBOUNCE_MS)
            val profile = registry[channel.platform]?.directory?.profile(channel)?.getOrNull()
            onPreview(profile, false)
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    private companion object {
        const val DEBOUNCE_MS = 350L
    }
}
