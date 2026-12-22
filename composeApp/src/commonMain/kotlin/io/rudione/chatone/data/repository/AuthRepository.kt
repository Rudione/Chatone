package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.local.ChatoneDatabase
import io.rudione.chatone.data.local.TwitchAccountEntity
import io.rudione.chatone.data.remote.TokenRefreshResult
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.TwitchDeviceAuthClient
import io.rudione.chatone.domain.model.TwitchAccount
import io.rudione.chatone.util.Result
import io.rudione.chatone.util.map
import io.rudione.chatone.util.security.SecretVault
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import io.rudione.chatone.util.concurrent.IoDispatcher
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlin.time.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface AuthRepository {
    suspend fun authenticateWithToken(accessToken: String, refreshToken: String = ""): Result<TwitchAccount>
    suspend fun refreshAccount(account: TwitchAccount): TokenRefreshOutcome
    suspend fun validateToken(account: TwitchAccount): Result<Boolean>
    suspend fun revokeToken(account: TwitchAccount): Result<Unit>
    suspend fun saveAccount(account: TwitchAccount)
    suspend fun getAccounts(): Flow<List<TwitchAccount>>
    suspend fun getAccountById(userId: String): TwitchAccount?
    suspend fun deleteAccount(userId: String, revoke: Boolean = true)
    suspend fun getFirstValidAccount(): TwitchAccount?
}

sealed interface TokenRefreshOutcome {
    data class Refreshed(val account: TwitchAccount) : TokenRefreshOutcome
    data object Rejected : TokenRefreshOutcome
    data object Unreachable : TokenRefreshOutcome
}

class AuthRepositoryImpl(
    private val apiClient: TwitchApiClient,
    private val database: ChatoneDatabase,
    private val clientId: String,
    private val deviceAuth: TwitchDeviceAuthClient
) : AuthRepository {

    companion object {
        private const val TAG = "AuthRepository"
        private const val REVOKE_TIMEOUT_MS = 5_000L
    }

    private var legacyTokensMigrated = false

    private fun toAccount(entity: TwitchAccountEntity) = TwitchAccount(
        userId = entity.userId,
        login = entity.login,
        displayName = entity.displayName,
        profileImageUrl = entity.profileImageUrl,
        accessToken = SecretVault.open(entity.accessToken),
        refreshToken = SecretVault.open(entity.refreshToken),
        expiresAt = entity.expiresAt,
        scopes = try {
            Json.decodeFromString<List<String>>(entity.scopes)
        } catch (e: Exception) {
            emptyList()
        }
    )

    private fun migrateLegacyTokens() {
        if (legacyTokensMigrated) return
        try {
            database.twitchAccountQueries.getAllAccounts().executeAsList().forEach { entity ->
                val access = resealLegacyToken(entity.accessToken) ?: throw TokenStorageUnavailable()
                val refresh = resealLegacyToken(entity.refreshToken) ?: throw TokenStorageUnavailable()
                if (access != entity.accessToken || refresh != entity.refreshToken) {
                    database.twitchAccountQueries.resealIfUnchanged(
                        sealedAccess = access,
                        sealedRefresh = refresh,
                        userId = entity.userId,
                        oldAccess = entity.accessToken,
                        oldRefresh = entity.refreshToken,
                        oldExpiry = entity.expiresAt
                    )
                }
            }
            legacyTokensMigrated = true
        } catch (e: Exception) {
            Napier.w("Token migration deferred (${e::class.simpleName})", tag = TAG)
        }
    }

    override suspend fun authenticateWithToken(accessToken: String, refreshToken: String): Result<TwitchAccount> {
        return try {

            val validateResult = apiClient.validateToken(accessToken)
            if (validateResult !is Result.Success) {
                return Result.Error(
                    validateResult.exceptionOrNull() ?: Exception("Token validation failed")
                )
            }

            val validateData = validateResult.data
            val expiresAt = Clock.System.now().toEpochMilliseconds() + (validateData.expiresIn * 1000L)

            val userResult = apiClient.getUsers(accessToken = accessToken)
            if (userResult !is Result.Success || userResult.data.data.isEmpty()) {
                return Result.Error(
                    userResult.exceptionOrNull() ?: Exception("Failed to get user info")
                )
            }

            val userData = userResult.data.data.first()

            val account = TwitchAccount(
                userId = userData.id,
                login = userData.login,
                displayName = userData.displayName,
                profileImageUrl = userData.profileImageUrl,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAt = expiresAt,
                scopes = validateData.scopes
            )

            saveAccount(account)

            Napier.d("Authentication successful", tag = TAG)
            Result.Success(account)
        } catch (e: Exception) {
            Napier.e("Authentication failed (${e::class.simpleName})", tag = TAG)
            Result.Error(e)
        }
    }

    override suspend fun refreshAccount(account: TwitchAccount): TokenRefreshOutcome {
        if (account.refreshToken.isBlank()) return TokenRefreshOutcome.Rejected
        return when (val result = deviceAuth.refreshAccountToken(account.refreshToken)) {
            is TokenRefreshResult.Refreshed -> {
                val refreshed = account.copy(
                    accessToken = result.token.accessToken,
                    refreshToken = result.token.refreshToken,
                    expiresAt = Clock.System.now().toEpochMilliseconds() + result.token.expiresInSeconds * 1000L
                )
                try {
                    saveAccount(refreshed)
                } catch (_: TokenStorageUnavailable) {
                    return TokenRefreshOutcome.Unreachable
                }
                TokenRefreshOutcome.Refreshed(refreshed)
            }

            TokenRefreshResult.Rejected -> TokenRefreshOutcome.Rejected
            TokenRefreshResult.Unreachable -> TokenRefreshOutcome.Unreachable
        }
    }

    override suspend fun validateToken(account: TwitchAccount): Result<Boolean> {
        return apiClient.validateToken(account.accessToken).map { true }
    }

    override suspend fun revokeToken(account: TwitchAccount): Result<Unit> {
        return try {
            apiClient.revokeToken(account.accessToken)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    override suspend fun saveAccount(account: TwitchAccount) {
        database.twitchAccountQueries.insertAccount(
            userId = account.userId,
            login = account.login,
            displayName = account.displayName,
            profileImageUrl = account.profileImageUrl,
            accessToken = protectAccountToken(account.accessToken),
            refreshToken = protectAccountToken(account.refreshToken),
            expiresAt = account.expiresAt,
            scopes = Json.encodeToString(account.scopes)
        )
        Napier.d("Account saved", tag = TAG)
    }

    override suspend fun getAccounts(): Flow<List<TwitchAccount>> =
        database.twitchAccountQueries.getAllAccounts()
            .asFlow()
            .onStart { migrateLegacyTokens() }
            .mapToList(IoDispatcher)
            .map { entities -> entities.map(::toAccount) }

    override suspend fun getAccountById(userId: String): TwitchAccount? {
        migrateLegacyTokens()
        return database.twitchAccountQueries.getAccountById(userId)
            .executeAsOneOrNull()
            ?.let(::toAccount)
    }

    override suspend fun deleteAccount(userId: String, revoke: Boolean) {
        val token = if (revoke) {
            database.twitchAccountQueries.getAccountById(userId)
                .executeAsOneOrNull()
                ?.let { SecretVault.open(it.accessToken) }
                ?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        database.twitchAccountQueries.deleteAccount(userId)
        if (token != null) {
            val result = withTimeoutOrNull(REVOKE_TIMEOUT_MS) { apiClient.revokeToken(token) }
            if (result is Result.Success) {
                Napier.d("Token revoked at Twitch", tag = TAG)
            } else {
                Napier.w("Token revocation failed, token may remain valid until expiry", tag = TAG)
            }
        }
        Napier.d("Account deleted", tag = TAG)
    }

    override suspend fun getFirstValidAccount(): TwitchAccount? {
        migrateLegacyTokens()
        val accounts = database.twitchAccountQueries.getAllAccounts().executeAsList()
        for (entity in accounts) {
            val account = toAccount(entity)
            when (val result = apiClient.validateToken(account.accessToken)) {
                is Result.Success -> return account
                is Result.Error -> {
                    val msg = result.exception.message ?: ""
                    val explicitlyRejected = msg.contains("401") || msg.contains("403")
                    if (!explicitlyRejected) {
                        Napier.w(
                            "Token validation unreachable, keeping current session",
                            tag = TAG
                        )
                        return account
                    }
                    val refreshed = refreshAccount(account) as? TokenRefreshOutcome.Refreshed
                    if (refreshed != null) return refreshed.account
                    Napier.w("Token rejected by Twitch, trying next account", tag = TAG)
                }
                else -> return account
            }
        }
        return null
    }
}
