package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.platform.kick.KickIds
import io.rudione.chatone.platform.kick.api.dto.KickMessageDto
import io.rudione.chatone.platform.kick.api.dto.KickReplyMetadataDto
import io.rudione.chatone.platform.kick.api.dto.KickSenderDto
import io.rudione.chatone.platform.kick.channel.KickChannel
import io.rudione.chatone.platform.kick.realtime.JsonPayload
import kotlinx.serialization.json.Json
import kotlin.time.Instant

internal class KickMessageMapper(private val json: Json, private val nowMs: () -> Long) {

    fun map(dto: KickMessageDto, channel: KickChannel): ChatMessage? {
        val id = dto.id.takeIf(KickIds.MESSAGE_ID::matches) ?: return null
        val sender = dto.sender?.takeIf { it.id > 0 } ?: return null
        val login = loginOf(sender) ?: return null
        val content = KickContentParser.parse(dto.content)
        if (content.text.isEmpty()) return null
        val badges = KickBadgeMapper.map(sender.identity, channel)
        val reply = if (dto.type == REPLY) replyOf(dto) else null
        val parent = reply?.originalMessage?.takeIf { KickIds.MESSAGE_ID.matches(it.id) }
        val parentSender = reply?.originalSender
        return ChatMessage(
            id = id,
            channelId = KickIds.user(channel.userId),
            channelName = channel.ref.key,
            userId = KickIds.user(sender.id),
            username = login,
            displayName = displayNameOf(sender, login),
            message = content.text,
            timestamp = dto.createdAt?.let(::parseTime) ?: nowMs(),
            color = sender.identity?.color?.takeIf(COLOR::matches),
            badges = badges.badges,
            emotes = content.emotes,
            isModerator = badges.roles.moderator,
            isSubscriber = badges.roles.subscriber,
            isVip = badges.roles.vip,
            isBroadcaster = badges.roles.broadcaster || sender.id == channel.userId,
            replyParentMsgId = parent?.id,
            replyParentUserLogin = parentSender?.let(::loginOf),
            replyParentDisplayName = parentSender?.let { s -> loginOf(s)?.let { displayNameOf(s, it) } },
            replyParentMsgBody = parent?.let { KickContentParser.parse(it.content).text },
            replyThreadParentMsgId = parent?.let { it.threadParentId?.takeIf(KickIds.MESSAGE_ID::matches) ?: it.id }
        )
    }

    private fun replyOf(dto: KickMessageDto): KickReplyMetadataDto? {
        val metadata = JsonPayload.objectOf(dto.metadata, json) ?: return null
        return runCatching { json.decodeFromJsonElement(KickReplyMetadataDto.serializer(), metadata) }.getOrNull()
    }

    private fun loginOf(sender: KickSenderDto): String? =
        sender.username.lowercase().takeIf(LOGIN::matches)
            ?: sender.slug.lowercase().takeIf(LOGIN::matches)

    private fun displayNameOf(sender: KickSenderDto, login: String): String =
        KickText.clean(sender.username, MAX_NAME).ifEmpty { login }

    private fun parseTime(raw: String): Long? = runCatching { Instant.parse(raw).toEpochMilliseconds() }.getOrNull()

    private companion object {
        const val REPLY = "reply"
        const val MAX_NAME = 40
        val LOGIN = Regex("[a-z0-9_-]{1,40}")
        val COLOR = Regex("#[0-9a-fA-F]{6}")
    }
}
