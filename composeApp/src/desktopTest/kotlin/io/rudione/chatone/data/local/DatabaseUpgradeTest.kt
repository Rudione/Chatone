package io.rudione.chatone.data.local

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import io.rudione.chatone.data.repository.persistMessages
import io.rudione.chatone.domain.model.ChatMessage
import java.io.File
import java.sql.DriverManager
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class DatabaseUpgradeTest {
    private fun withLegacy(version: Int, test: (File) -> Unit) {
        val dir = createTempDirectory("chatone-upgrade").toFile()
        try {
            val file = File("src/commonMain/sqldelight/databases/1.db").copyTo(File(dir, "test.db"))
            execute(file,
                "PRAGMA foreign_keys=OFF",
                "PRAGMA user_version=$version",
                "INSERT INTO ChannelFolderEntity(id,name) VALUES ('f','test')",
                "INSERT INTO ChannelFolderMapping VALUES ('kick:alice','f',7)",
                "INSERT INTO ChannelFolderMapping VALUES ('gone','deleted',2)",
                "INSERT INTO ChannelFolderMapping VALUES ('kick:alice','deleted',3)",
                "INSERT INTO MessageEntity(id,channelId,channelName,userId,username,displayName,message,timestamp) " +
                    "VALUES ('m1','42','alice','7','user','User','hello',1234)",
                "INSERT INTO AutomodRuleEntity(id,scope,createdAt,updatedAt,pattern) VALUES ('r1','GLOBAL',1,2,'text')"
            )
            test(file)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun execute(file: File, vararg sql: String) {
        DriverManager.getConnection("jdbc:sqlite:" + file.absolutePath).use { connection ->
            connection.createStatement().use { statement -> sql.forEach { statement.execute(it) } }
        }
    }

    private fun SqlDriver.scalar(sql: String): String? = executeQuery(null, sql, { cursor ->
        QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null)
    }, 0).value

    private fun checkUpgraded(file: File) {
        repeat(2) {
            openDesktopDatabase(file).use { driver ->
                val db = ChatoneDatabase(driver)
                assertEquals(DatabaseSchema.version.toString(), driver.scalar("PRAGMA user_version"))
                assertEquals("ok", driver.scalar("PRAGMA integrity_check"))
                assertEquals(null, driver.scalar("PRAGMA foreign_key_check"))
                assertEquals("1", driver.scalar("SELECT count(*) FROM pragma_foreign_key_list('ChannelFolderMapping')"))
                assertEquals("kick:alice", db.channelFolderQueries.getChannelIdsInFolder("f").executeAsOne())
                assertEquals("7", driver.scalar("SELECT sortOrder FROM ChannelFolderMapping WHERE folderId='f'"))
                assertEquals("gone", db.channelFolderQueries.getChannelIdsInFolder("deleted").executeAsOne())
                assertEquals(listOf("f"), db.channelFolderQueries.getFoldersForChannel("kick:alice").executeAsList().map { it.id })
                assertEquals("2", driver.scalar("SELECT count(*) FROM ChannelFolderMapping"))
                assertEquals("0", driver.scalar("SELECT isExpanded FROM ChannelFolderEntity WHERE id='deleted'"))
                val message = db.messageQueries.getMessagesByChannel("42", 2).executeAsOne()
                assertEquals("hello", message.message)
                assertEquals("[]", message.gifs)
                assertEquals(1234L, message.timestamp)
                assertEquals("text", db.automodRuleQueries.getRuleById("r1").executeAsOne().pattern)
            }
        }
    }

    @Test
    fun newFileAndZeroLengthFileHaveCurrentVersion() {
        val file = File.createTempFile("chatone", ".db")
        try {
            repeat(2) {
                openDesktopDatabase(file).use { driver ->
                    assertEquals(DatabaseSchema.version.toString(), driver.scalar("PRAGMA user_version"))
                    assertEquals("14", driver.scalar("SELECT count(*) FROM sqlite_master WHERE type='table'"))
                }
                assertTrue(file.delete())
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun redeliveryAfterUpgradeUsesTheSameTabKey() = withLegacy(1) { file ->
        execute(file, "INSERT INTO MessageEntity(id,channelId,channelName,userId,username,displayName,message,timestamp) " +
            "VALUES ('missing','','Alice','7','user','User','old',9)")
        openDesktopDatabase(file).use { driver ->
            val db = ChatoneDatabase(driver)
            assertEquals("tab:alice", driver.scalar("SELECT channelId FROM MessageEntity WHERE id='missing'"))
            db.persistMessages(listOf(ChatMessage("missing", "", "alice", "7", "user", "User", "again", 10)))
            assertEquals("1", driver.scalar("SELECT count(*) FROM MessageEntity WHERE id='missing'"))
            db.messageQueries.deleteOldMessages("tab:alice", 0)
            assertEquals("1", driver.scalar("SELECT count(*) FROM MessageEntity"))
        }
    }

    @Test
    fun mentionMigrationFromV2PreservesReadStateAndSeparatesChannels() {
        val dir = createTempDirectory("chatone-mention-upgrade").toFile()
        try {
            val file = File("src/commonMain/sqldelight/databases/2.db").copyTo(File(dir, "test.db"))
            execute(file, "INSERT INTO MentionEntity VALUES ('id','alice','bob','Bob',NULL,'old',42,1)")
            repeat(2) {
                openDesktopDatabase(file).use { driver ->
                    val q = ChatoneDatabase(driver).mentionQueries
                    q.insertMention("id", "kick:alice", "bob", "Bob", null, "live", 43, 0)
                    q.insertMention("id", "alice", "bob", "Bob", null, "duplicate", 44, 0)
                    val rows = q.getMentions().executeAsList().associateBy { it.channelLogin }
                    assertEquals(setOf("alice", "kick:alice"), rows.keys)
                    assertEquals("old", rows.getValue("alice").text)
                    assertEquals(1L, rows.getValue("alice").isRead)
                    assertEquals(0L, rows.getValue("kick:alice").isRead)
                    assertEquals("3", driver.scalar("PRAGMA user_version"))
                    assertEquals("ok", driver.scalar("PRAGMA integrity_check"))
                }
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun versionOneIsUpgradedOnce() = withLegacy(1, ::checkUpgraded)

    @Test
    fun missingLegacyTablesGetTheSameDefinitionsAsANewFile() = withLegacy(0) { file ->
        val fresh = File(file.parentFile, "fresh.db")
        val missing = listOf(
            "ChannelFolderMapping", "ChannelFolderEntity", "AutomodRuleEntity", "UserNoteEntity",
            "UserNicknameEntity", "MentionEntity", "ModerationEventEntity", "PlatformAccountEntity",
            "WatchDayEntity", "UploadHistoryEntity", "UploaderPresetEntity"
        )
        execute(file, *missing.map { "DROP TABLE $it" }.toTypedArray())
        val structure = """
            SELECT group_concat(definition, '|') FROM (
                SELECT m.name || ':' || p.cid || ':' || p.name || ':' || p.type || ':' ||
                       p."notnull" || ':' || coalesce(p.dflt_value, '-') || ':' || p.pk AS definition
                FROM sqlite_master m, pragma_table_info(m.name) p
                WHERE m.type='table'
                ORDER BY m.name, p.cid
            )
        """.trimIndent()
        openDesktopDatabase(fresh).use { clean ->
            openDesktopDatabase(file).use { upgraded ->
                assertEquals(clean.scalar(structure), upgraded.scalar(structure))
                assertEquals("8", upgraded.scalar("SELECT count(*) FROM sqlite_master WHERE type='index' AND sql IS NOT NULL"))
                assertEquals("1", upgraded.scalar("SELECT count(*) FROM MessageEntity"))
            }
        }
    }

    @Test
    fun unversionedLegacySchemaIsCompletedBeforeCopy() = withLegacy(0) { file ->
        execute(file, "ALTER TABLE MessageEntity DROP COLUMN gifs",
            "ALTER TABLE AutomodRuleEntity DROP COLUMN ignoreLinks",
            "ALTER TABLE AutomodRuleEntity DROP COLUMN consecutiveNumbersThreshold")
        checkUpgraded(file)
    }

    @Test
    fun failedUpgradeRollsBackAndBackupCanBeRestored() = withLegacy(1) { file ->
        val backup = file.copyTo(File(file.parentFile, "before.db"))
        // Force a failure after the folder copy and before the message copy.
        execute(file, "CREATE TABLE MessageEntityV1(id TEXT)")
        assertFails { openDesktopDatabase(file).close() }
        DriverManager.getConnection("jdbc:sqlite:" + file.absolutePath).use { connection ->
            connection.createStatement().use { statement ->
                for ((query, count) in mapOf(
                    "PRAGMA user_version" to 1,
                    // A rollback restores even the stale link, which is only
                    // discarded once the complete upgrade has committed.
                    "SELECT count(*) FROM ChannelFolderMapping" to 3,
                    "SELECT count(*) FROM ChannelFolderMapping WHERE channelId='kick:alice' AND folderId='deleted' AND sortOrder=3" to 1,
                    "SELECT count(*) FROM ChannelFolderEntity WHERE id='deleted'" to 0,
                    "SELECT count(*) FROM MessageEntity" to 1
                )) {
                    statement.executeQuery(query).use { rows ->
                        assertTrue(rows.next())
                        assertEquals(count, rows.getInt(1), query)
                    }
                }
            }
        }
        backup.copyTo(file, overwrite = true)
        checkUpgraded(file)
    }

    @Test
    fun futureSchemaIsNeverDowngraded() = withLegacy(999) { file ->
        assertFails { openDesktopDatabase(file).close() }
    }
}
