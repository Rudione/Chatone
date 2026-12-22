package io.rudione.chatone.data.repository

import io.rudione.chatone.data.local.ChatoneDatabase
import io.rudione.chatone.domain.model.ChannelFolder

class ChannelFolderRepository(
    private val database: ChatoneDatabase
) {
    private val queries get() = database.channelFolderQueries

    fun getAllFolders(): List<ChannelFolder> {
        return queries.getAllFolders().executeAsList().map { entity ->
            ChannelFolder(
                id = entity.id,
                name = entity.name,
                color = entity.color,
                isExpanded = entity.isExpanded != 0L
            )
        }
    }

    fun insertFolder(folder: ChannelFolder, sortOrder: Int = 0) {
        val expanded = if (folder.isExpanded) 1L else 0L
        database.transaction {
            if (queries.getFolderById(folder.id).executeAsOneOrNull() == null) {
                queries.insertFolder(folder.id, folder.name, folder.color, sortOrder.toLong(), expanded)
            } else {
                queries.updateFolder(folder.name, folder.color, sortOrder.toLong(), expanded, folder.id)
            }
        }
    }

    fun updateFolderName(folderId: String, name: String) {
        queries.updateFolderName(name = name, id = folderId)
    }

    fun updateFolderColor(folderId: String, color: String) {
        queries.updateFolderColor(color = color, id = folderId)
    }

    fun updateFolderExpanded(folderId: String, expanded: Boolean) {
        queries.updateFolderExpanded(isExpanded = if (expanded) 1L else 0L, id = folderId)
    }

    fun deleteFolder(folderId: String) {
        database.transaction {
            queries.removeAllChannelsFromFolder(folderId)
            queries.deleteFolder(id = folderId)
        }
    }

    internal fun moveChannel(channelKey: String, to: String?) {
        database.transaction {
            if (to != null) requireNotNull(queries.getFolderById(to).executeAsOneOrNull())
            // Legacy databases can contain more than one previous membership.
            queries.removeAllFoldersForChannel(channelKey)
            if (to != null) addChannelToFolder(channelKey, to)
        }
    }

    fun addChannelToFolder(channelId: String, folderId: String, sortOrder: Int = 0) {
        queries.addChannelToFolder(
            channelId = channelId,
            folderId = folderId,
            sortOrder = sortOrder.toLong()
        )
    }

    fun removeChannelFromFolder(channelId: String, folderId: String) {
        queries.removeChannelFromFolder(channelId = channelId, folderId = folderId)
    }

    fun getChannelLoginsInFolder(folderId: String): List<String> {
        return queries.getChannelIdsInFolder(folderId).executeAsList()
    }
}
