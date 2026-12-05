package io.rudione.chatone.presentation.chat.multichat

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChannelTab
import io.rudione.chatone.domain.model.ChatPanel
import io.rudione.chatone.presentation.components.channel.picker.ChannelPickerEntry
import io.rudione.chatone.presentation.main.components.sidebar.mixesPlatforms

internal fun panelPickerEntries(
    channels: List<ChannelTab>,
    panels: List<ChatPanel>,
    currentChannel: String
): List<ChannelPickerEntry> {
    val current = normalize(currentChannel)
    val open = panels.mapTo(HashSet()) { normalize(it.channelLogin) }
    val candidates = channels
        .filter { normalize(it.login).let { login -> login.isNotBlank() && login != current } }
        .distinctBy { normalize(it.login) }
    val mixed = mixesPlatforms(candidates.asSequence().map { it.login })
    return candidates.map { tab ->
        val key = normalize(tab.login)
        ChannelPickerEntry(
            key = key,
            name = tab.displayName.ifBlank { key },
            avatarUrl = tab.profileImageUrl,
            live = tab.isLive,
            taken = key in open,
            platform = if (mixed) ChannelRef.platformOfKey(tab.login) else null
        )
    }
}

private fun normalize(login: String): String = login.lowercase().removePrefix("#")
