package io.rudione.chatone.platform.kick.auth

import io.ktor.http.encodeURLParameter
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.auth.AccountAuthenticator
import io.rudione.chatone.domain.platform.auth.OAuthTokens
import io.rudione.chatone.domain.platform.auth.PlatformIdentity
import io.rudione.chatone.platform.kick.KickUrls
import io.rudione.chatone.platform.kick.api.KickHttp
import io.rudione.chatone.platform.kick.api.dto.KickTokenDto
import io.rudione.chatone.platform.kick.api.dto.KickUsersDto
import io.rudione.chatone.platform.kick.chat.KickText
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class KickAuthenticator(
    private val http: KickHttp,
    private val nowMs: () -> Long
) : AccountAuthenticator {

    override val loginPath: String = "/auth/kick/"

    override suspend fun exchange(siteOrigin: String, code: String, verifier: String, redirectUri: String): PlatformOutcome<OAuthTokens> {
        if (!ORIGIN.matches(siteOrigin) || !CODE.matches(code) || !VERIFIER.matches(verifier) || redirectUri != siteOrigin + REDIRECT_PATH) {
            return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        }
        val body = buildJsonObject {
            put("code", code)
            put("code_verifier", verifier)
            put("redirect_uri", redirectUri)
        }
        return tokensFrom(http.post("$siteOrigin$TOKEN_PATH", body, KickTokenDto.serializer(), TOKEN_MAX_BYTES), fallbackRefresh = null)
    }

    override suspend fun refresh(siteOrigin: String, refreshToken: String): PlatformOutcome<OAuthTokens> {
        if (!ORIGIN.matches(siteOrigin) || !TOKEN.matches(refreshToken)) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        val body = buildJsonObject { put("refresh_token", refreshToken) }
        return tokensFrom(http.post("$siteOrigin$REFRESH_PATH", body, KickTokenDto.serializer(), TOKEN_MAX_BYTES), fallbackRefresh = refreshToken)
    }

    override suspend fun identity(accessToken: String): PlatformOutcome<PlatformIdentity> {
        if (!TOKEN.matches(accessToken)) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        return when (val response = http.get(USERS_URL, KickUsersDto.serializer(), IDENTITY_MAX_BYTES, bearer = accessToken)) {
            is PlatformOutcome.Failure -> response
            is PlatformOutcome.Success -> {
                val user = response.value.data.firstOrNull()?.takeIf { it.userId > 0 }
                val name = user?.let { KickText.clean(it.name, MAX_NAME) }
                val login = name?.lowercase()?.takeIf(LOGIN::matches)
                if (user == null || name == null || login == null) PlatformOutcome.Failure(PlatformFailure.Unexpected(NO_USER))
                else PlatformOutcome.Success(
                    PlatformIdentity(
                        userId = user.userId.toString(),
                        login = login,
                        displayName = name,
                        avatarUrl = KickUrls.image(user.profilePicture).orEmpty()
                    )
                )
            }
        }
    }

    override suspend fun revoke(accessToken: String) {
        if (!TOKEN.matches(accessToken)) return
        http.postWithoutBody("$REVOKE_URL?token=${accessToken.encodeURLParameter()}&token_hint_type=access_token")
    }

    private fun tokensFrom(response: PlatformOutcome<KickTokenDto>, fallbackRefresh: String?): PlatformOutcome<OAuthTokens> =
        when (response) {
            is PlatformOutcome.Failure -> response
            is PlatformOutcome.Success -> {
                val dto = response.value
                val refresh = dto.refreshToken.ifBlank { fallbackRefresh.orEmpty() }
                if (!TOKEN.matches(dto.accessToken) || !TOKEN.matches(refresh) || dto.expiresIn <= 0) {
                    PlatformOutcome.Failure(PlatformFailure.Unexpected(BAD_TOKEN))
                } else {
                    PlatformOutcome.Success(
                        OAuthTokens(
                            accessToken = dto.accessToken,
                            refreshToken = refresh,
                            expiresAtMs = nowMs() + dto.expiresIn.coerceAtMost(MAX_LIFETIME_S) * 1_000,
                            scopes = dto.scope.split(' ').filter(SCOPE::matches).toSet()
                        )
                    )
                }
            }
        }

    companion object {
        const val REDIRECT_PATH = "/auth/kick"
        const val CLIENT_ID = "01M7X4DGBF0951M3PG7EB05TCJ"
        val SCOPES = listOf(
            "user:read", "channel:read", "chat:write", "events:subscribe",
            "moderation:ban", "moderation:chat_message:manage",
            "channel:rewards:read", "channel:rewards:write", "kicks:read"
        )
        private const val TOKEN_PATH = "/api/kick/token"
        private const val REFRESH_PATH = "/api/kick/refresh"
        private const val USERS_URL = "https://api.kick.com/public/v1/users"
        private const val REVOKE_URL = "https://id.kick.com/oauth/revoke"
        private const val TOKEN_MAX_BYTES = 16 * 1024
        private const val IDENTITY_MAX_BYTES = 32 * 1024
        private const val MAX_NAME = 40
        private const val MAX_LIFETIME_S = 60L * 60 * 24 * 90
        private const val NO_USER = "no_user"
        private const val BAD_TOKEN = "bad_token"
        private val ORIGIN = Regex("https://[a-z0-9.-]{3,64}")
        private val CODE = Regex("[A-Za-z0-9._~-]{8,1024}")
        private val VERIFIER = Regex("[A-Za-z0-9._~-]{43,128}")
        private val TOKEN = Regex("[!-~]{8,4096}")
        private val SCOPE = Regex("[a-z:_]{1,64}")
        private val LOGIN = Regex("[a-z0-9_-]{1,40}")
    }
}
