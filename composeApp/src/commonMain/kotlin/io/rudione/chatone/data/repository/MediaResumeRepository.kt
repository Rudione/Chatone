package io.rudione.chatone.data.repository

import com.russhwolf.settings.Settings
import io.rudione.chatone.domain.media.MediaResume
import io.rudione.chatone.domain.media.MediaResumePolicy

class MediaResumeRepository(private val settings: Settings) : MediaResume {

    override fun position(key: String): Int? = read()[key]

    override fun remember(key: String, positionSeconds: Int, durationSeconds: Int) {
        if (!SAFE_KEY.matches(key)) return
        val entries = LinkedHashMap(read())
        entries.remove(key)
        if (MediaResumePolicy.worthKeeping(positionSeconds, durationSeconds)) entries[key] =
            positionSeconds
        val kept = entries.entries.toList().takeLast(MAX_ENTRIES)
        settings.putString(
            KEY,
            kept.joinToString(ENTRY_SEPARATOR) { "${it.key}$VALUE_SEPARATOR${it.value}" })
    }

    private fun read(): Map<String, Int> {
        val raw = settings.getString(KEY, "")
        if (raw.isEmpty()) return emptyMap()
        return raw.split(ENTRY_SEPARATOR).mapNotNull { entry ->
            val key = entry.substringBefore(VALUE_SEPARATOR)
            val value = entry.substringAfter(VALUE_SEPARATOR, "").toIntOrNull()
            if (value == null || !SAFE_KEY.matches(key)) null else key to value
        }.toMap(LinkedHashMap())
    }

    private companion object {
        const val KEY = "media_resume_positions"
        const val MAX_ENTRIES = 60
        const val ENTRY_SEPARATOR = ";"
        const val VALUE_SEPARATOR = ":"
        val SAFE_KEY = Regex("^[A-Za-z0-9_-]{1,120}$")
    }
}
