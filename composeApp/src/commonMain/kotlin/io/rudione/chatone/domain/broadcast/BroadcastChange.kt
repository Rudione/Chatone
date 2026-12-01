package io.rudione.chatone.domain.broadcast

import androidx.compose.runtime.Immutable

@Immutable
data class BroadcastCategoryRef(val id: String, val name: String) {
    val isEmpty: Boolean get() = id.isBlank() && name.isBlank()

    fun sameAs(other: BroadcastCategoryRef): Boolean =
        if (id.isNotBlank() && other.id.isNotBlank()) id == other.id
        else name.trim().equals(other.name.trim(), ignoreCase = true)

    companion object {
        val None = BroadcastCategoryRef("", "")

        fun of(id: String?, name: String?): BroadcastCategoryRef {
            val cleanId = id?.trim()?.takeUnless { it == "0" }.orEmpty()
            return BroadcastCategoryRef(cleanId, name?.trim().orEmpty())
        }
    }
}

@Immutable
sealed interface BroadcastChange {
    data class Title(val before: String, val after: String) : BroadcastChange
    data class Category(val before: BroadcastCategoryRef, val after: BroadcastCategoryRef) : BroadcastChange
    data class Tags(val added: List<String>, val removed: List<String>) : BroadcastChange
    data class Language(val before: String, val after: String) : BroadcastChange
}

@Immutable
data class StreamUpdate(
    val id: String,
    val channelId: String,
    val atMs: Long,
    val changes: List<BroadcastChange>
)

enum class BroadcastSource { POLL, PUSH, OWN_EDIT }

data class BroadcastReading(
    val title: String? = null,
    val category: BroadcastCategoryRef? = null,
    val tags: List<String>? = null,
    val language: String? = null
)

fun interface BroadcastSnapshotSource {
    suspend fun read(channelId: String): BroadcastReading?
}
