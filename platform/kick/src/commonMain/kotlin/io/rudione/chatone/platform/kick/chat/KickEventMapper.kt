package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.platform.chat.ChatEvent
import io.rudione.chatone.domain.platform.chat.ChatModes
import io.rudione.chatone.domain.platform.chat.ChatUser
import io.rudione.chatone.platform.kick.KickIds
import io.rudione.chatone.platform.kick.api.dto.KickMessageDto
import io.rudione.chatone.platform.kick.channel.KickChannel
import io.rudione.chatone.platform.kick.realtime.KickPublication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

internal class KickEventMapper(
    private val json: Json,
    private val messages: KickMessageMapper,
    private val nowMs: () -> Long
) {

    fun map(publication: KickPublication, channel: KickChannel): ChatEvent? = runCatching {
        val data = publication.data
        when (publication.event) {
            "ChatMessageEvent" -> messages.map(json.decodeFromJsonElement(KickMessageDto.serializer(), data), channel)
                ?.let(ChatEvent::Message)
            "MessageDeletedEvent" -> data.obj("message")?.text("id")?.takeIf(KickIds.MESSAGE_ID::matches)?.let(ChatEvent::MessageDeleted)
            "UserBannedEvent" -> banned(data)
            "UserUnbannedEvent" -> data.obj("user")?.let(::userOf)?.let { ChatEvent.UserUnbanned(it.userId, it.login) }
            "ChatroomClearEvent" -> ChatEvent.ChatCleared
            "ChatroomUpdatedEvent" -> ChatEvent.ModesChanged(modesOf(data))
            "SubscriptionEvent" -> named(data.text("username"))?.let { user ->
                ChatEvent.Subscription(user, data.number("months")?.toInt()?.coerceIn(0, MAX_MONTHS) ?: 1, cleanText(data.text("custom_message")))
            }
            "GiftedSubscriptionsEvent" -> ChatEvent.GiftedSubscriptions(
                gifter = named(data.text("gifter_username")),
                recipients = data.texts("gifted_usernames", MAX_RECIPIENTS).mapNotNull { name -> named(name)?.login },
                gifterTotal = data.number("gifter_total")?.toInt()?.coerceAtLeast(0)
            )
            "RewardRedeemedEvent" -> named(data.text("username"))?.let { user ->
                val title = KickText.clean(data.text("reward_title").orEmpty(), MAX_TITLE)
                if (title.isEmpty()) null else ChatEvent.RewardRedeemed(user, title, cleanText(data.text("user_input")))
            }
            "KicksGifted" -> {
                val sender = data.obj("sender")?.let(::userOf)
                val gift = data.obj("gift")
                val name = KickText.clean(gift?.text("name").orEmpty(), MAX_TITLE)
                val amount = gift?.number("amount")?.coerceAtLeast(0) ?: 0
                if (sender == null || name.isEmpty()) null else ChatEvent.PaidGift(sender, name, amount, cleanText(data.text("message")))
            }
            "StreamHostEvent" -> named(data.text("host_username"))?.let { host ->
                ChatEvent.Hosted(host, data.number("number_viewers")?.toInt()?.coerceAtLeast(0) ?: 0)
            }
            "PinnedMessageCreatedEvent" -> pinned(data)
            "PinnedMessageDeletedEvent" -> ChatEvent.MessageUnpinned
            else -> null
        }
    }.getOrNull()

    private fun banned(data: JsonObject): ChatEvent? {
        val user = data.obj("user")?.let(::userOf) ?: return null
        val minutes = data.number("duration") ?: 0
        val timeout = when {
            data.flag("permanent") -> null
            minutes > 0 -> minutes.coerceAtMost(MAX_TIMEOUT_MINUTES) * 60
            else -> data.text("expires_at")?.let { raw ->
                runCatching { (Instant.parse(raw).toEpochMilliseconds() - nowMs()) / 1_000 }.getOrNull()?.coerceAtLeast(1)
            }
        }
        return ChatEvent.UserMessagesCleared(user.userId, user.login, timeout)
    }

    private fun pinned(data: JsonObject): ChatEvent? {
        val message = data.obj("message") ?: return null
        val id = message.text("id")?.takeIf(KickIds.MESSAGE_ID::matches) ?: return null
        val text = KickContentParser.parse(message.text("content") ?: message.text("text").orEmpty()).text
        return ChatEvent.MessagePinned(
            messageId = id,
            text = text,
            author = message.obj("sender")?.let(::userOf),
            pinnedBy = data.obj("pinnedBy")?.let(::userOf) ?: data.obj("pinned_by")?.let(::userOf)
        )
    }

    private fun modesOf(data: JsonObject): ChatModes {
        val slow = data.obj("slow_mode")
        val followers = data.obj("followers_mode")
        return ChatModes(
            slowSeconds = slow?.takeIf { it.flag("enabled") }?.number("message_interval")?.toInt()?.coerceAtLeast(1),
            followersOnlyMinutes = followers?.takeIf { it.flag("enabled") }?.let { (it.number("min_duration") ?: 0).toInt().coerceAtLeast(0) },
            subscribersOnly = data.obj("subscribers_mode")?.flag("enabled") == true,
            emotesOnly = data.obj("emotes_mode")?.flag("enabled") == true
        )
    }

    private fun userOf(raw: JsonObject): ChatUser? {
        val name = KickText.clean(raw.text("username").orEmpty(), MAX_NAME)
        val login = name.lowercase().takeIf(LOGIN::matches) ?: return null
        val id = raw.number("id")?.takeIf { it > 0 }
        return ChatUser(userId = id?.let(KickIds::user).orEmpty(), login = login, displayName = name)
    }

    private fun named(raw: String?): ChatUser? {
        val name = KickText.clean(raw.orEmpty(), MAX_NAME)
        val login = name.lowercase().takeIf(LOGIN::matches) ?: return null
        return ChatUser(userId = "", login = login, displayName = name)
    }

    private fun cleanText(raw: String?): String? = raw?.let { KickContentParser.parse(it).text }?.takeIf { it.isNotEmpty() }

    private companion object {
        const val MAX_MONTHS = 1_200
        const val MAX_RECIPIENTS = 200
        const val MAX_TITLE = 120
        const val MAX_NAME = 40
        const val MAX_TIMEOUT_MINUTES = 60L * 24 * 365
        val LOGIN = Regex("[a-z0-9_-]{1,40}")
    }
}
