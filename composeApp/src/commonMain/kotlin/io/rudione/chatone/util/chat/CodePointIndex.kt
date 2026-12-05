package io.rudione.chatone.util.chat

import io.rudione.chatone.domain.model.EmotePosition

internal class CodePointIndex(text: String) {
    private val offsets: IntArray = run {
        val buffer = IntArray(text.length + 1)
        var count = 0
        var index = 0
        while (index < text.length) {
            buffer[count++] = index
            val pair =
                text[index].isHighSurrogate() && index + 1 < text.length && text[index + 1].isLowSurrogate()
            index += if (pair) 2 else 1
        }
        buffer[count] = text.length
        if (count == text.length) buffer else buffer.copyOf(count + 1)
    }

    fun range(from: Int, to: Int): EmotePosition? {
        if (from < 0 || to < from || to + 1 >= offsets.size) return null
        return EmotePosition(start = offsets[from], end = offsets[to + 1] - 1)
    }
}
