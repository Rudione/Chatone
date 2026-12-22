package io.rudione.chatone.data.repository

import com.russhwolf.settings.PreferencesSettings
import io.rudione.chatone.domain.model.MentionEntry
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals

class MentionMuteCountTest {
    @Test
    fun unreadCountUsesCurrentMuteRulesWithoutChangingReadState() {
        val node = Preferences.userRoot().node("chatone-test-mention-count-" + System.nanoTime())
        try {
            val repository = MentionMuteRepository(PreferencesSettings(node))
            val twitch = MentionEntry("m", "alice", "bob", "Bob", text = "demo", timestamp = 42)
            val kick = twitch.copy(channelLogin = "kick:alice")
            val entries = listOf(twitch, kick)
            assertEquals(2, repository.countUnread(entries))
            repository.muteUserInChannel("BOB", "kick:alice")
            assertEquals(1, repository.countUnread(entries))
            repository.muteUser("bob")
            assertEquals(0, repository.countUnread(entries))
            repository.unmuteUser("bob")
            assertEquals(1, repository.countUnread(entries))
            repository.unmuteUserInChannel("bob", "kick:alice")
            assertEquals(1, repository.countUnread(listOf(twitch.copy(isRead = true), kick)))
        } finally {
            node.removeNode()
        }
    }
}
