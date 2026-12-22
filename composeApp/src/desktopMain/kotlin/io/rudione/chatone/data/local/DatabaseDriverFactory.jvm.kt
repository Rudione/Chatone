package io.rudione.chatone.data.local

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import java.io.File

actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver =
        openDesktopDatabase(File(System.getProperty("user.home"), ".chatone/chatone.db"))
}

internal class DatabaseTooNewException :
    IllegalStateException("A newer Chatone version is required to open this database")

internal fun openDesktopDatabase(path: File): SqlDriver {
    path.parentFile?.mkdirs()
    val driver = DesktopSqliteDriver(path)
    try {
        ChatoneDatabase(driver).transaction {
            val current = driver.singleLong("PRAGMA user_version")
            val target = DatabaseSchema.version
            if (current > target) throw DatabaseTooNewException()
            if (current < target) {
                val empty = current == 0L && driver.singleLong(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'"
                ) == 0L
                if (empty) {
                    DatabaseSchema.create(driver)
                } else {
                    DatabaseSchema.migrate(driver, current.coerceAtLeast(1L), target)
                }
                driver.execute(null, "PRAGMA user_version = $target", 0)
            }
        }
        return driver
    } catch (failure: Throwable) {
        driver.close()
        throw failure
    }
}

private fun SqlDriver.singleLong(sql: String): Long = executeQuery(null, sql, { cursor ->
    check(cursor.next().value)
    QueryResult.Value(checkNotNull(cursor.getLong(0)))
}, 0).value
