package io.rudione.chatone.util.system

import co.touchlab.sqliter.DatabaseFileContext
import com.russhwolf.settings.Settings
import io.rudione.chatone.data.local.DATABASE_NAME
import io.rudione.chatone.data.repository.pendingMessageDirectory
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import platform.Foundation.NSDate
import platform.Foundation.distantPast
import platform.WebKit.WKWebsiteDataStore

actual object AppDataCleaner {
    actual fun clearAll() {
        runCatching { Settings().clear() }
        runCatching { DatabaseFileContext.deleteDatabase(DATABASE_NAME) }
        runCatching { clearPendingMessages() }
        runCatching { clearWebSessions() }
    }

    private fun clearPendingMessages() {
        val root = Path(pendingMessageDirectory())
        if (!SystemFileSystem.exists(root)) return
        for (file in SystemFileSystem.list(root)) {
            if (file.name.endsWith(".batch") || file.name.endsWith(".batch.tmp")) {
                SystemFileSystem.delete(file, mustExist = false)
            }
        }
    }

    private fun clearWebSessions() {
        WKWebsiteDataStore.defaultDataStore().removeDataOfTypes(
            dataTypes = WKWebsiteDataStore.allWebsiteDataTypes(),
            modifiedSince = NSDate.distantPast
        ) {}
    }
}
