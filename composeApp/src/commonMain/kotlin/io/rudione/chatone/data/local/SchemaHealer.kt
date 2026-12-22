package io.rudione.chatone.data.local

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

internal object SchemaHealer {

    private val TABLES: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS WatchDayEntity (date TEXT NOT NULL, channel TEXT NOT NULL, durationMs INTEGER NOT NULL, sessions INTEGER NOT NULL, lastWatchedAtMs INTEGER NOT NULL, PRIMARY KEY (date, channel))",
        "CREATE TABLE IF NOT EXISTS UploadHistoryEntity (id TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL, uploadedAtMs INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS upload_history_time ON UploadHistoryEntity(uploadedAtMs)",
        "CREATE TABLE IF NOT EXISTS UploaderPresetEntity (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, payload TEXT NOT NULL)",
        """
        CREATE TABLE IF NOT EXISTS PlatformAccountEntity (
            platform TEXT NOT NULL,
            userId TEXT NOT NULL,
            login TEXT NOT NULL,
            displayName TEXT NOT NULL,
            avatarUrl TEXT NOT NULL,
            accessToken TEXT NOT NULL,
            refreshToken TEXT NOT NULL,
            expiresAt INTEGER NOT NULL,
            scopes TEXT NOT NULL,
            siteOrigin TEXT NOT NULL,
            createdAt INTEGER NOT NULL,
            PRIMARY KEY (platform, userId)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS ChannelFolderEntity (
            id TEXT NOT NULL PRIMARY KEY,
            name TEXT NOT NULL,
            color TEXT NOT NULL DEFAULT '#9146FF',
            sortOrder INTEGER NOT NULL DEFAULT 0,
            isExpanded INTEGER NOT NULL DEFAULT 1,
            createdAt INTEGER NOT NULL DEFAULT (strftime('%s', 'now') * 1000)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS ChannelFolderMapping (
            channelId TEXT NOT NULL,
            folderId TEXT NOT NULL,
            sortOrder INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (channelId, folderId),
            FOREIGN KEY (folderId) REFERENCES ChannelFolderEntity(id) ON DELETE CASCADE
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS UserNoteEntity (
            twitchUserId TEXT NOT NULL PRIMARY KEY,
            note TEXT NOT NULL DEFAULT '',
            updatedAt INTEGER NOT NULL DEFAULT 0
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS UserNicknameEntity (
            twitchUserId TEXT NOT NULL PRIMARY KEY,
            nickname TEXT NOT NULL DEFAULT '',
            updatedAt INTEGER NOT NULL DEFAULT 0
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS MentionEntity (
            id TEXT NOT NULL PRIMARY KEY,
            channelLogin TEXT NOT NULL,
            fromUsername TEXT NOT NULL,
            fromDisplayName TEXT NOT NULL,
            fromColor TEXT,
            text TEXT NOT NULL,
            timestamp INTEGER NOT NULL,
            isRead INTEGER NOT NULL DEFAULT 0
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS ModerationEventEntity (
            id TEXT NOT NULL PRIMARY KEY,
            channelId TEXT NOT NULL,
            targetUserId TEXT NOT NULL,
            targetLogin TEXT NOT NULL,
            action TEXT NOT NULL,
            durationSeconds INTEGER,
            reason TEXT,
            moderatorLogin TEXT,
            timestamp INTEGER NOT NULL
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS AutomodRuleEntity (
            id TEXT NOT NULL PRIMARY KEY,
            scope TEXT NOT NULL,
            channelLogin TEXT,
            pattern TEXT NOT NULL DEFAULT '',
            alternates TEXT NOT NULL DEFAULT '',
            isRegex INTEGER NOT NULL DEFAULT 0,
            caseSensitive INTEGER NOT NULL DEFAULT 0,
            wholeWord INTEGER NOT NULL DEFAULT 0,
            action TEXT NOT NULL DEFAULT 'DELETE',
            timeoutMs INTEGER NOT NULL DEFAULT 60000,
            frequencyThreshold INTEGER NOT NULL DEFAULT 0,
            frequencyWindowMs INTEGER NOT NULL DEFAULT 60000,
            exemptMods INTEGER NOT NULL DEFAULT 1,
            exemptSubs INTEGER NOT NULL DEFAULT 0,
            exemptVips INTEGER NOT NULL DEFAULT 1,
            enabled INTEGER NOT NULL DEFAULT 1,
            note TEXT NOT NULL DEFAULT '',
            createdAt INTEGER NOT NULL DEFAULT 0,
            updatedAt INTEGER NOT NULL DEFAULT 0
        )
        """
    )

    private val COLUMNS: Map<String, List<Pair<String, String>>> = mapOf(
        "AutomodRuleEntity" to listOf(
            "ruleKind" to "TEXT NOT NULL DEFAULT 'WORD'",
            "chatRuleType" to "TEXT",
            "spamMaxMessages" to "INTEGER NOT NULL DEFAULT 5",
            "spamWindowSeconds" to "INTEGER NOT NULL DEFAULT 10",
            "capsThresholdPercent" to "INTEGER NOT NULL DEFAULT 70",
            "capsMinLength" to "INTEGER NOT NULL DEFAULT 8",
            "linksAllowClips" to "INTEGER NOT NULL DEFAULT 1",
            "linksClipsSameChannelOnly" to "INTEGER NOT NULL DEFAULT 0",
            "linksClipsAllowedChannels" to "TEXT NOT NULL DEFAULT ''",
            "linksRequireHttps" to "INTEGER NOT NULL DEFAULT 1",
            "linksAllowedSites" to "TEXT NOT NULL DEFAULT ''",
            "ignoreLinks" to "INTEGER NOT NULL DEFAULT 0",
            "emoteMaxCount" to "INTEGER NOT NULL DEFAULT 8",
            "newAccountAgeDays" to "INTEGER NOT NULL DEFAULT 7",
            "duplicateMinLength" to "INTEGER NOT NULL DEFAULT 8",
            "consecutiveNumbersThreshold" to "INTEGER NOT NULL DEFAULT 8",
            "timeoutSeconds" to "INTEGER NOT NULL DEFAULT 60",
            "eventMessage" to "TEXT NOT NULL DEFAULT ''",
            "eventRepeat" to "INTEGER NOT NULL DEFAULT 1",
            "eventDelaySeconds" to "INTEGER NOT NULL DEFAULT 0",
            "messageMaxLength" to "INTEGER NOT NULL DEFAULT 300",
            "replyEnabled" to "INTEGER NOT NULL DEFAULT 0",
            "replyTemplate" to "TEXT NOT NULL DEFAULT ''",
            "replyCooldownSeconds" to "INTEGER NOT NULL DEFAULT 15"
        ),
        "MessageEntity" to listOf(
            "gifs" to "TEXT NOT NULL DEFAULT '[]'"
        )
    )

    fun heal(driver: SqlDriver) {
        // Runs inside the upgrade transaction. Never advance the version after a failed DDL.
        TABLES.forEach { ddl -> driver.execute(null, ddl.trimIndent(), 0) }

        COLUMNS.forEach { (table, columns) ->
            val existing = readColumns(driver, table)
            if (existing.isEmpty()) return@forEach
            columns.forEach { (name, definition) ->
                if (name.lowercase() !in existing) {
                    driver.execute(null, "ALTER TABLE $table ADD COLUMN $name $definition", 0)
                }
            }
        }

        // 1.sqm recreates message and rule indexes after copying the data.
        driver.execute(null, "CREATE INDEX IF NOT EXISTS idx_moderation_event_target ON ModerationEventEntity(channelId, targetUserId)", 0)
    }

    private fun readColumns(driver: SqlDriver, table: String): Set<String> {
        val columns = mutableSetOf<String>()
        driver.executeQuery(null, "PRAGMA table_info($table);", { cursor ->
            while (cursor.next().value) {
                cursor.getString(1)?.let { columns += it.lowercase() }
            }
            QueryResult.Unit
        }, 0)
        return columns
    }
}
