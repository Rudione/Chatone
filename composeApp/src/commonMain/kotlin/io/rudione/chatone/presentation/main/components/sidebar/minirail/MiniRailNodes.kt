package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.model.ChannelFolder
import io.rudione.chatone.domain.model.ChannelTab

@Immutable
internal sealed interface MiniRailNode {
    val key: String

    data class Folder(val folder: ChannelFolder) : MiniRailNode {
        override val key: String get() = "rail_folder_${folder.id}"
    }

    data class Channel(val tab: ChannelTab, val folderColor: String?) : MiniRailNode {
        override val key: String get() = "rail_ch_${tab.login}"
    }
}

internal fun miniRailNodes(folders: List<ChannelFolder>, openChannels: List<ChannelTab>): List<MiniRailNode> {
    val openByKey = openChannels.associateBy { railKey(it.login) }
    val colorByKey = HashMap<String, String>()
    val emitted = HashSet<String>()
    val out = ArrayList<MiniRailNode>(folders.size + openChannels.size)
    folders.forEach { folder ->
        out += MiniRailNode.Folder(folder)
        folder.channels.forEach { member ->
            val key = railKey(member.login)
            colorByKey[key] = folder.color
            emitted += key
            if (folder.isExpanded) openByKey[key]?.let { out += MiniRailNode.Channel(it, folder.color) }
        }
    }
    openChannels.forEach { tab ->
        val key = railKey(tab.login)
        if (key !in emitted) out += MiniRailNode.Channel(tab, colorByKey[key])
    }
    return out
}

private fun railKey(login: String): String = login.lowercase().removePrefix("#")
