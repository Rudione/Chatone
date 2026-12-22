package io.rudione.chatone.data.local

import app.cash.sqldelight.Query
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DesktopConnectionTest {
    @Test
    fun transactionFailureReleasesTheConnectionAndNeverCommitsPartialChanges() = withFile { file ->
        DesktopSqliteDriver(file).use { driver ->
            ChatoneDatabase.Schema.create(driver)
            val db = ChatoneDatabase(driver)
            val q = db.mentionQueries
            var notifications = 0
            val listener = Query.Listener { notifications++ }
            val query = q.getMentions()
            query.addListener(listener)
            assertFailsWith<IllegalStateException> {
                db.transaction {
                    q.insertMention("a", "demo", "u", "U", null, "one", 1, 0)
                    error("rollback")
                }
            }
            assertTrue(query.executeAsList().isEmpty())
            assertEquals(0, notifications)
            db.transaction {
                q.transaction { q.insertMention("b", "demo", "u", "U", null, "two", 2, 0) }
            }
            assertEquals(1, notifications)
            query.removeListener(listener)
            assertEquals("b", query.executeAsOne().id)
        }
    }

    @Test
    fun idleConnectionIsReusedButNeverSharedAndCloseDrainsOutstandingLoans() = withFile { file ->
        val driver = DesktopSqliteDriver(file)
        val first = driver.getConnection()
        driver.closeConnection(first)
        val held = driver.getConnection()
        assertSame(first, held)
        val executor = Executors.newSingleThreadExecutor()
        val release = CountDownLatch(1)
        val ready = CountDownLatch(1)
        try {
            val second = executor.submit<Boolean> {
                val other = driver.getConnection()
                try {
                    assertFalse(held === other)
                    ready.countDown()
                    assertTrue(release.await(10, TimeUnit.SECONDS))
                } finally {
                    driver.closeConnection(other)
                }
                other.isClosed
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            driver.closeConnection(held)
            driver.close()
            assertTrue(held.isClosed)
            assertFailsWith<IllegalStateException> { driver.getConnection() }
            release.countDown()
            assertTrue(second.get(10, TimeUnit.SECONDS))
        } finally {
            release.countDown()
            executor.shutdownNow()
            driver.close()
        }
    }

    @Test
    fun failedCommitDiscardsTheOpenTransaction() = withFile { file ->
        DesktopSqliteDriver(file).use { driver ->
            val db = ChatoneDatabase(driver)
            fun sql(text: String) { driver.execute(null, text, 0) }
            sql("PRAGMA foreign_keys = ON")
            sql("CREATE TABLE parent (id INTEGER PRIMARY KEY)")
            sql("CREATE TABLE child (id INTEGER REFERENCES parent(id) DEFERRABLE INITIALLY DEFERRED)")
            assertFailsWith<java.sql.SQLException> {
                db.transaction { sql("INSERT INTO child VALUES (1)") }
            }
            db.transaction { sql("INSERT INTO parent VALUES (2)") }
            val connection = driver.getConnection()
            try {
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT count(*) FROM child").use {
                        assertTrue(it.next())
                        assertEquals(0, it.getInt(1))
                    }
                }
            } finally {
                driver.closeConnection(connection)
            }
        }
    }

    private fun withFile(block: (File) -> Unit) {
        val file = File.createTempFile("chatone-connection", ".db")
        try { block(file) } finally { assertTrue(file.delete()) }
    }
}
