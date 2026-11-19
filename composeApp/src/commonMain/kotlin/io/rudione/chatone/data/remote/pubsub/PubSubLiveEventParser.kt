package io.rudione.chatone.data.remote.pubsub

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.dto.PollChoice
import io.rudione.chatone.data.remote.dto.PollData
import io.rudione.chatone.data.remote.dto.PredictionData
import io.rudione.chatone.data.remote.dto.PredictionOutcome
import io.rudione.chatone.data.remote.pinnedChatBadges
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object PubSubLiveEventParser {
    private const val TAG = "TwitchPubSub"
    private val json = Json { ignoreUnknownKeys = true }

    fun poll(channelId: String, payload: String): IrcEvent.PollUpdated? = try {
        val root = json.parseToJsonElement(payload).jsonObject
        val type = root.text("type")
        when {
            type == null -> null
            type.equals("POLL_ARCHIVE", ignoreCase = true) -> IrcEvent.PollUpdated(channelId, null)
            else -> root["data"]?.jsonObject?.get("poll")?.jsonObject?.let { poll -> pollData(poll) }
                ?.let { IrcEvent.PollUpdated(channelId, it) }
        }
    } catch (e: Exception) {
        Napier.w("PubSub poll parse failed: ${e.message}", tag = TAG)
        null
    }

    fun prediction(channelId: String, payload: String): IrcEvent.PredictionUpdated? = try {
        val event = json.parseToJsonElement(payload).jsonObject["data"]?.jsonObject?.get("event")?.jsonObject
        val id = event?.text("id")
        if (event == null || id == null) null else {
            val outcomes = event["outcomes"]?.jsonArray?.mapNotNull { element ->
                val outcome = element.jsonObject
                val outcomeId = outcome.text("id") ?: return@mapNotNull null
                PredictionOutcome(
                    id = outcomeId,
                    title = outcome.text("title").orEmpty(),
                    users = outcome.text("total_users")?.toIntOrNull() ?: 0,
                    channelPoints = outcome.text("total_points")?.toIntOrNull() ?: 0,
                    color = outcome.text("color") ?: "BLUE"
                )
            }.orEmpty()
            IrcEvent.PredictionUpdated(
                channelId,
                PredictionData(
                    id = id,
                    broadcasterId = event.text("channel_id").orEmpty(),
                    title = event.text("title").orEmpty(),
                    winningOutcomeId = event.text("winning_outcome_id"),
                    outcomes = outcomes,
                    predictionWindow = event.text("prediction_window_seconds")?.toIntOrNull() ?: 0,
                    status = event.text("status").orEmpty(),
                    createdAt = event.text("created_at"),
                    endedAt = event.text("ended_at"),
                    lockedAt = event.text("locked_at")
                )
            )
        }
    } catch (e: Exception) {
        Napier.w("PubSub prediction parse failed: ${e.message}", tag = TAG)
        null
    }

    fun pinned(channelId: String, payload: String): IrcEvent.PinnedChatUpdated = try {
        val root = json.parseToJsonElement(payload).jsonObject
        val data = root["data"] as? JsonObject
        when (root.text("type")) {
            "pin-message", "update-message" -> IrcEvent.PinnedChatUpdated(channelId, pin = data?.let(::pinPayload))
            "unpin-message" -> IrcEvent.PinnedChatUpdated(
                channelId,
                isUnpin = true,
                unpinId = listOf("id", "pin_id", "pinned_chat_message_id").firstNotNullOfOrNull { key ->
                    data?.text(key)?.takeIf { it.isNotBlank() }
                },
                unpinnedBy = (data?.get("unpinned_by") as? JsonObject)?.text("display_name")
            )
            else -> IrcEvent.PinnedChatUpdated(channelId)
        }
    } catch (e: Exception) {
        Napier.w("PubSub pin payload parse failed: ${e.message}", tag = TAG)
        IrcEvent.PinnedChatUpdated(channelId)
    }

    private fun pollData(poll: JsonObject): PollData? {
        val id = poll.text("poll_id") ?: return null
        val choices = poll["choices"]?.jsonArray?.mapNotNull { element ->
            val choice = element.jsonObject
            val choiceId = choice.text("choice_id") ?: return@mapNotNull null
            val votes = choice["votes"] as? JsonObject
            PollChoice(
                id = choiceId,
                title = choice.text("title").orEmpty(),
                votes = votes?.text("base")?.toIntOrNull() ?: 0,
                channelPointsVotes = votes?.text("channel_points")?.toIntOrNull() ?: 0,
                bitsVotes = votes?.text("bits")?.toIntOrNull() ?: 0
            )
        }.orEmpty()
        return PollData(
            id = id,
            broadcasterId = poll.text("owned_by").orEmpty(),
            title = poll.text("title").orEmpty(),
            choices = choices,
            status = poll.text("status").orEmpty(),
            duration = poll.text("duration_seconds")?.toIntOrNull() ?: 0,
            startedAt = poll.text("started_at"),
            endedAt = poll.text("ended_at"),
            remainingMs = poll.text("remaining_duration_milliseconds")?.toLongOrNull()
        )
    }

    private fun pinPayload(data: JsonObject): IrcEvent.PinnedChatPayload? {
        val message = data["message"] as? JsonObject ?: return null
        val sender = message["sender"] as? JsonObject
        val pinnedBy = data["pinned_by"] as? JsonObject
        val senderName = sender?.text("display_name").orEmpty()
        return IrcEvent.PinnedChatPayload(
            pinId = data.text("id").orEmpty(),
            messageId = message.text("id").orEmpty(),
            text = (message["content"] as? JsonObject)?.text("text").orEmpty(),
            senderId = sender?.text("id").orEmpty(),
            senderName = senderName,
            senderLogin = sender?.text("login")?.takeIf { it.isNotBlank() } ?: senderName.lowercase(),
            senderColor = sender?.text("chat_color"),
            endsAtEpochMs = message.text("ends_at")?.toLongOrNull()?.takeIf { it > 0 }?.times(1000),
            pinnerName = pinnedBy?.text("display_name").orEmpty(),
            pinnerUserId = pinnedBy?.text("id").orEmpty(),
            pinnerLogin = pinnedBy?.text("login").orEmpty(),
            pinnerBadges = pinnedChatBadges(pinnedBy),
            pinnerColor = pinnedBy?.text("chat_color")
        )
    }

    private fun JsonObject.text(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()
}
