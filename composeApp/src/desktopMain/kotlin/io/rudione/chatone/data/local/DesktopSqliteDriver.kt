package io.rudione.chatone.data.local

import app.cash.sqldelight.Query
import app.cash.sqldelight.driver.jdbc.JdbcDriver
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

internal class DesktopSqliteDriver(file: File) : JdbcDriver() {
    private val url = "jdbc:sqlite:" + file.absolutePath
    private val lock = Any()
    private var idle: Connection? = null
    private var closed = false
    private val listeners = mutableMapOf<String, MutableSet<Query.Listener>>()

    override fun getConnection(): Connection {
        val loan = synchronized(lock) {
            check(!closed) { "Database closed" }
            idle.also { idle = null }
        }
        return loan ?: DriverManager.getConnection(url)
    }

    override fun closeConnection(connection: Connection) {
        val kept = synchronized(lock) {
            if (closed || idle != null || connection.isClosed || !connection.autoCommit) false
            else {
                idle = connection
                true
            }
        }
        if (!kept) connection.close()
    }

    private fun Connection.control(sql: String) {
        try {
            createStatement().use { it.execute(sql) }
        } catch (failure: Throwable) {
            try { close() } catch (closing: Throwable) { failure.addSuppressed(closing) }
            throw failure
        }
    }

    override fun Connection.beginTransaction() {
        try {
            control("BEGIN TRANSACTION")
        } catch (failure: Throwable) {
            this@DesktopSqliteDriver.transaction = null
            throw failure
        }
    }

    override fun Connection.endTransaction() {
        control("END TRANSACTION")
        closeConnection(this)
    }
    override fun Connection.rollbackTransaction() {
        control("ROLLBACK TRANSACTION")
        closeConnection(this)
    }

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) {
        synchronized(lock) {
            check(!closed)
            for (key in queryKeys) listeners.getOrPut(key) { linkedSetOf() }.add(listener)
        }
    }

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) {
        synchronized(lock) {
            for (key in queryKeys) if (listeners[key]?.apply { remove(listener) }?.isEmpty() == true) {
                listeners.remove(key)
            }
        }
    }

    override fun notifyListeners(vararg queryKeys: String) {
        val pending = synchronized(lock) { queryKeys.flatMapTo(linkedSetOf()) { listeners[it].orEmpty() } }
        pending.forEach { it.queryResultsChanged() }
    }

    override fun close() {
        val remaining = synchronized(lock) {
            closed = true
            listeners.clear()
            idle.also { idle = null }
        }
        remaining?.close()
    }
}
