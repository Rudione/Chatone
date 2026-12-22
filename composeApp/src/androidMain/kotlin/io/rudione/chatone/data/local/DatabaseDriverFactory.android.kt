package io.rudione.chatone.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

actual class DatabaseDriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver {
        val callback = object : AndroidSqliteDriver.Callback(DatabaseSchema) {
            override fun onCorruption(db: SupportSQLiteDatabase) {
                // Do not invoke the default delete-and-recreate handler on a user database.
                throw android.database.sqlite.SQLiteDatabaseCorruptException("Database cannot be opened")
            }
        }
        return AndroidSqliteDriver(DatabaseSchema, context, "chatone.db", callback = callback)
    }
}
