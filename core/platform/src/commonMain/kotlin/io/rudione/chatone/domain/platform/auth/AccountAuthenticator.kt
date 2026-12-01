package io.rudione.chatone.domain.platform.auth

import io.rudione.chatone.domain.platform.PlatformOutcome

interface AccountAuthenticator {
    val loginPath: String

    suspend fun exchange(siteOrigin: String, code: String, verifier: String, redirectUri: String): PlatformOutcome<OAuthTokens>

    suspend fun refresh(siteOrigin: String, refreshToken: String): PlatformOutcome<OAuthTokens>

    suspend fun identity(accessToken: String): PlatformOutcome<PlatformIdentity>

    suspend fun revoke(accessToken: String)
}
