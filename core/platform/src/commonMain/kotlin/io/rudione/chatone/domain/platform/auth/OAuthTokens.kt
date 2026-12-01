package io.rudione.chatone.domain.platform.auth

class OAuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val scopes: Set<String>
) {
    fun expiresWithin(nowMs: Long, marginMs: Long): Boolean = expiresAtMs - nowMs <= marginMs

    override fun toString(): String = "OAuthTokens(expiresAtMs=$expiresAtMs, scopes=${scopes.size})"
}
