package io.rudione.chatone.data.repository

import io.rudione.chatone.util.security.SecretVault
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

internal class TokenStorageUnavailable : IllegalStateException("Account storage unavailable")

internal fun resealLegacyToken(value: String): String? =
    if (value.isEmpty() || SecretVault.isSealed(value)) value else SecretVault.sealForStorage(value)

// An issued login grant must not remain active just because the local vault
// failed. A failed remote revocation must still return the UI to a terminal state.
internal suspend fun <T : Any> storeIssuedGrant(
    save: suspend () -> T,
    revoke: suspend () -> Unit
): T? = try {
    save()
} catch (_: TokenStorageUnavailable) {
    try {
        withTimeoutOrNull(5_000L) { revoke() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Best effort, as for account removal. Do not log the token or request.
    }
    null
}

// Only fresh OAuth input. A missing refresh token is represented by an empty string.
internal fun protectAccountToken(
    token: String,
    protect: (String) -> String? = SecretVault::sealForStorage
): String {
    if (token.isEmpty()) return ""
    val sealedValue = try {
        protect(token)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
    if (sealedValue.isNullOrEmpty() || !SecretVault.isSealed(sealedValue)) throw TokenStorageUnavailable()
    return sealedValue
}
