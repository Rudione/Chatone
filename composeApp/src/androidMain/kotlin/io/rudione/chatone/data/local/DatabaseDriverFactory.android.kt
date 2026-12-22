package io.rudione.chatone.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

actual class DatabaseDriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver {
        val quarantine = DatabaseQuarantine(context.getDatabasePath(DATABASE_NAME))
        quarantine.beforeOpen()
        val callback = object : AndroidSqliteDriver.Callback(DatabaseSchema) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                super.onConfigure(db)
                db.enableWriteAheadLogging()
            }

            override fun onCorruption(db: SupportSQLiteDatabase) {
                if (db.isOpen) quarantine.schedule() else quarantine.isolate()
            }
        }
        return AndroidSqliteDriver(DatabaseSchema, context, DATABASE_NAME, callback = callback)
    }

    internal companion object {
        const val DATABASE_NAME = "chatone.db"
    }
}
