package io.rudione.chatone.presentation.chat.components

import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.kick_badge_bot
import chatone.composeapp.generated.resources.kick_badge_broadcaster
import chatone.composeapp.generated.resources.kick_badge_founder
import chatone.composeapp.generated.resources.kick_badge_moderator
import chatone.composeapp.generated.resources.kick_badge_og
import chatone.composeapp.generated.resources.kick_badge_sidekick
import chatone.composeapp.generated.resources.kick_badge_staff
import chatone.composeapp.generated.resources.kick_badge_sub_gifter
import chatone.composeapp.generated.resources.kick_badge_subscriber
import chatone.composeapp.generated.resources.kick_badge_verified
import chatone.composeapp.generated.resources.kick_badge_vip
import org.jetbrains.compose.resources.DrawableResource

internal fun platformBadgeArt(badgeId: String): DrawableResource? = when (badgeId) {
    "kick-broadcaster" -> Res.drawable.kick_badge_broadcaster
    "kick-moderator" -> Res.drawable.kick_badge_moderator
    "kick-vip" -> Res.drawable.kick_badge_vip
    "kick-og" -> Res.drawable.kick_badge_og
    "kick-founder" -> Res.drawable.kick_badge_founder
    "kick-verified" -> Res.drawable.kick_badge_verified
    "kick-staff" -> Res.drawable.kick_badge_staff
    "kick-sub_gifter" -> Res.drawable.kick_badge_sub_gifter
    "kick-subscriber" -> Res.drawable.kick_badge_subscriber
    "kick-bot" -> Res.drawable.kick_badge_bot
    "kick-sidekick" -> Res.drawable.kick_badge_sidekick
    else -> null
}
