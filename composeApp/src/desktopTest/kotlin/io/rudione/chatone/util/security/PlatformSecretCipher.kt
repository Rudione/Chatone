package io.rudione.chatone.util.security

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// JVM test double for the :core:security platform object. Only the desktopTest
// source set shadows the dependency. Never resolve a user key or a keychain in tests.
// Call requireTestBackend() before setup so a changed classpath fails closed.
object PlatformSecretCipher {
    private val values = ConcurrentHashMap<String, String>()
    val backendName: String get() = "desktopTest-memory"
    val isOsProtected: Boolean get() = false
    fun seal(plain: String): String = UUID.randomUUID().toString().also { values[it] = plain }
    fun open(payload: String): String? = values[payload]
    fun requireTestBackend() = check(backendName == "desktopTest-memory")
}
