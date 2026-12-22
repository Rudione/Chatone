package io.rudione.chatone.util.security

import com.russhwolf.settings.Settings
import kotlin.coroutines.cancellation.CancellationException

internal fun protectedValue(
    plain: String,
    protect: (String) -> String?,
    recover: (String) -> String?
): String? {
    if (plain.isEmpty()) return ""
    return try {
        val payload = protect(plain)?.takeIf { it.isNotEmpty() } ?: return null
        if (recover(payload) == plain) SecretVault.PREFIX + payload else null
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

expect object PlatformSecretCipher {
    val backendName: String
    val isOsProtected: Boolean
    fun seal(plain: String): String?
    fun open(payload: String): String?
}

object SecretVault {

    const val PREFIX = "cv1:"

    val backendName: String get() = PlatformSecretCipher.backendName

    val isOsProtected: Boolean get() = PlatformSecretCipher.isOsProtected

    fun isSealed(value: String): Boolean = value.startsWith(PREFIX)

    fun seal(plain: String): String {
        if (plain.isEmpty() || isSealed(plain)) return plain
        return checkNotNull(sealForStorage(plain)) { "Protected storage unavailable" }
    }

    /** Fresh input is never trusted just because it starts with the storage prefix. */
    fun sealForStorage(plain: String): String? =
        protectedValue(plain, PlatformSecretCipher::seal, PlatformSecretCipher::open)

    fun open(stored: String): String {
        if (!isSealed(stored)) return stored
        return PlatformSecretCipher.open(stored.removePrefix(PREFIX)).orEmpty()
    }
}

fun Settings.putSecret(key: String, value: String) {
    tryPutSecret(key, value)
}

fun Settings.tryPutSecret(key: String, value: String): Boolean {
    return try {
        val next = if (value.isEmpty()) null else SecretVault.sealForStorage(value) ?: return false
        val previous = getStringOrNull(key)
        if (next == previous) return true
        try {
            if (next == null) remove(key) else putString(key, next)
            check(if (next == null) !hasKey(key) else getStringOrNull(key) == next)
            true
        } catch (failure: Exception) {
            // Some backends throw after persisting, including on the verification read.
            try {
                if (previous == null) remove(key) else putString(key, previous)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The backend is still unavailable. Never report success.
            }
            throw failure
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}

fun Settings.getSecret(key: String): String {
    val stored = getStringOrNull(key) ?: return ""
    if (stored.isEmpty()) return ""
    if (SecretVault.isSealed(stored)) return SecretVault.open(stored)
    if (getStringOrNull(key) == stored) tryPutSecret(key, stored)
    return stored
}
