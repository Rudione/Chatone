package io.rudione.chatone.presentation.account

import com.russhwolf.settings.Settings
import io.rudione.chatone.data.repository.AccountManager
import io.github.aakira.napier.Napier
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.util.settings.SettingsImportExport

class PerAccountSettingsLoader internal constructor(
    private val accountManager: AccountManager,
    private val settings: Settings,
    private val notifyChange: () -> Unit
) {
    constructor(accountManager: AccountManager) : this(
        accountManager, SettingsViewModel.settings, { SettingsViewModel.notifyExternalChange() }
    )

    companion object {
        private const val TAG = "PerAccountSettings"
    }

    private fun currentSnapshotJson(): String =
        SettingsImportExport.toJson(SettingsImportExport.snapshot(settings))

    fun captureFor(userId: String) {
        val json = currentSnapshotJson()
        if (userId.isNotBlank() && accountManager.isOverrideEnabled(userId)) {
            accountManager.saveSettingsOverrideJson(userId, json)
            Napier.d("Captured account settings profile", tag = TAG)
        } else {
            accountManager.saveGlobalBaseJson(json)
            Napier.d("Captured global base settings", tag = TAG)
        }
    }

    fun applyFor(userId: String): Boolean = applyFor(userId) {}

    private fun applyFor(userId: String, commit: () -> Unit): Boolean {
        val target = if (isAccountUsingCustom(userId)) {
            accountManager.getSettingsOverrideJson(userId)
        } else {
            accountManager.getGlobalBaseJson()
        }
        if (target.isNullOrBlank()) return false
        val backup = SettingsImportExport.fromProfileJson(target) ?: return false
        SettingsImportExport.applyProfile(settings, backup, commit)
        notifyChange()
        return true
    }

    internal fun switchProfile(previousId: String, nextId: String) {
        if (previousId == nextId) return
        check(previousId == accountManager.activeAccountId.value)
        if (!isAccountUsingCustom(previousId) && !isAccountUsingCustom(nextId)) {
            accountManager.setActiveAccount(nextId)
            return
        }
        captureFor(previousId)
        check(applyFor(nextId) { accountManager.setActiveAccount(nextId) }) { "Account settings unavailable" }
    }

    fun setOverrideEnabled(userId: String, enabled: Boolean) {
        trySetOverrideEnabled(userId, enabled)
    }

    internal fun trySetOverrideEnabled(userId: String, enabled: Boolean): Boolean {
        if (userId.isBlank()) return false
        if (isAccountUsingCustom(userId) == enabled) return true
        val activeId = accountManager.activeAccountId.value
        return try {
            if (enabled) {
                val snapshot = currentSnapshotJson()
                if (!isAccountUsingCustom(activeId)) accountManager.saveGlobalBaseJson(snapshot)
                accountManager.saveSettingsOverrideJson(userId, snapshot)
                accountManager.setOverrideEnabled(userId, true)
            } else {
                if (userId == activeId) {
                    if (!applyFor("") { accountManager.setOverrideEnabled(userId, false) }) return false
                } else {
                    accountManager.setOverrideEnabled(userId, false)
                }
                // The flag is committed. A stale, disabled snapshot must not undo the switch.
                try {
                    accountManager.saveSettingsOverrideJson(userId, null)
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Napier.w("Could not remove disabled settings", tag = TAG)
                }
            }
            true
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (_: Exception) {
            Napier.w("Account settings unavailable", tag = TAG)
            false
        }
    }

    fun isAccountUsingCustom(userId: String): Boolean =
        userId.isNotBlank() && accountManager.isOverrideEnabled(userId)
}
