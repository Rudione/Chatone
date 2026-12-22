package io.rudione.chatone.data.local

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountStorageTest {
    @Test
    fun latePlatformMigrationCannotOverwriteANewerSessionOrAnotherPlatform() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            ChatoneDatabase.Schema.create(driver)
            val q = ChatoneDatabase(driver).platformAccountQueries
            for (provider in listOf("kick", "other")) {
                q.insertAccount(provider, "1", "demo", "Demo", "", "old", "refresh", 10L, "", "", 1L)
            }
            fun migrate() = q.resealIfUnchanged("protected", "next", "kick", "1", "old", "refresh", 10L)
            migrate()
            assertEquals("protected", q.selectAccount("kick", "1").executeAsOne().accessToken)
            assertEquals("old", q.selectAccount("other", "1").executeAsOne().accessToken)
            q.updateTokens("new", "updated", 20L, "", "kick", "1")
            migrate()
            assertEquals("new", q.selectAccount("kick", "1").executeAsOne().accessToken)
        }
    }

    @Test
    fun lateMigrationCannotOverwriteARefreshedAccount() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            ChatoneDatabase.Schema.create(driver)
            val q = ChatoneDatabase(driver).twitchAccountQueries
            q.insertAccount("1", "demo", "Demo", "", "old", "refresh", 10L, "[]")
            val snapshot = q.getAccountById("1").executeAsOne()
            fun reseal() = q.resealIfUnchanged(
                "protected", "protected-refresh", snapshot.userId, snapshot.accessToken,
                snapshot.refreshToken, snapshot.expiresAt
            )
            reseal()
            assertEquals("protected", q.getAccountById("1").executeAsOne().accessToken)
            q.updateTokens("new", "next", 20L, "1")
            reseal()
            val saved = q.getAccountById("1").executeAsOne()
            assertEquals("new", saved.accessToken)
            assertEquals("next", saved.refreshToken)
            assertEquals(20L, saved.expiresAt)
        }
    }
}
