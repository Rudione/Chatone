package io.rudione.chatone.data.local

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.rudione.chatone.data.repository.ChannelFolderRepository
import io.rudione.chatone.data.repository.persistChannel
import io.rudione.chatone.domain.model.Channel
import io.rudione.chatone.domain.model.ChannelFolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class FolderStorageTest {
    @Test
    fun refreshingChannelMetadataKeepsFavoriteAndCreationTime() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            ChatoneDatabase.Schema.create(driver)
            val db = ChatoneDatabase(driver)
            val channel = Channel(id = "42", login = "alice", displayName = "Alice", profileImageUrl = "")
            db.persistChannel(channel, 10)
            db.channelQueries.updateFavorite(1L, "42")
            driver.execute(null, "UPDATE ChannelEntity SET createdAt=123", 0)
            db.persistChannel(channel.copy(displayName = "ALICE"), 20)
            val saved = db.channelQueries.getChannelById("42").executeAsOne()
            assertEquals(1L, saved.isFavorite)
            assertEquals(123L, saved.createdAt)
            assertEquals("ALICE", saved.displayName)
            assertEquals(20L, saved.lastJoinedAt)
        }
    }

    private fun verify(foreignKeys: Boolean) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            driver.execute(null, "PRAGMA foreign_keys=" + if (foreignKeys) "ON" else "OFF", 0)
            ChatoneDatabase.Schema.create(driver)
            val db = ChatoneDatabase(driver)
            val folders = ChannelFolderRepository(db)
            val q = db.channelFolderQueries
            db.channelQueries.insertOrUpdateChannel("42", "alice", "Alice", "", "", 0, 0, "", "", 0, 0)
            db.channelQueries.insertOrUpdateChannel("alice", "bob", "Bob", "", "", 0, 0, "", "", 0, 0)
            db.channelQueries.updateLastJoinedByLogin(123L, "Alice")
            assertEquals(123L, db.channelQueries.getChannelById("42").executeAsOne().lastJoinedAt)
            assertEquals(0L, db.channelQueries.getChannelById("alice").executeAsOne().lastJoinedAt)
            db.channelQueries.deleteChannel("alice")
            val folder = ChannelFolder("f", "First")
            folders.insertFolder(folder)
            folders.addChannelToFolder("alice", "f", 1)
            folders.addChannelToFolder("kick:alice", "f", 2)
            assertEquals(listOf("42"), q.getChannelsInFolder("f").executeAsList().map { it.id })
            assertTrue(q.getUnfolderedChannels().executeAsList().isEmpty())
            folders.insertFolder(folder.copy(name = "Updated"))
            assertEquals(listOf("alice", "kick:alice"), folders.getChannelLoginsInFolder("f"))
            assertFails { folders.moveChannel("alice", "missing") }
            assertEquals(listOf("alice", "kick:alice"), folders.getChannelLoginsInFolder("f"))
            folders.insertFolder(ChannelFolder("g", "Other"))
            folders.insertFolder(ChannelFolder("old", "Stale"))
            folders.addChannelToFolder("kick:alice", "old")
            folders.moveChannel("kick:alice", "g")
            assertTrue(folders.getChannelLoginsInFolder("old").isEmpty())
            assertEquals(listOf("kick:alice"), folders.getChannelLoginsInFolder("g"))
            assertEquals(listOf("alice"), folders.getChannelLoginsInFolder("f"))
            folders.deleteFolder("f")
            assertTrue(folders.getChannelLoginsInFolder("f").isEmpty())
            assertEquals(listOf("42"), q.getUnfolderedChannels().executeAsList().map { it.id })
        }
    }

    @Test fun keysAndDeletionWithForeignKeysEnabled() = verify(true)
    @Test fun keysAndDeletionWithForeignKeysDisabled() = verify(false)
}
