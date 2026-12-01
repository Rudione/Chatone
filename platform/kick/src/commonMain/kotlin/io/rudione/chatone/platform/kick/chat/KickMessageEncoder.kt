package io.rudione.chatone.platform.kick.chat

internal object KickMessageEncoder {
    private val EMOTE_ID = Regex("\\d{1,12}")
    private val CODE = Regex("[A-Za-z0-9_]{1,100}")

    fun encode(text: String, emoteIds: Map<String, String>, limit: Int): String? {
        val plain = buildString(text.length) {
            text.forEach { c -> append(if (c.isISOControl()) ' ' else c) }
        }.trim()
        if (plain.isEmpty() || plain.length > limit) return null
        if (emoteIds.isEmpty()) return plain
        val encoded = plain.split(' ').joinToString(" ") { word ->
            val id = emoteIds[word]
            if (id != null && EMOTE_ID.matches(id) && CODE.matches(word)) "[emote:$id:$word]" else word
        }
        return if (encoded.length <= limit) encoded else plain
    }

    fun cleanReason(reason: String?, limit: Int): String? =
        reason?.map { if (it.isISOControl()) ' ' else it }?.joinToString("")?.trim()?.take(limit)?.takeIf { it.isNotEmpty() }
}
