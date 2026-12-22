package io.rudione.chatone.presentation.chat.multichat

import com.russhwolf.settings.Settings
import io.github.aakira.napier.Napier
import io.rudione.chatone.data.repository.AccountManager
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChatPanel
import kotlinx.coroutines.CancellationException

class PanelPersistence(private val settings: Settings) {
    companion object {
        private const val KEY_PANELS = "multichat_open_panels"
    }

    private fun read(key: String): List<String> {
        val raw = settings.getStringOrNull(key) ?: return emptyList()
        if (raw.length > 2048) return emptyList()
        return raw.splitToSequence(',').mapNotNull { item ->
            ChannelRef.fromKey(item.trim().removePrefix("#").lowercase())?.key
        }.distinct().take(ChatPanel.MAX_PANELS).toList()
    }

    private fun write(key: String, panels: List<ChatPanel>) {
        if (panels.isEmpty()) settings.remove(key)
        else settings.putString(key, panels.joinToString(",") { it.channelLogin })
    }

    // Restore before collecting. Never write an initial empty flow over stored state.
    internal suspend fun bind(manager: ChatPanelManager, owner: String? = null) {
        val key = owner?.let { AccountManager.panelKey(it) } ?: KEY_PANELS
        val initial = try {
            read(key)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            manager.closeAll()
            Napier.w("Could not read saved panels")
            return
        }
        manager.restore(initial)
        var saved = initial
        manager.panels.collect { panels ->
            val logins = panels.map { it.channelLogin }
            if (logins != saved) {
                try {
                    write(key, panels)
                    saved = logins
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Napier.w("Could not save open panels")
                }
            }
        }
    }

    fun save(panelManager: ChatPanelManager) = write(KEY_PANELS, panelManager.panels.value)

    fun load(panelManager: ChatPanelManager) {
        read(KEY_PANELS).forEach { panelManager.openPanel(it) }
    }

    fun clear() = settings.remove(KEY_PANELS)
}
