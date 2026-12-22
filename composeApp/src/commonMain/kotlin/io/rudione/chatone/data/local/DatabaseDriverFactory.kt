package io.rudione.chatone.data.local

import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema

expect class DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

// Different releases used the same schema version (1). Complete the legacy
// columns before 1.sqm copies the rows. Subsequent versions use .sqm only.
internal object DatabaseSchema : SqlSchema<QueryResult.Value<Unit>> by ChatoneDatabase.Schema {
    override fun migrate(
        driver: SqlDriver,
        oldVersion: Long,
        newVersion: Long,
        vararg callbacks: AfterVersion
    ): QueryResult.Value<Unit> {
        if (oldVersion < 2 && newVersion >= 2) SchemaHealer.heal(driver)
        return ChatoneDatabase.Schema.migrate(driver, oldVersion, newVersion, *callbacks)
    }
}

fun createDatabase(driverFactory: DatabaseDriverFactory): ChatoneDatabase =
    ChatoneDatabase(driverFactory.createDriver())
