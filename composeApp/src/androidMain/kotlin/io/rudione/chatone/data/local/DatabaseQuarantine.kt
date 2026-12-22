package io.rudione.chatone.data.local

import io.github.aakira.napier.Napier
import java.io.File

internal class DatabaseQuarantine(
    private val database: File,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val marker = File(database.path + ".damaged")

    private fun copy(suffix: String) = File("${database.path}.damaged-copy$suffix")

    fun schedule() {
        runCatching { marker.createNewFile() }
        Napier.e("Local database is damaged, it will be replaced on the next start", tag = TAG)
    }

    fun beforeOpen() {
        if (marker.exists()) isolate()
        val expired = SUFFIXES.map(::copy).filter { it.exists() && now() - it.lastModified() > KEEP_COPY_MS }
        expired.forEach(File::delete)
    }

    fun isolate() {
        Napier.e("Local database is damaged, starting with an empty one and keeping a copy", tag = TAG)
        for (suffix in SUFFIXES) {
            val source = File(database.path + suffix)
            val target = copy(suffix)
            target.delete()
            if (!source.exists()) continue
            if (source.renameTo(target)) target.setLastModified(now()) else source.delete()
        }
        marker.delete()
    }

    private companion object {
        const val TAG = "Database"
        const val KEEP_COPY_MS = 14L * 24 * 60 * 60 * 1000
        val SUFFIXES = listOf("", "-wal", "-shm", "-journal")
    }
}
