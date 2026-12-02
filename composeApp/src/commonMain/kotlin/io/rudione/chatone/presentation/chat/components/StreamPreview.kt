package io.rudione.chatone.presentation.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import io.rudione.chatone.data.remote.dto.ChannelData
import io.rudione.chatone.presentation.components.LocalStreamerPrivacy
import kotlin.time.Clock

internal object StreamPreview {
    const val WIDTH = 640
    const val HEIGHT = 360
    private const val FRESH_WINDOW_MS = 3 * 60_000L

    fun url(stream: ChannelData, nowMs: Long = Clock.System.now().toEpochMilliseconds()): String? {
        val template = stream.thumbnailUrl.takeIf { it.isNotBlank() } ?: return null
        val sized = template.replace("{width}", WIDTH.toString()).replace("{height}", HEIGHT.toString())
        val separator = if ('?' in sized) '&' else '?'
        return "$sized${separator}t=${nowMs / FRESH_WINDOW_MS}"
    }
}

@Composable
internal fun PrefetchStreamPreview(stream: ChannelData?) {
    if (stream == null || LocalStreamerPrivacy.current.thumbnailsHidden) return
    val context = LocalPlatformContext.current
    val url = StreamPreview.url(stream) ?: return
    LaunchedEffect(url) {
        SingletonImageLoader.get(context).enqueue(ImageRequest.Builder(context).data(url).build())
    }
}
