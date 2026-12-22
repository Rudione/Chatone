package io.rudione.chatone.util.security

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object PlatformSecretCipher {
    private val values = ConcurrentHashMap<String, String>()
    val backendName: String get() = "desktopTest-memory"
    val isOsProtected: Boolean get() = false
    fun seal(plain: String): String = UUID.randomUUID().toString().also { values[it] = plain }
    fun open(payload: String): String? = values[payload]
    fun requireTestBackend() = check(backendName == "desktopTest-memory")
}
