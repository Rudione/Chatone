package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.Emote
import io.rudione.chatone.domain.model.EmotePosition
import io.rudione.chatone.platform.kick.KickUrls

internal object KickContentParser {

    data class Parsed(val text: String, val emotes: List<Emote>)

    private const val MAX_CONTENT = 4_000
    private val TOKEN = Regex("""\[emote:(\d{1,12}):([^\[\]\s]{1,100})]""")

    fun parse(raw: String): Parsed {
        val content = KickText.clean(raw, MAX_CONTENT)
        if (content.isEmpty()) return Parsed("", emptyList())
        val text = StringBuilder(content.length)
        val positions = LinkedHashMap<String, MutableList<EmotePosition>>()
        val names = HashMap<String, String>()
        var cursor = 0
        for (match in TOKEN.findAll(content)) {
            text.append(content, cursor, match.range.first)
            if (text.isNotEmpty() && text.last() != ' ') text.append(' ')
            val id = match.groupValues[1]
            val name = match.groupValues[2]
            val start = text.length
            text.append(name)
            positions.getOrPut(id) { mutableListOf() } += EmotePosition(start, text.length - 1)
            names[id] = name
            cursor = match.range.last + 1
            if (cursor < content.length && content[cursor] != ' ') text.append(' ')
        }
        text.append(content, cursor, content.length)
        val result = text.toString().trimEnd()
        val emotes = positions.mapNotNull { (id, spots) ->
            val inside = spots.filter { it.end < result.length }
            if (inside.isEmpty()) null
            else Emote(id = emoteId(id), name = names.getValue(id), positions = inside, imageUrl = KickUrls.emote(id))
        }
        return Parsed(result, emotes)
    }

    fun emoteId(rawId: String): String = "kick-$rawId"
}
