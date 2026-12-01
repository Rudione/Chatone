package io.rudione.chatone.platform.kick.realtime

internal sealed interface RealtimeEndpoint {
    val url: String

    data class Centrifugo(override val url: String) : RealtimeEndpoint
    data class Pusher(override val url: String) : RealtimeEndpoint

    companion object {
        private const val KICK_DOMAIN = ".kick.com"
        private val HOST = Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")
        private val PATH = Regex("[A-Za-z0-9/_.-]*")
        private val CREDENTIAL = Regex("[A-Za-z0-9_-]{1,128}")

        fun centrifugo(rawUrl: String): Centrifugo? {
            val rest = rawUrl.trim().takeIf { it.startsWith("wss://") }?.removePrefix("wss://") ?: return null
            val hostEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' || it == ':' || it == '@' }
                .let { if (it < 0) rest.length else it }
            if (hostEnd < rest.length && rest[hostEnd] != '/') return null
            val host = rest.substring(0, hostEnd).lowercase()
            val path = rest.substring(hostEnd)
            if (!HOST.matches(host) || !host.endsWith(KICK_DOMAIN) || !PATH.matches(path)) return null
            return Centrifugo("wss://$host$path")
        }

        fun pusher(appKey: String, cluster: String): Pusher? {
            if (!CREDENTIAL.matches(appKey) || !CREDENTIAL.matches(cluster)) return null
            return Pusher("wss://ws-$cluster.pusher.com/app/$appKey?protocol=7&client=js&version=8.4.0&flash=false")
        }
    }
}
