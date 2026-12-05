package io.rudione.chatone.data.download

import io.rudione.chatone.domain.download.DownloadRange

internal class HlsSegment(val url: String, val startSeconds: Double, val durationSeconds: Double) {
    val endSeconds: Double get() = startSeconds + durationSeconds
}

internal class HlsMediaPlaylist(val initUrl: String?, val segments: List<HlsSegment>) {
    val durationSeconds: Double get() = segments.lastOrNull()?.endSeconds ?: 0.0
    val fragmented: Boolean get() = initUrl != null
}

internal object HlsVodPlaylist {
    private const val HEADER = "#EXTM3U"
    private const val TAG_INF = "#EXTINF:"
    private const val TAG_MAP = "#EXT-X-MAP:"
    private const val MAX_CHARS = 8_000_000
    private const val MAX_SEGMENTS = 20_000
    private val MapUri = Regex("URI=\"([^\"]+)\"")

    fun parse(text: String, playlistUrl: String): HlsMediaPlaylist? {
        if (text.length > MAX_CHARS) return null
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.firstOrNull() != HEADER) return null
        var initUrl: String? = null
        var pendingDuration: Double? = null
        var clock = 0.0
        val segments = ArrayList<HlsSegment>()
        for (line in lines) {
            when {
                line.startsWith(TAG_MAP) -> MapUri.find(line)?.groupValues?.get(1)?.let { initUrl = resolve(playlistUrl, it) }
                line.startsWith(TAG_INF) -> pendingDuration = line.substring(TAG_INF.length).substringBefore(',').trim().toDoubleOrNull()
                !line.startsWith("#") -> {
                    val duration = pendingDuration ?: continue
                    pendingDuration = null
                    if (duration <= 0.0 || segments.size >= MAX_SEGMENTS) continue
                    segments += HlsSegment(resolve(playlistUrl, line), clock, duration)
                    clock += duration
                }
            }
        }
        if (segments.isEmpty()) return null
        return HlsMediaPlaylist(initUrl, segments)
    }

    fun select(playlist: HlsMediaPlaylist, range: DownloadRange): List<HlsSegment> {
        val start = range.startSeconds.coerceAtLeast(0).toDouble()
        val end = range.lengthSeconds?.let { start + it.coerceAtLeast(1) } ?: Double.MAX_VALUE
        return playlist.segments.filter { it.startSeconds < end && it.endSeconds > start }
    }

    fun resolve(base: String, uri: String): String {
        if (uri.startsWith("https://") || uri.startsWith("http://")) return uri
        val clean = base.substringBefore('?').substringBefore('#')
        if (uri.startsWith("/")) {
            val schemeEnd = clean.indexOf("://")
            val hostEnd = if (schemeEnd < 0) -1 else clean.indexOf('/', schemeEnd + 3)
            return if (hostEnd < 0) clean + uri else clean.substring(0, hostEnd) + uri
        }
        return clean.substringBeforeLast('/') + "/" + uri
    }
}
