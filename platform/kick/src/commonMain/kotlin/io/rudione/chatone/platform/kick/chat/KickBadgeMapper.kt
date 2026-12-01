package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.Badge
import io.rudione.chatone.platform.kick.KickUrls
import io.rudione.chatone.platform.kick.api.dto.KickIdentityDto
import io.rudione.chatone.platform.kick.channel.KickChannel
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal object KickBadgeMapper {

    data class Roles(
        val broadcaster: Boolean = false,
        val moderator: Boolean = false,
        val vip: Boolean = false,
        val subscriber: Boolean = false
    )

    data class Mapped(val badges: List<Badge>, val roles: Roles)

    const val SET_ID = "kick"
    const val ID_PREFIX = "kick-"
    private const val V2_PREFIX = "kick-v2-"
    private const val MAX_BADGES = 12
    private const val MAX_TOOLTIP = 64
    private val TYPE = Regex("[a-z0-9_]{1,32}")
    private val CHANNEL_TYPES = setOf("broadcaster", "moderator", "vip", "founder", "subscriber", "sub_gifter", "og")
    private val SUBSCRIPTION_TYPES = setOf("subscriber", "founder")

    fun map(identity: KickIdentityDto?, channel: KickChannel): Mapped {
        if (identity == null) return Mapped(emptyList(), Roles())
        val badges = ArrayList<Badge>(4)
        identity.badgesV2.asSequence()
            .filter { it.selected }
            .take(MAX_BADGES)
            .sortedBy { it.sortOrder }
            .forEach { badge ->
                val url = KickUrls.image(badge.imageUrl) ?: return@forEach
                val name = badge.name.lowercase().takeIf(TYPE::matches) ?: return@forEach
                val level = badge.metadata?.get("level")?.jsonPrimitive?.contentOrNull?.toIntOrNull()?.coerceAtLeast(0)
                badges += Badge(
                    id = V2_PREFIX + name,
                    version = (level ?: 1).toString(),
                    imageUrl = url,
                    tooltip = if (level != null) "$name $level" else name,
                    setId = SET_ID,
                    isGlobal = true
                )
            }
        var roles = Roles()
        identity.badges.asSequence()
            .take(MAX_BADGES)
            .sortedBy { it.sortOrder }
            .forEach { badge ->
                val type = badge.type.lowercase().takeIf(TYPE::matches) ?: return@forEach
                val count = badge.count.coerceAtLeast(0)
                roles = roles.with(type)
                badges += Badge(
                    id = ID_PREFIX + type,
                    version = count.toString(),
                    imageUrl = if (type == "subscriber") channel.subscriberBadgeFor(count).orEmpty() else "",
                    months = count.takeIf { type in SUBSCRIPTION_TYPES },
                    tooltip = KickText.clean(badge.text, MAX_TOOLTIP).ifEmpty { type },
                    setId = SET_ID,
                    isGlobal = type !in CHANNEL_TYPES
                )
            }
        return Mapped(badges, roles)
    }

    private fun Roles.with(type: String): Roles = when (type) {
        "broadcaster" -> copy(broadcaster = true)
        "moderator" -> copy(moderator = true)
        "vip" -> copy(vip = true)
        "subscriber", "founder" -> copy(subscriber = true)
        else -> this
    }
}
