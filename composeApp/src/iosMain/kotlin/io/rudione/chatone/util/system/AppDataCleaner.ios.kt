package io.rudione.chatone.util.system

import com.russhwolf.settings.Settings
import io.rudione.chatone.data.repository.pendingMessageDirectory
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

actual object AppDataCleaner {
    actual fun clearAll() {
        runCatching { Settings().clear() }
        runCatching {
            val root = Path(pendingMessageDirectory())
            if (SystemFileSystem.exists(root)) {
                for (file in SystemFileSystem.list(root)) {
                    if (file.name.endsWith(".batch") || file.name.endsWith(".batch.tmp")) {
                        SystemFileSystem.delete(file, mustExist = false)
                    }
                }
            }
        }
    }
}
