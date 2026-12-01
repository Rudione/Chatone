package io.rudione.chatone.platform.kick

internal object KickUrls {
    private const val KICK_DOMAIN = "kick.com"
    private const val MAX_URL_LENGTH = 1_024
    private val HOST = Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")
    private val SAFE_PATH = Regex("[A-Za-z0-9/_.~%+=,-]*")
    private val PLAYBACK_PATH = Regex("[A-Za-z0-9/_.~%+=,?&-]*")
    private const val PLAYBACK_DOMAIN = ".live-video.net"
    private const val MAX_PLAYBACK_URL_LENGTH = 4_096

    fun emote(id: String): String = "https://files.kick.com/emotes/$id/fullsize"

    fun playback(raw: String?): String? {
        val url = raw?.trim()?.replace("\\/", "/") ?: return null
        if (url.length > MAX_PLAYBACK_URL_LENGTH || !url.startsWith("https://")) return null
        val rest = url.removePrefix("https://")
        val hostEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' || it == ':' || it == '@' }
        if (hostEnd <= 0 || rest[hostEnd] != '/') return null
        val host = rest.substring(0, hostEnd).lowercase()
        if (!HOST.matches(host) || !host.endsWith(PLAYBACK_DOMAIN)) return null
        val path = rest.substring(hostEnd).substringBefore('#')
        if (!PLAYBACK_PATH.matches(path) || ".." in path) return null
        return "https://$host$path"
    }

    fun image(raw: String?): String? {
        val url = raw?.trim()?.replace("\\/", "/") ?: return null
        if (url.length > MAX_URL_LENGTH || !url.startsWith("https://")) return null
        val rest = url.removePrefix("https://")
        val hostEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' || it == ':' || it == '@' }
        if (hostEnd <= 0 || rest[hostEnd] != '/') return null
        val host = rest.substring(0, hostEnd).lowercase()
        if (!HOST.matches(host) || !(host == KICK_DOMAIN || host.endsWith(".$KICK_DOMAIN"))) return null
        val path = rest.substring(hostEnd).substringBefore('?').substringBefore('#')
        if (!SAFE_PATH.matches(path) || ".." in path) return null
        return "https://$host$path"
    }
}
