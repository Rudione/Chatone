package io.rudione.chatone.domain.broadcast

sealed interface TagAddition {
    data class Added(val tags: List<String>) : TagAddition
    data object Invalid : TagAddition
    data object Duplicate : TagAddition
    data object Full : TagAddition
}

object BroadcastRules {
    const val MAX_TITLE = 140
    const val MAX_TAGS = 10
    const val MAX_TAG_LENGTH = 25
    const val MAX_MARKER = 140
    const val MAX_SEARCH = 60

    fun cleanTitle(raw: String): String = raw.replace('\n', ' ').replace('\r', ' ').take(MAX_TITLE)

    fun cleanMarker(raw: String): String = raw.replace('\n', ' ').replace('\r', ' ').take(MAX_MARKER)

    fun normalizeTag(raw: String): String = raw.trim().removePrefix("#").filter(Char::isLetterOrDigit).take(MAX_TAG_LENGTH)

    fun addTag(tags: List<String>, raw: String): TagAddition {
        val tag = normalizeTag(raw)
        return when {
            tag.isEmpty() -> TagAddition.Invalid
            tags.any { it.equals(tag, ignoreCase = true) } -> TagAddition.Duplicate
            tags.size >= MAX_TAGS -> TagAddition.Full
            else -> TagAddition.Added(tags + tag)
        }
    }

    fun canSave(draft: BroadcastSettings): Boolean = draft.title.isNotBlank() && draft.tags.size <= MAX_TAGS
}
