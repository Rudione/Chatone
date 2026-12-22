package io.rudione.chatone.data.repository

import com.russhwolf.settings.Settings
import io.rudione.chatone.domain.model.AccountProxyConfig
import io.rudione.chatone.util.security.getSecret
import io.rudione.chatone.util.security.tryPutSecret
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

class AccountManager(private val settings: Settings) {

    companion object {
        internal fun panelKey(userId: String): String =
            if (userId.isEmpty()) "multichat_open_panels_guest" else "multichat_open_panels_user_$userId"

        private const val KEY_ACTIVE_USER_ID = "account_active_user_id"
        private const val KEY_PROXY_PREFIX = "account_proxy_"
        private const val KEY_OVERRIDE_PREFIX = "account_settings_override_"
        private const val KEY_USE_OVERRIDE_PREFIX = "account_use_override_"
        private const val KEY_GLOBAL_SETTINGS_BASE = "account_global_settings_base"
    }

    private val _activeAccountId = MutableStateFlow(settings.getStringOrNull(KEY_ACTIVE_USER_ID) ?: "")
    val activeAccountId: StateFlow<String> = _activeAccountId.asStateFlow()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val _activeProxy = MutableStateFlow(resolveActiveProxy())
    val activeProxy: StateFlow<AccountProxyConfig?> = _activeProxy.asStateFlow()

    fun setActiveAccount(userId: String) {
        val proxy = getProxy(userId)?.takeIf { it.enabled && it.isValid }
        val previous = settings.getStringOrNull(KEY_ACTIVE_USER_ID)
        try {
            settings.putString(KEY_ACTIVE_USER_ID, userId)
            check(settings.getStringOrNull(KEY_ACTIVE_USER_ID) == userId)
        } catch (error: Exception) {
            if (previous == null) settings.remove(KEY_ACTIVE_USER_ID)
            else settings.putString(KEY_ACTIVE_USER_ID, previous)
            throw error
        }
        _activeAccountId.value = userId
        _activeProxy.value = proxy
    }

    private fun resolveActiveProxy(): AccountProxyConfig? =
        getProxy(_activeAccountId.value)?.takeIf { it.enabled && it.isValid }

    private fun refreshActiveProxy() {
        _activeProxy.value = resolveActiveProxy()
    }

    fun getProxy(userId: String): AccountProxyConfig? {
        if (userId.isBlank()) return null
        val raw = settings.getSecret(KEY_PROXY_PREFIX + userId).takeIf { it.isNotEmpty() } ?: return null
        return runCatching { json.decodeFromString<AccountProxyConfig>(raw) }.getOrNull()
    }

    fun saveProxy(userId: String, proxy: AccountProxyConfig?) {
        trySaveProxy(userId, proxy)
    }

    internal fun trySaveProxy(userId: String, proxy: AccountProxyConfig?): Boolean {
        if (userId.isBlank()) return false
        val key = KEY_PROXY_PREFIX + userId
        val payload = proxy?.let { json.encodeToString(AccountProxyConfig.serializer(), it) }.orEmpty()
        if (!settings.tryPutSecret(key, payload)) return false
        refreshActiveProxy()
        return true
    }

    internal fun tryDisableProxy(userId: String): Boolean {
        val existing = getProxy(userId) ?: return !settings.hasKey(KEY_PROXY_PREFIX + userId)
        return trySaveProxy(userId, existing.copy(enabled = false))
    }

    fun isOverrideEnabled(userId: String): Boolean {
        if (userId.isBlank()) return false
        return settings.getBoolean(KEY_USE_OVERRIDE_PREFIX + userId, false)
    }

    fun setOverrideEnabled(userId: String, enabled: Boolean) {
        if (userId.isBlank()) return
        val key = KEY_USE_OVERRIDE_PREFIX + userId
        val previous = settings.getBooleanOrNull(key)
        try {
            settings.putBoolean(key, enabled)
            check(settings.getBooleanOrNull(key) == enabled)
        } catch (error: Exception) {
            if (previous == null) settings.remove(key) else settings.putBoolean(key, previous)
            throw error
        }
    }

    fun getSettingsOverrideJson(userId: String): String? {
        if (userId.isBlank()) return null
        return settings.getStringOrNull(KEY_OVERRIDE_PREFIX + userId)
    }

    fun saveSettingsOverrideJson(userId: String, json: String?) {
        if (userId.isBlank()) return
        if (json == null) settings.remove(KEY_OVERRIDE_PREFIX + userId)
        else settings.putString(KEY_OVERRIDE_PREFIX + userId, json)
    }

    fun getGlobalBaseJson(): String? =
        settings.getStringOrNull(KEY_GLOBAL_SETTINGS_BASE)

    fun saveGlobalBaseJson(json: String?) {
        if (json == null) settings.remove(KEY_GLOBAL_SETTINGS_BASE)
        else settings.putString(KEY_GLOBAL_SETTINGS_BASE, json)
    }

    fun deleteAllPerAccountData(userId: String) {
        if (userId.isBlank()) return
        settings.remove(panelKey(userId))
        settings.remove(KEY_PROXY_PREFIX + userId)
        settings.remove(KEY_OVERRIDE_PREFIX + userId)
        settings.remove(KEY_USE_OVERRIDE_PREFIX + userId)
        refreshActiveProxy()
    }
}
