package io.rudione.chatone.platform.kick.chat

internal object KickText {

    fun clean(raw: String, maxLength: Int): String {
        var end = minOf(raw.length, maxLength)
        if (end in 1 until raw.length && raw[end - 1].isHighSurrogate()) end--
        val out = StringBuilder(end)
        var pendingSpace = false
        for (index in 0 until end) {
            val char = raw[index]
            if (char.isWhitespace() || char.isISOControl()) {
                pendingSpace = out.isNotEmpty()
                continue
            }
            if (pendingSpace) {
                out.append(' ')
                pendingSpace = false
            }
            out.append(char)
        }
        return out.toString()
    }
}
