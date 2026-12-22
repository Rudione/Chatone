package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.chat.ChatModes
import io.rudione.chatone.platform.kick.api.dto.KickMessageDto
import io.rudione.chatone.platform.kick.api.dto.KickSenderDto
import io.rudione.chatone.platform.kick.channel.KickChannel
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KickMessageContractTest {
    private val channel = KickChannel(
        ref = ChannelRef(PlatformId.Kick, "alice"), channelId = 99, userId = 42, roomId = 12,
        displayName = "Alice", avatarUrl = "", subscriberBadges = emptyList(), modes = ChatModes(), live = null
    )
    private val mapper = KickMessageMapper(Json) { 77L }
    private val dto = KickMessageDto(
        id = "m-1", content = "hello", sender = KickSenderDto(id = 7, username = "viewer"),
        createdAt = "2026-01-01T00:00:00Z"
    )

    @Test
    fun sourceIdAndPlatformKeysStayDistinct() {
        val message = assertNotNull(mapper.map(dto, channel))
        assertEquals("m-1", message.id)
        assertEquals("kick:42", message.channelId)
        assertEquals("kick:alice", message.channelName)
        assertEquals("kick:7", message.userId)
        assertEquals(1_767_225_600_000L, message.timestamp)
        assertEquals(77L, mapper.map(dto.copy(createdAt = "unknown"), channel)?.timestamp)
    }

    @Test
    fun missingIdentityOrEmptyContentIsRejected() {
        assertNull(mapper.map(dto.copy(sender = null), channel))
        assertNull(mapper.map(dto.copy(id = ""), channel))
        assertNull(mapper.map(dto.copy(content = ""), channel))
    }

    @Test
    fun historyAndLiveShareOnlyABoundedDeduplicationWindow() {
        val seen = RecentIds(2)
        assertTrue(seen.add("m1"))
        assertTrue(seen.add("m2"))
        assertFalse(seen.add("m1"))
        assertTrue(seen.add("m3"))
        assertTrue(seen.add("m1"))
    }
}
