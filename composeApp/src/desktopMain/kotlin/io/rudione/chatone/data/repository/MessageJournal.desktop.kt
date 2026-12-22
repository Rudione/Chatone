package io.rudione.chatone.data.repository

import java.nio.file.Files
import java.nio.file.Path

internal actual fun pendingMessageDirectory(): String {
    val home = Path.of(System.getProperty("user.home"), ".chatone")
    val pending = home.resolve("pending-messages")
    check(!Files.isSymbolicLink(home) && !Files.isSymbolicLink(pending))
    return pending.toString()
}
