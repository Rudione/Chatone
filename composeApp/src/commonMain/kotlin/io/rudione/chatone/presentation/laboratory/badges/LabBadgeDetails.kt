package io.rudione.chatone.presentation.laboratory.badges

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_ends_in
import chatone.composeapp.generated.resources.lab_badges_category
import chatone.composeapp.generated.resources.lab_badges_collectors
import chatone.composeapp.generated.resources.lab_badges_how
import chatone.composeapp.generated.resources.lab_badges_original
import chatone.composeapp.generated.resources.lab_badges_until
import chatone.composeapp.generated.resources.lab_badges_watch_minutes
import io.rudione.chatone.domain.laboratory.badges.AvailableBadge
import io.rudione.chatone.domain.laboratory.badges.BadgeCatalog
import io.rudione.chatone.domain.laboratory.badges.BadgeMethod
import io.rudione.chatone.icons.lucide.Compass
import io.rudione.chatone.icons.lucide.Timer
import io.rudione.chatone.icons.lucide.Users
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.text.shortDateTime
import io.rudione.chatone.presentation.text.timeLeftLabel
import io.rudione.chatone.util.format.groupedNumber
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LabBadgeDetails(badge: AvailableBadge, nowMs: Long, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.2f), thickness = 0.5.dp)
        Text(
            stringResource(Res.string.lab_badges_how),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
        badge.methods.forEach { method ->
            val minutes = badge.watchMinutes?.takeIf { method == BadgeMethod.WATCH }
            DetailLine(
                methodIcon(method),
                if (minutes != null) stringResource(Res.string.lab_badges_watch_minutes, minutes) else methodText(method)
            )
        }
        badge.categoryName?.let { DetailLine(Lucide.Compass, stringResource(Res.string.lab_badges_category, it)) }
        badge.endsAtMs?.let { ends ->
            val left = timeLeftLabel(ends, nowMs)
            val until = stringResource(Res.string.lab_badges_until, shortDateTime(ends))
            DetailLine(
                Lucide.Timer,
                if (left != null) until + " · " + stringResource(Res.string.drops_ends_in, left) else until,
                tint = if (BadgeCatalog.endingSoon(badge, nowMs)) LabAmber else null
            )
        }
        badge.collectors?.takeIf { it > 0 }?.let {
            DetailLine(Lucide.Users, stringResource(Res.string.lab_badges_collectors, groupedNumber(it)))
        }
        if (badge.description.isNotBlank()) {
            Text(
                stringResource(Res.string.lab_badges_original),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(badge.description, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailLine(icon: ImageVector, text: String, tint: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(14.dp), tint = tint ?: scheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodySmall, color = tint ?: scheme.onSurface)
    }
}
