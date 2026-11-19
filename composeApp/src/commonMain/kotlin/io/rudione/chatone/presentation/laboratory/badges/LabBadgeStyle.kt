package io.rudione.chatone.presentation.laboratory.badges

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.lab_badges_filter_all
import chatone.composeapp.generated.resources.lab_badges_filter_free
import chatone.composeapp.generated.resources.lab_badges_filter_missing
import chatone.composeapp.generated.resources.lab_badges_filter_paid
import chatone.composeapp.generated.resources.lab_badges_filter_soon
import chatone.composeapp.generated.resources.lab_badges_free
import chatone.composeapp.generated.resources.lab_badges_method_bits
import chatone.composeapp.generated.resources.lab_badges_method_clip
import chatone.composeapp.generated.resources.lab_badges_method_event
import chatone.composeapp.generated.resources.lab_badges_method_gift
import chatone.composeapp.generated.resources.lab_badges_method_sub
import chatone.composeapp.generated.resources.lab_badges_method_turbo
import chatone.composeapp.generated.resources.lab_badges_method_watch
import chatone.composeapp.generated.resources.lab_badges_paid
import io.rudione.chatone.domain.laboratory.badges.BadgeCost
import io.rudione.chatone.domain.laboratory.badges.BadgeFilter
import io.rudione.chatone.domain.laboratory.badges.BadgeMethod
import io.rudione.chatone.icons.lucide.CalendarDays
import io.rudione.chatone.icons.lucide.Eye
import io.rudione.chatone.icons.lucide.Gem
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Scissors
import io.rudione.chatone.icons.lucide.Star
import io.rudione.chatone.icons.lucide.Zap
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val LabMint = Color(0xFF63D68F)
internal val LabTeal = Color(0xFF3CC8C8)
internal val LabSky = Color(0xFF59C2FF)
internal val LabGold = Color(0xFFFFC857)
internal val LabAmber = Color(0xFFFF9F43)
internal val LabCoral = Color(0xFFFF7A6B)

internal fun costAccent(cost: BadgeCost): Color = when (cost) {
    BadgeCost.FREE -> LabMint
    BadgeCost.PAID -> LabGold
    BadgeCost.MIXED -> LabTeal
    BadgeCost.UNKNOWN -> LabSky
}

internal fun costPalette(cost: BadgeCost): List<Color> = when (cost) {
    BadgeCost.FREE -> listOf(LabMint, LabTeal, LabSky, LabMint)
    BadgeCost.PAID -> listOf(LabGold, LabAmber, LabCoral, LabGold)
    BadgeCost.MIXED -> listOf(LabGold, LabMint, LabTeal, LabAmber)
    BadgeCost.UNKNOWN -> listOf(LabSky, LabTeal, LabMint, LabSky)
}

internal fun methodIcon(method: BadgeMethod): ImageVector = when (method) {
    BadgeMethod.WATCH -> Lucide.Eye
    BadgeMethod.SUBSCRIBE -> Lucide.Star
    BadgeMethod.GIFT -> Lucide.Gift
    BadgeMethod.CLIP -> Lucide.Scissors
    BadgeMethod.BITS -> Lucide.Gem
    BadgeMethod.EVENT -> Lucide.CalendarDays
    BadgeMethod.TURBO -> Lucide.Zap
}

private fun methodLabel(method: BadgeMethod): StringResource = when (method) {
    BadgeMethod.WATCH -> Res.string.lab_badges_method_watch
    BadgeMethod.SUBSCRIBE -> Res.string.lab_badges_method_sub
    BadgeMethod.GIFT -> Res.string.lab_badges_method_gift
    BadgeMethod.CLIP -> Res.string.lab_badges_method_clip
    BadgeMethod.BITS -> Res.string.lab_badges_method_bits
    BadgeMethod.EVENT -> Res.string.lab_badges_method_event
    BadgeMethod.TURBO -> Res.string.lab_badges_method_turbo
}

@Composable
internal fun methodText(method: BadgeMethod): String = stringResource(methodLabel(method))

@Composable
internal fun costText(cost: BadgeCost): String? = when (cost) {
    BadgeCost.FREE -> stringResource(Res.string.lab_badges_free)
    BadgeCost.PAID -> stringResource(Res.string.lab_badges_paid)
    BadgeCost.MIXED -> stringResource(Res.string.lab_badges_free) + " / " + stringResource(Res.string.lab_badges_paid)
    BadgeCost.UNKNOWN -> null
}

@Composable
internal fun filterText(filter: BadgeFilter): String = stringResource(
    when (filter) {
        BadgeFilter.ALL -> Res.string.lab_badges_filter_all
        BadgeFilter.FREE -> Res.string.lab_badges_filter_free
        BadgeFilter.PAID -> Res.string.lab_badges_filter_paid
        BadgeFilter.ENDING_SOON -> Res.string.lab_badges_filter_soon
        BadgeFilter.MISSING -> Res.string.lab_badges_filter_missing
    }
)
