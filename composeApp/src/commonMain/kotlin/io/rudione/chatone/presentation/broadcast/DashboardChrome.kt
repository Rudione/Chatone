package io.rudione.chatone.presentation.broadcast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.browse_viewers
import chatone.composeapp.generated.resources.stream_dashboard_changed
import chatone.composeapp.generated.resources.stream_dashboard_denied_owner
import chatone.composeapp.generated.resources.stream_dashboard_denied_owner_hint
import chatone.composeapp.generated.resources.stream_dashboard_denied_scope
import chatone.composeapp.generated.resources.stream_dashboard_denied_scope_hint
import chatone.composeapp.generated.resources.stream_dashboard_denied_signed_out
import chatone.composeapp.generated.resources.stream_dashboard_failed
import chatone.composeapp.generated.resources.stream_dashboard_failed_hint
import chatone.composeapp.generated.resources.stream_dashboard_live
import chatone.composeapp.generated.resources.stream_dashboard_offline
import chatone.composeapp.generated.resources.stream_dashboard_title
import chatone.composeapp.generated.resources.try_again
import chatone.composeapp.generated.resources.ui_close
import chatone.composeapp.generated.resources.unit_hour_short
import chatone.composeapp.generated.resources.unit_minute_short
import io.rudione.chatone.domain.broadcast.BroadcastDenial
import io.rudione.chatone.domain.broadcast.BroadcastLive
import io.rudione.chatone.icons.lucide.Lock
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.RadioTower
import io.rudione.chatone.icons.lucide.TriangleAlert
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.expressive.ScallopBadge
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.components.workspace.SkeletonBlock
import io.rudione.chatone.util.format.groupedNumber
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

internal val DashboardLiveRed = Color(0xFFE91916)
private const val UPTIME_TICK_MS = 30_000L

@Composable
internal fun DashboardHeader(channelLogin: String, live: BroadcastLive?, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ScallopBadge(icon = Lucide.RadioTower, size = 40.dp, animated = false, pulseKey = live != null)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.stream_dashboard_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "#$channelLogin",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                LiveStatePill(live)
            }
        }
        ChatoneIconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
            Icon(Lucide.X, stringResource(Res.string.ui_close), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LiveStatePill(live: BroadcastLive?) {
    AnimatedContent(
        targetState = live != null,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 }) togetherWith
                (fadeOut(tween(140)) + slideOutVertically(tween(180)) { -it / 2 })
        },
        label = "dashboardLive"
    ) { isLive ->
        val tint = if (isLive) DashboardLiveRed else MaterialTheme.colorScheme.onSurfaceVariant
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(tint.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(tint))
            Text(
                if (isLive && live != null) liveLine(live) else stringResource(Res.string.stream_dashboard_offline),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isLive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun liveLine(live: BroadcastLive): String {
    val startedAt = live.startedAtMs
    val now by produceState(Clock.System.now().toEpochMilliseconds(), startedAt) {
        while (startedAt != null) {
            delay(UPTIME_TICK_MS)
            value = Clock.System.now().toEpochMilliseconds()
        }
    }
    val hourUnit = stringResource(Res.string.unit_hour_short)
    val minuteUnit = stringResource(Res.string.unit_minute_short)
    val uptime = startedAt?.let { start ->
        val minutes = ((now - start) / 60_000L).coerceAtLeast(0)
        val hours = minutes / 60
        if (hours > 0) "$hours $hourUnit ${minutes % 60} $minuteUnit" else "$minutes $minuteUnit"
    }
    val viewers = pluralStringResource(Res.plurals.browse_viewers, live.viewers, groupedNumber(live.viewers.toLong()))
    val status = stringResource(Res.string.stream_dashboard_live)
    return listOfNotNull(status, uptime, viewers).joinToString(" · ")
}

@Composable
internal fun ChangedMark(changed: Boolean) {
    AnimatedVisibility(
        visible = changed,
        enter = scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(120)),
        exit = scaleOut(tween(140)) + fadeOut(tween(120))
    ) {
        Text(
            stringResource(Res.string.stream_dashboard_changed),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun DashboardDenied(reason: BroadcastDenial?) {
    val (title, hint) = when (reason) {
        BroadcastDenial.MISSING_SCOPE -> Res.string.stream_dashboard_denied_scope to Res.string.stream_dashboard_denied_scope_hint
        BroadcastDenial.SIGNED_OUT -> Res.string.stream_dashboard_denied_signed_out to null
        BroadcastDenial.NOT_OWNER, null -> Res.string.stream_dashboard_denied_owner to Res.string.stream_dashboard_denied_owner_hint
    }
    EmptyState(icon = Lucide.Lock, title = stringResource(title), hint = hint?.let { stringResource(it) })
}

@Composable
internal fun DashboardFailed(onRetry: () -> Unit) {
    EmptyState(
        icon = Lucide.TriangleAlert,
        title = stringResource(Res.string.stream_dashboard_failed),
        hint = stringResource(Res.string.stream_dashboard_failed_hint),
        action = stringResource(Res.string.try_again) to onRetry
    )
}

@Composable
internal fun DashboardSkeletonColumn(modifier: Modifier, cards: Int) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(cards) { index ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SkeletonBlock(width = 90.dp, height = 12.dp)
                SkeletonBlock(width = 240.dp, height = if (index == 0) 56.dp else 36.dp)
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
