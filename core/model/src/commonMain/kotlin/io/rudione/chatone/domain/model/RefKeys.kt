package io.rudione.chatone.domain.model

internal object RefKeys {
    const val SEPARATOR = ':'
    private const val FORBIDDEN = ":/?#\\\"'<>%&"

    fun isValidPart(part: String, maxLength: Int): Boolean =
        part.length in 1..maxLength && part.none { it.isWhitespace() || it.isISOControl() || it in FORBIDDEN }

    fun split(key: String): Pair<String, String>? {
        val index = key.indexOf(SEPARATOR)
        if (index <= 0 || index == key.lastIndex) return null
        return key.substring(0, index) to key.substring(index + 1)
    }
}
