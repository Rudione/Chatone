package io.rudione.chatone.data.repository

import io.rudione.chatone.data.auth.LoginReturnChannel
import io.rudione.chatone.data.auth.LoginReturnOutcome
import io.rudione.chatone.data.auth.LoginSiteResolver
import io.rudione.chatone.data.auth.PlatformLoginPayload
import io.rudione.chatone.domain.model.PlatformAccount
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.util.security.AEAD_KEY_BYTES
import io.rudione.chatone.util.security.Base64Url
import io.rudione.chatone.util.security.Pkce
import io.rudione.chatone.util.security.PlatformAead
import io.rudione.chatone.util.security.randomHex
import io.rudione.chatone.util.settings.AppConfig
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PlatformLoginController(
    private val registry: PlatformRegistry,
    private val accounts: PlatformAccountRepository,
    private val returnChannel: LoginReturnChannel,
    private val siteResolver: LoginSiteResolver,
    private val allowedOrigins: Set<String> = AppConfig.LOGIN_SITE_ORIGINS
) {
    sealed interface State {
        data object Idle : State
        data class Preparing(val platform: PlatformId) : State
        data class Waiting(val platform: PlatformId) : State
        data class Finishing(val platform: PlatformId) : State
        data class Done(val account: PlatformAccount) : State
        data class Failed(val platform: PlatformId, val reason: Reason) : State
    }

    enum class Reason { UNSUPPORTED, NO_RETURN_CHANNEL, REJECTED, NETWORK, IDENTITY }

    private class Pending(val platform: PlatformId, val key: ByteArray, val pkce: Pkce, val state: String)

    private val pending = atomic<Pending?>(null)
    private val loginUrl = atomic<String?>(null)
    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    val isAvailable: Boolean get() = returnChannel.isAutomatic && PlatformAead.isSupported

    fun supports(platform: PlatformId): Boolean = registry[platform]?.auth != null

    fun reopenUrl(): String? = loginUrl.value?.takeIf { _state.value is State.Waiting }

    suspend fun begin(platform: PlatformId): String? {
        val auth = registry[platform]?.auth ?: return fail(platform, Reason.UNSUPPORTED)
        if (!isAvailable) return fail(platform, Reason.NO_RETURN_CHANNEL)
        cancel()
        _state.value = State.Preparing(platform)
        val session = Pending(platform, PlatformAead.secureRandomBytes(AEAD_KEY_BYTES), Pkce.generate(), randomHex(STATE_BYTES))
        pending.value = session
        val target = returnChannel.open { line -> accept(line) }
        if (target == null) {
            discard(session)
            return fail(platform, Reason.NO_RETURN_CHANNEL)
        }
        val origin = siteResolver.resolve().substringBefore(AUTH_SEGMENT)
        val url = buildString {
            append(origin).append(auth.loginPath)
            append("?s=").append(randomHex(TAG_BYTES))
            append("#k=").append(Base64Url.encode(session.key))
            append('&').append(target.fragmentParameter)
            append("&c=").append(session.pkce.challenge)
            append("&st=").append(session.state)
        }
        if (pending.value !== session) return null
        loginUrl.value = url
        _state.value = State.Waiting(platform)
        return url
    }

    fun cancel() {
        pending.getAndSet(null)?.key?.fill(0)
        loginUrl.value = null
        returnChannel.close()
        if (_state.value !is State.Finishing) _state.value = State.Idle
    }

    fun acknowledge() {
        val current = _state.value
        if (current is State.Done || current is State.Failed) _state.value = State.Idle
    }

    private suspend fun accept(line: String): LoginReturnOutcome {
        val session = pending.value ?: return LoginReturnOutcome.Rejected
        val reply = PlatformLoginPayload.decode(line, session.key, session.platform) ?: return LoginReturnOutcome.Rejected
        val origin = reply.redirectUri.substringBefore(AUTH_SEGMENT)
        if (reply.state != session.state || origin !in allowedOrigins) return LoginReturnOutcome.Rejected
        if (!pending.compareAndSet(session, null)) return LoginReturnOutcome.Rejected
        session.key.fill(0)
        loginUrl.value = null
        val auth = registry[session.platform]?.auth ?: return LoginReturnOutcome.Rejected
        _state.value = State.Finishing(session.platform)
        val tokens = when (val exchanged = auth.exchange(origin, reply.code, session.pkce.verifier, reply.redirectUri)) {
            is PlatformOutcome.Success -> exchanged.value
            is PlatformOutcome.Failure -> {
                failAfterReply(session.platform, if (exchanged.failure == PlatformFailure.Network) Reason.NETWORK else Reason.REJECTED)
                return LoginReturnOutcome.Rejected
            }
        }
        val identity = when (val who = auth.identity(tokens.accessToken)) {
            is PlatformOutcome.Success -> who.value
            is PlatformOutcome.Failure -> {
                auth.revoke(tokens.accessToken)
                failAfterReply(session.platform, Reason.IDENTITY)
                return LoginReturnOutcome.Rejected
            }
        }
        val account = storeIssuedGrant(
            save = { accounts.save(session.platform, identity, tokens, origin) },
            revoke = { auth.revoke(tokens.accessToken) }
        )
        if (account == null) {
            failAfterReply(session.platform, Reason.REJECTED)
            return LoginReturnOutcome.Rejected
        }
        _state.value = State.Done(account)
        return LoginReturnOutcome.Done
    }

    private fun failAfterReply(platform: PlatformId, reason: Reason) {
        _state.value = State.Failed(platform, reason)
    }

    private fun discard(session: Pending) {
        if (pending.compareAndSet(session, null)) session.key.fill(0)
    }

    private fun fail(platform: PlatformId, reason: Reason): String? {
        _state.value = State.Failed(platform, reason)
        return null
    }

    private companion object {
        const val AUTH_SEGMENT = "/auth/"
        const val STATE_BYTES = 16
        const val TAG_BYTES = 6
    }
}
