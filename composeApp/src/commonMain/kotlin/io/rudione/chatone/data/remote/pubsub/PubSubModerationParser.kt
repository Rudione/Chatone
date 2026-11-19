package io.rudione.chatone.data.remote.pubsub

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.AutoModMessageParts
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal object PubSubModerationParser {
    private const val TAG = "TwitchPubSub"
    private val json = Json { ignoreUnknownKeys = true }

    fun modAction(channelId: String, payload: String): IrcEvent.ModeratorAction? = try {
        val outer = json.parseToJsonElement(payload) as? JsonObject
        val data = (outer?.get("data") as? JsonObject) ?: outer
        data?.let { parseModAction(channelId, it) }
    } catch (e: Exception) {
        Napier.e("ModAction parse error: ${e.message}", e, tag = TAG)
        null
    }

    fun autoMod(channelId: String, payload: String): IrcEvent? = try {
        val root = json.parseToJsonElement(payload) as? JsonObject
        val data = root?.takeIf { it.text("type") == "automod_caught_message" }?.get("data") as? JsonObject
        data?.let { parseAutoMod(channelId, it) }
    } catch (e: Exception) {
        Napier.e("AutoMod message parse error: ${e.message}", e, tag = TAG)
        null
    }

    private fun parseModAction(channelId: String, data: JsonObject): IrcEvent.ModeratorAction? {
        val moderatorObj = data["moderator"] as? JsonObject
        val targetObj = data["target"] as? JsonObject
        val rawAction = data.text("moderation_action") ?: data.text("type") ?: return null
        val moderator = data.text("created_by") ?: moderatorObj?.text("login") ?: return null
        val args = (data["args"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
        val action = actionOf(rawAction)
        return IrcEvent.ModeratorAction(
            channel = channelId,
            action = action,
            moderator = moderator,
            moderatorUserId = data.text("created_by_user_id") ?: moderatorObj?.text("user_id"),
            target = args.firstOrNull() ?: data.text("target_user_login") ?: targetObj?.text("login"),
            targetUserId = data.text("target_user_id") ?: targetObj?.text("user_id"),
            duration = if (action == IrcEvent.ModeratorAction.ACTION_TIMEOUT) args.getOrNull(1)?.toIntOrNull() else null,
            reason = when (action) {
                IrcEvent.ModeratorAction.ACTION_BAN, IrcEvent.ModeratorAction.ACTION_UNBAN -> args.getOrNull(1)
                IrcEvent.ModeratorAction.ACTION_TIMEOUT -> args.getOrNull(2)
                else -> null
            },
            targetMessageId = if (action == IrcEvent.ModeratorAction.ACTION_DELETE) args.getOrNull(2) ?: args.getOrNull(1) else null
        ).also { Napier.d("ModAction: ${it.action} by ${it.moderator} on ${it.target ?: "-"} dur=${it.duration}", tag = TAG) }
    }

    private fun actionOf(raw: String): String = when (raw.lowercase()) {
        "ban" -> IrcEvent.ModeratorAction.ACTION_BAN
        "timeout" -> IrcEvent.ModeratorAction.ACTION_TIMEOUT
        "unban" -> IrcEvent.ModeratorAction.ACTION_UNBAN
        "untimeout" -> IrcEvent.ModeratorAction.ACTION_UNTIMEOUT
        "delete", "delete_notification" -> IrcEvent.ModeratorAction.ACTION_DELETE
        "clear", "clear_chat" -> IrcEvent.ModeratorAction.ACTION_CLEAR
        "mod" -> IrcEvent.ModeratorAction.ACTION_MOD
        "unmod" -> IrcEvent.ModeratorAction.ACTION_UNMOD
        "vip", "add_vip" -> IrcEvent.ModeratorAction.ACTION_VIP
        "unvip", "remove_vip" -> IrcEvent.ModeratorAction.ACTION_UNVIP
        else -> raw.lowercase()
    }

    private fun parseAutoMod(channelId: String, data: JsonObject): IrcEvent? {
        val messageObj = data["message"] as? JsonObject
        val status = data.text("status")
        if (status == "ALLOWED" || status == "DENIED") {
            val msgId = messageObj?.text("id") ?: data.text("message_id") ?: return null
            val resolvedBy = data.text("resolver_login") ?: (data["moderator"] as? JsonObject)?.text("login") ?: "a moderator"
            Napier.d("AutoMod resolved by $resolvedBy: msgId=$msgId status=$status", tag = TAG)
            return IrcEvent.AutoModResolved(
                channel = channelId,
                msgId = msgId,
                resolvedBy = resolvedBy,
                action = status,
                authorLogin = (messageObj?.get("sender") as? JsonObject)?.text("login")
            )
        }
        val msgId = messageObj?.text("id") ?: data.text("message_id") ?: return null
        val contentObj = messageObj?.get("content") as? JsonObject
        val text = contentObj?.text("text") ?: messageObj?.text("text") ?: data.text("message").orEmpty()
        val sender = (messageObj?.get("sender") as? JsonObject) ?: (data["sender"] as? JsonObject)
        val login = sender?.text("login").orEmpty()
        val (category, level) = reasonOf(data)
        Napier.d("AutoMod held: msgId=$msgId user=$login reason=$category/$level", tag = TAG)
        return IrcEvent.AutoModHeld(
            channel = channelId,
            msgId = msgId,
            userId = sender?.text("user_id").orEmpty(),
            username = login,
            displayName = sender?.text("display_name") ?: login,
            message = text,
            color = sender?.text("chat_color"),
            reasonCategory = category,
            reasonLevel = level,
            flaggedFragments = flaggedFragments(contentObj),
            badges = AutoModMessageParts.pubSubBadges(sender),
            emotes = AutoModMessageParts.twitchEmotes(AutoModMessageParts.pubSubFragments(contentObj), text)
        )
    }

    private fun reasonOf(data: JsonObject): Pair<String?, Int?> {
        data.text("content_category")?.let { return it to data.text("content_level")?.toIntOrNull() }
        val strongest = (data["content_classification"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.mapNotNull { item -> item.text("category")?.let { it to (item.text("level")?.toIntOrNull() ?: 0) } }
            ?.maxByOrNull { it.second }
        if (strongest != null) return strongest.first to strongest.second
        return (data.text("reason") ?: data.text("reason_code")) to data.text("content_level")?.toIntOrNull()
    }

    private fun flaggedFragments(content: JsonObject?): List<String> =
        (content?.get("fragments") as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.filter { fragment -> !fragment.text("text").isNullOrBlank() && fragment.hasAutoModTopics() }
            ?.mapNotNull { it.text("text") }
            .orEmpty()

    private fun JsonObject.hasAutoModTopics(): Boolean {
        val topics = (this["automod"] as? JsonObject)?.get("topics") as? JsonObject
        return !topics.isNullOrEmpty()
    }

    private fun JsonObject.text(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()
}
