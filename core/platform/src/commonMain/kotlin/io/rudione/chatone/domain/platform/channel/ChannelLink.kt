package io.rudione.chatone.domain.platform.channel

data class ChannelLink(
    val host: String,
    val segments: List<String>,
    val query: Map<String, String>
) {
    fun segment(index: Int): String? = segments.getOrNull(index)

    companion object {
        const val MAX_INPUT_LENGTH = 512
        private const val MAX_QUERY_PARAMS = 16
        private val HOST = Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")
        private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
        private val HOST_PREFIXES = listOf("www.", "m.", "mobile.")

        fun parse(input: String): ChannelLink? {
            val trimmed = input.trim()
            if (trimmed.isEmpty() || trimmed.length > MAX_INPUT_LENGTH) return null
            val withoutScheme = SCHEME.find(trimmed)?.let { match ->
                val scheme = match.value.lowercase()
                if (scheme != "https://" && scheme != "http://") return null
                trimmed.substring(match.range.last + 1)
            } ?: trimmed
            val beforeFragment = withoutScheme.substringBefore('#')
            val authorityEnd = beforeFragment.indexOfFirst { it == '/' || it == '?' }.let { if (it < 0) beforeFragment.length else it }
            val authority = beforeFragment.substring(0, authorityEnd)
            if ('@' in authority) return null
            val host = normalizeHost(authority.substringBefore(':')) ?: return null
            val rest = beforeFragment.substring(authorityEnd)
            val path = rest.substringBefore('?')
            val segments = path.split('/').filter { it.isNotEmpty() }
            val query = rest.substringAfter('?', "")
                .split('&')
                .asSequence()
                .filter { it.isNotEmpty() }
                .take(MAX_QUERY_PARAMS)
                .associate { pair -> pair.substringBefore('=') to pair.substringAfter('=', "") }
            return ChannelLink(host, segments, query)
        }

        private fun normalizeHost(raw: String): String? {
            var host = raw.lowercase().trimEnd('.')
            HOST_PREFIXES.firstOrNull { host.startsWith(it) }?.let { host = host.removePrefix(it) }
            return host.takeIf { HOST.matches(it) }
        }
    }
}
