package io.rudione.chatone.data.repository

import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.russhwolf.settings.Settings
import io.github.aakira.napier.Napier
import io.rudione.chatone.data.local.ChatoneDatabase
import io.rudione.chatone.data.local.PlatformAccountEntity
import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.PlatformAccount
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.auth.OAuthTokens
import io.rudione.chatone.domain.platform.auth.PlatformIdentity
import io.rudione.chatone.util.concurrent.IoDispatcher
import io.rudione.chatone.util.security.SecretVault
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock

class PlatformAccountRepository(
    private val database: ChatoneDatabase,
    private val registry: PlatformRegistry,
    private val settings: Settings,
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private val queries get() = database.platformAccountQueries
    private val stale = MutableStateFlow<Set<String>>(emptySet())
    private val lock = SynchronizedObject()
    private val refreshLocks = HashMap<String, Mutex>()

    private val _active = MutableStateFlow(readActive())
    val active: StateFlow<Map<PlatformId, AccountRef>> = _active.asStateFlow()

    val accounts: Flow<List<PlatformAccount>> = combine(
        queries.selectAll().asFlow().mapToList(IoDispatcher),
        stale
    ) { rows, needsReauth -> rows.mapNotNull { it.toAccount(needsReauth) } }

    val snapshot: StateFlow<List<PlatformAccount>> = accounts.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        scope.launch(IoDispatcher) {
            try {
                for (row in queries.selectAll().executeAsList()) {
                    val access = resealLegacyToken(row.accessToken) ?: continue
                    val refresh = resealLegacyToken(row.refreshToken) ?: continue
                    if (access != row.accessToken || refresh != row.refreshToken) {
                        queries.resealIfUnchanged(
                            access, refresh, row.platform, row.userId, row.accessToken, row.refreshToken, row.expiresAt
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Napier.w("Platform account migration deferred", tag = TAG)
            }
        }
    }

    fun activeAccount(platform: PlatformId): PlatformAccount? {
        val ref = _active.value[platform] ?: return null
        return snapshot.value.firstOrNull { it.ref == ref }
    }

    suspend fun save(platform: PlatformId, identity: PlatformIdentity, tokens: OAuthTokens, siteOrigin: String): PlatformAccount {
        val ref = AccountRef(platform, identity.userId)
        withContext(IoDispatcher) {
            val createdAt = queries.selectAccount(platform.value, identity.userId).executeAsOneOrNull()?.createdAt ?: nowMs()
            queries.insertAccount(
                platform = platform.value,
                userId = identity.userId,
                login = identity.login,
                displayName = identity.displayName,
                avatarUrl = identity.avatarUrl,
                accessToken = protectAccountToken(tokens.accessToken),
                refreshToken = protectAccountToken(tokens.refreshToken),
                expiresAt = tokens.expiresAtMs,
                scopes = tokens.scopes.joinToString(" "),
                siteOrigin = siteOrigin,
                createdAt = createdAt
            )
        }
        stale.update { it - ref.key }
        if (_active.value[platform] == null) setActive(ref)
        return PlatformAccount(ref, identity.login, identity.displayName, identity.avatarUrl)
    }

    fun setActive(ref: AccountRef) {
        settings.putString(ACTIVE_PREFIX + ref.platform.value, ref.userId)
        _active.update { it + (ref.platform to ref) }
    }

    suspend fun remove(ref: AccountRef) {
        val row = withContext(IoDispatcher) { queries.selectAccount(ref.platform.value, ref.userId).executeAsOneOrNull() }
        withContext(IoDispatcher) { queries.deleteAccount(ref.platform.value, ref.userId) }
        if (_active.value[ref.platform] == ref) {
            settings.remove(ACTIVE_PREFIX + ref.platform.value)
            _active.update { it - ref.platform }
            accounts.first().firstOrNull { it.ref.platform == ref.platform }?.let { setActive(it.ref) }
        }
        stale.update { it - ref.key }
        val token = row?.accessToken?.let(SecretVault::open)?.takeIf { it.isNotEmpty() } ?: return
        scope.launch {
            withTimeoutOrNull(REVOKE_TIMEOUT_MS) { registry[ref.platform]?.auth?.revoke(token) }
        }
    }

    suspend fun accessToken(ref: AccountRef): String? {
        val mutex = synchronized(lock) { refreshLocks.getOrPut(ref.key) { Mutex() } }
        return mutex.withLock {
            val row = withContext(IoDispatcher) { queries.selectAccount(ref.platform.value, ref.userId).executeAsOneOrNull() } ?: return@withLock null
            val access = SecretVault.open(row.accessToken).takeIf { it.isNotEmpty() } ?: return@withLock null
            if (row.expiresAt - nowMs() > REFRESH_MARGIN_MS) return@withLock access
            when (val refreshed = refresh(ref, row)) {
                is PlatformOutcome.Success -> refreshed.value.accessToken
                is PlatformOutcome.Failure -> access.takeIf { refreshed.failure == PlatformFailure.Network && row.expiresAt > nowMs() }
            }
        }
    }

    private suspend fun refresh(ref: AccountRef, row: PlatformAccountEntity): PlatformOutcome<OAuthTokens> {
        val auth = registry[ref.platform]?.auth ?: return PlatformOutcome.Failure(PlatformFailure.Unsupported)
        val refreshToken = SecretVault.open(row.refreshToken).takeIf { it.isNotEmpty() }
            ?: return PlatformOutcome.Failure(PlatformFailure.Unauthorized).also { markStale(ref) }
        val outcome = auth.refresh(row.siteOrigin, refreshToken)
        when (outcome) {
            is PlatformOutcome.Success -> {
                try {
                    withContext(IoDispatcher) {
                        queries.updateTokens(
                            accessToken = protectAccountToken(outcome.value.accessToken),
                            refreshToken = protectAccountToken(outcome.value.refreshToken),
                            expiresAt = outcome.value.expiresAtMs,
                            scopes = outcome.value.scopes.joinToString(" "),
                            platform = ref.platform.value,
                            userId = ref.userId
                        )
                    }
                } catch (_: TokenStorageUnavailable) {
                    return PlatformOutcome.Failure(PlatformFailure.Unexpected("storage_unavailable"))
                }
                stale.update { it - ref.key }
            }
            is PlatformOutcome.Failure -> {
                if (outcome.failure == PlatformFailure.Unauthorized || outcome.failure == PlatformFailure.InvalidInput) markStale(ref)
                Napier.w("Token refresh for ${ref.platform} failed: ${outcome.failure::class.simpleName}", tag = TAG)
            }
        }
        return outcome
    }

    private fun markStale(ref: AccountRef) = stale.update { it + ref.key }

    private fun readActive(): Map<PlatformId, AccountRef> = registry.ids.mapNotNull { platform ->
        settings.getStringOrNull(ACTIVE_PREFIX + platform.value)
            ?.let { runCatching { AccountRef(platform, it) }.getOrNull() }
            ?.let { platform to it }
    }.toMap()

    private fun PlatformAccountEntity.toAccount(needsReauth: Set<String>): PlatformAccount? {
        val platform = PlatformId.parse(platform) ?: return null
        val ref = runCatching { AccountRef(platform, userId) }.getOrNull() ?: return null
        return PlatformAccount(ref, login, displayName, avatarUrl, needsReauth = ref.key in needsReauth)
    }

    private companion object {
        const val TAG = "PlatformAccounts"
        const val ACTIVE_PREFIX = "platform_active_account_"
        const val REFRESH_MARGIN_MS = 5 * 60_000L
        const val REVOKE_TIMEOUT_MS = 5_000L
    }
}
