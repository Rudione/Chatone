package io.rudione.chatone.presentation.components.channel.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Stable
internal class ChannelPickerState(entries: List<ChannelPickerEntry>, val limit: Int) {
    var entries by mutableStateOf(entries)
        private set
    var query by mutableStateOf("")
        private set

    private val selection = mutableStateListOf<String>()

    val selected: List<String> get() = selection.toList()
    val selectedCount: Int get() = selection.size
    val searchable: Boolean get() = entries.size > SEARCH_FROM
    val atLimit: Boolean get() = selection.size >= limit

    val visible: List<ChannelPickerEntry> by derivedStateOf {
        val needle = query.trim()
        val matched = if (needle.isEmpty()) entries else entries.filter {
            it.name.contains(
                needle,
                ignoreCase = true
            ) || it.key.contains(needle, ignoreCase = true)
        }
        matched.sortedWith(ORDER)
    }

    fun isSelected(key: String): Boolean = key in selection

    fun canPick(entry: ChannelPickerEntry): Boolean =
        !entry.taken && (entry.key in selection || !atLimit)

    fun toggle(entry: ChannelPickerEntry) {
        if (entry.taken) return
        if (selection.remove(entry.key)) return
        if (!atLimit) selection += entry.key
    }

    fun updateQuery(value: String) {
        query = value.take(MAX_QUERY)
    }

    fun sync(next: List<ChannelPickerEntry>) {
        entries = next
        val allowed = next.filterNot { it.taken }.map { it.key }.toSet()
        selection.retainAll { it in allowed }
    }

    private companion object {
        const val SEARCH_FROM = 8
        const val MAX_QUERY = 50
        val ORDER = compareBy<ChannelPickerEntry>({ it.taken }, { !it.live })
    }
}

@Composable
internal fun rememberChannelPickerState(
    entries: List<ChannelPickerEntry>,
    limit: Int
): ChannelPickerState {
    val state = remember(limit) { ChannelPickerState(entries, limit) }
    LaunchedEffect(state, entries) { state.sync(entries) }
    return state
}
