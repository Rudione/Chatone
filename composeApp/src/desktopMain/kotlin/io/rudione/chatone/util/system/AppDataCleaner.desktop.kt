package io.rudione.chatone.util.system

import io.rudione.chatone.util.settings.DesktopSettings
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.FileVisitResult
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeUnit
import java.util.prefs.Preferences

actual object AppDataCleaner {
    actual fun clearAll() {
        // AppRestarter launches the new JVM before the old one exits. Defer the
        // reset until the old process has released SQLite, preferences and files.
        DesktopReset.request(Preferences.userRoot(), ProcessHandle.current().pid())
    }
}

internal object DesktopReset {
    private const val PROFILE = "io/rudione/chatone"
    private const val PENDING = "reset_requested_by"

    fun request(root: Preferences, pid: Long) {
        root.node(PROFILE).apply {
            putLong(PENDING, pid)
            flush()
        }
    }

    fun complete(root: Preferences, home: Path, awaitExit: (Long) -> Unit = ::waitForExit) {
        val profile = root.node(PROFILE)
        val pid = profile.getLong(PENDING, -1L)
        if (pid <= 0L) {
            DesktopSettings.prepare(root, home)
            return
        }
        awaitExit(pid)
        val directory = home.toAbsolutePath().normalize().resolve(".chatone")
        if (!Files.notExists(directory, LinkOption.NOFOLLOW_LINKS)) {
            check(Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS))
            // Do not follow links to folders outside the application profile.
            Files.walkFileTree(directory, object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    check(!attrs.isOther && !attrs.isSymbolicLink)
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    Files.delete(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
                    if (exc != null) throw exc
                    Files.delete(dir)
                    return FileVisitResult.CONTINUE
                }
            })
        }
        DesktopSettings.reset(root)
        // Keep the request on failure. Never open a partially cleared profile.
        profile.remove(PENDING)
        profile.flush()
    }

    private fun waitForExit(pid: Long) {
        if (pid == ProcessHandle.current().pid()) return
        ProcessHandle.of(pid).orElse(null)?.onExit()?.get(10, TimeUnit.SECONDS)
    }
}
