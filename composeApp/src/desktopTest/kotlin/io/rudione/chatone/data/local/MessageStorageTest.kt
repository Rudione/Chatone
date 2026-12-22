package io.rudione.chatone.data.local

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.rudione.chatone.data.repository.persistMessages
import io.rudione.chatone.domain.model.ChatMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class MessageStorageTest {
    @Test
    fun recoveryFillsOnlyMissingRowsAndPreservesNewerVersions() = withDb { db ->
        val old = ChatMessage("m", "42", "alice", "u", "bob", "Bob", "original", 1)
        db.persistMessages(listOf(old.copy(message = "newer")))
        repeat(2) {
            db.persistMessages(listOf(old, old.copy(id = "new"), old.copy(id = "new", message = "final")), onlyMissing = true)
        }
        val rows = db.messageQueries.getMessagesByChannel("42", 3).executeAsList()
        assertEquals(2, rows.size)
        assertEquals(mapOf("m" to "newer", "new" to "final"), rows.associate { it.id to it.message })
    }

    @Test
    fun redeliveryDoesNotMarkReadMentionsUnread() = withDb { db ->
        with(db.mentionQueries) {
            fun insert() = insertMention("m", "alice", "bob", "Bob", null, "hello", 42, 0)
            insert()
            markAsRead(channelLogin = "alice", id = "m")
            insert()
            insertMention("m", "kick:alice", "bob", "Bob", null, "other channel", 42, 0)
            insertMention("m", "bob", "bob", "Bob", null, "other Twitch channel", 42, 0)
            val read = getMentions().executeAsList().associate { it.channelLogin to it.isRead }
            assertEquals(mapOf("alice" to 1L, "bob" to 0L, "kick:alice" to 0L), read)
            assertEquals(2L, countUnread().executeAsOne())
        }
    }

    @Test
    fun missingRoomIdDoesNotMergeDistinctTabs() = withDb { db ->
        val original = ChatMessage("m", "", "Alice", "u", "bob", "Bob", "hi", 1)
        db.persistMessages(listOf(original, original.copy(channelName = "alice"),
            original.copy(channelName = "bob"), original.copy(channelName = "kick:alice")))
        for (key in listOf("tab:alice", "tab:bob", "tab:kick:alice")) {
            assertEquals(1L, db.messageQueries.countMessagesByChannel(key).executeAsOne())
        }
    }

    @Test
    fun resolvedRoomWinsAcrossBatchesWithoutMergingOtherTabs() = withDb { db ->
        val unknown = ChatMessage("m", "", "Alice", "u", "bob", "Bob", "temporary", 1)
        val resolved = unknown.copy(channelId = "42", channelName = "alice", message = "confirmed")
        db.persistMessages(listOf(unknown, unknown.copy(channelName = "kick:alice"),
            unknown.copy(channelName = "bob"), unknown.copy(id = "another")))
        db.persistMessages(listOf(resolved))
        db.persistMessages(listOf(unknown))
        with(db.messageQueries) {
            assertEquals(listOf("another"), ids("tab:alice"))
            assertEquals(listOf("m"), ids("tab:kick:alice"))
            assertEquals(listOf("m"), ids("tab:bob"))
            assertEquals("confirmed", getMessagesByChannel("42", 2).executeAsOne().message)
        }
    }

    @Test
    fun mixedBatchDeduplicatesBothOrdersAndPreservesDistinctRooms() = withDb { db ->
        val unknown = ChatMessage("m", "", "alice", "u", "bob", "Bob", "temporary", 1)
        val resolved = unknown.copy(channelId = "42", message = "confirmed")
        db.persistMessages(listOf(unknown, resolved, resolved.copy(channelId = "43"),
            resolved.copy(id = "n"), unknown.copy(id = "n")))
        assertEquals(0L, db.messageQueries.countMessagesByChannel("tab:alice").executeAsOne())
        assertEquals(2L, db.messageQueries.countMessagesByChannel("42").executeAsOne())
        assertEquals(listOf("m"), db.messageQueries.ids("43"))
    }

    @Test
    fun lateBatchCanReachRoomsAndIdsBeyondTheFirstLookupChunk() = withDb { db ->
        val unknown = ChatMessage("m", "", "alice", "u", "bob", "Bob", "temporary", 1)
        db.persistMessages((1..401).map { unknown.copy(channelId = "room-$it", id = "seen-$it") })
        db.persistMessages((1..501).map { unknown.copy(id = "seen-$it") })
        assertEquals(100L, db.messageQueries.countMessagesByChannel("tab:alice").executeAsOne())
        assertEquals(listOf("seen-99"), db.messageQueries.ids("room-99"))
    }

    @Test
    fun equalTimestampPageKeepsTheSameRowsAsRetention() = withDb { db ->
        with(db.messageQueries) {
            for (id in listOf("c", "a", "b")) put("42", id, 100)
            val page = getMessagesByChannel("42", 2).executeAsList().map { it.id }
            assertEquals(listOf("c", "b"), page)
            assertEquals(page, getMessagesByChannelAndUser("42", "7", 2).executeAsList().map { it.id })
            assertEquals(listOf("a", "b", "c"), getRecentMessages("42", 0).executeAsList().map { it.id })
            deleteOldMessages("42", 2)
            assertEquals(page, ids("42"))
        }
    }

    @Test
    fun messagesWithoutIdentityDoNotOverwriteValidHistory() = withDb { db ->
        val message = ChatMessage("m", "", "", "u", "bob", "Bob", "test", 1)
        db.persistMessages(listOf(message, message.copy(id = " "), message.copy(channelName = "alice")))
        assertEquals(0L, db.messageQueries.countMessagesByChannel("").executeAsOne())
        assertEquals(1L, db.messageQueries.countMessagesByChannel("tab:alice").executeAsOne())
    }

    private fun withDb(block: (ChatoneDatabase) -> Unit) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            ChatoneDatabase.Schema.create(driver)
            SchemaHealer.heal(driver)
            block(ChatoneDatabase(driver))
        }
    }

    private fun MessageQueries.put(channel: String, id: String, time: Long, text: String = "test") {
        insertMessage(
            id, channel, channel, "7", "user", "User", text, time, null, "[]", "[]",
            0, 0, 0, 0, 0, 0, "[]"
        )
    }

    private fun MessageQueries.ids(channel: String) =
        getMessagesByChannel(channel, 20).executeAsList().map { it.id }

    private fun checkRetention(channel: String, keep: Long, expected: List<String>, tie: Boolean = false) =
        withDb { db ->
            with(db.messageQueries) {
                for (ch in listOf("A", "B")) {
                    for (n in 1..3) put(ch, ch + n, if (tie && ch == "A" && n == 3) 2L else n.toLong())
                }
                repeat(2) {
                    deleteOldMessages(channel, keep)
                    assertEquals(expected, ids("A"))
                    assertEquals(listOf("B3", "B2", "B1"), ids("B"))
                }
            }
        }

    @Test fun keepsNewestInOneChannel() = checkRetention("A", 1, listOf("A3"))
    @Test fun unknownChannelIsNoOp() = checkRetention("C", 1, listOf("A3", "A2", "A1"))
    @Test fun oversizeLimitIsNoOp() = checkRetention("A", 10, listOf("A3", "A2", "A1"))
    @Test fun zeroClearsOnlySelectedChannel() = checkRetention("A", 0, emptyList())
    @Test fun negativeLimitIsNoOp() = checkRetention("A", -1, listOf("A3", "A2", "A1"))
    @Test fun tiesUseDescendingId() = checkRetention("A", 1, listOf("A3"), tie = true)

    @Test
    fun retriesStayInTheirChannelAndTextRoundTrips() = withDb { db ->
        with(db.messageQueries) {
            val text = "O'Neil \"Привет\" %_\n🎶"
            put("42", "same", 1)
            put("kick:42", "same", 2)
            put("42", "same", 3, text)
            assertEquals(listOf("same"), ids("kick:42"))
            assertEquals(text, getMessagesByChannel("42", 2).executeAsOne().message)
            assertEquals("test", getMessagesByChannel("kick:42", 2).executeAsOne().message)
        }
    }

    @Test
    fun failedBatchRollsBackWithoutBreakingTheFollowingBatch() = withDb { db ->
        val messages = db.messageQueries
        assertFails {
            db.transaction {
                messages.put("A", "1", 1)
                error("interrupted batch")
            }
        }
        db.transaction { messages.put("A", "2", 2) }
        assertEquals(listOf("2"), messages.ids("A"))
    }
}
