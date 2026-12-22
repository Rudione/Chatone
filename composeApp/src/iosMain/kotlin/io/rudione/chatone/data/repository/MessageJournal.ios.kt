@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package io.rudione.chatone.data.repository

import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

internal actual fun pendingMessageDirectory(): String {
    val cache = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true)
        .first() as String
    return "${cache.trimEnd('/')}/chatone-pending-messages"
}
