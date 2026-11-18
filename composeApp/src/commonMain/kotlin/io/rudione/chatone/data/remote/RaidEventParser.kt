package io.rudione.chatone.data.remote

import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.domain.raid.RaidPhase
import io.rudione.chatone.domain.raid.RaidTarget
import io.rudione.chatone.domain.raid.RaidUpdate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

object RaidEventParser {

    const val TOPIC_PREFIX = "raid."

    private const val AVATAR_SIZE = "70x70"
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(topic: String, message: String): IrcEvent.RaidUpdated? {
        val channelId = topic.removePrefix(TOPIC_PREFIX).takeIf { topic.startsWith(TOPIC_PREFIX) && it.isNotBlank() }
            ?: return null
        val root = runCatching { json.parseToJsonElement(message) as? JsonObject }.getOrNull() ?: return null
        val phase = phaseOf(root.text("type")) ?: return null
        val raid = root.obj("raid") ?: root.obj("data")?.obj("raid") ?: return null
        val sourceId = raid.text("source_id", "sourceID")
        if (sourceId != null && sourceId != channelId) return null
        val target = targetOf(raid)
        if (phase == RaidPhase.COUNTDOWN && target == null) return null
        return IrcEvent.RaidUpdated(
            channelId = channelId,
            update = RaidUpdate(
                phase = phase,
                raidId = raid.text("id"),
                target = target,
                viewerCount = raid.int("viewer_count", "viewerCount")?.coerceAtLeast(0),
                countdownSeconds = raid.int("force_raid_now_seconds", "forceRaidNowSeconds")?.takeIf { it > 0 }
            )
        )
    }

    private fun avatarUrl(template: String?): String? = template
        ?.replace("%s", AVATAR_SIZE)
        ?.replace("{width}x{height}", AVATAR_SIZE)
        ?.takeIf { it.startsWith("https://") }

    private fun phaseOf(type: String?): RaidPhase? = when (type?.lowercase()) {
        "raid_update", "raid_update_v2" -> RaidPhase.COUNTDOWN
        "raid_go", "raid_go_v2" -> RaidPhase.LAUNCHED
        "raid_cancel", "raid_cancel_v2" -> RaidPhase.CANCELLED
        else -> null
    }

    private fun targetOf(raid: JsonObject): RaidTarget? {
        val id = raid.text("target_id", "targetID") ?: return null
        val login = raid.text("target_login", "targetLogin").orEmpty()
        val displayName = raid.text("target_display_name", "targetDisplayName").orEmpty()
        if (login.isEmpty() && displayName.isEmpty()) return null
        return RaidTarget(
            id = id,
            login = login.lowercase(),
            displayName = displayName,
            avatarUrl = avatarUrl(raid.text("target_profile_image", "targetProfileImage"))
        )
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.text(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
    }

    private fun JsonObject.int(vararg keys: String): Int? = keys.firstNotNullOfOrNull { key ->
        val primitive = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
        primitive.contentOrNull?.toIntOrNull() ?: primitive.doubleOrNull?.toInt()
    }
}
