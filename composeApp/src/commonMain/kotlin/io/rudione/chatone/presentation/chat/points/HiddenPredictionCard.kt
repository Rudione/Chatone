package io.rudione.chatone.presentation.chat.points

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.event_prediction_canceled
import chatone.composeapp.generated.resources.event_prediction_locked
import chatone.composeapp.generated.resources.event_prediction_open
import chatone.composeapp.generated.resources.event_prediction_resolved
import chatone.composeapp.generated.resources.points_prediction_pool
import chatone.composeapp.generated.resources.points_prediction_show
import io.rudione.chatone.data.remote.dto.PredictionData
import io.rudione.chatone.icons.lucide.ChartNoAxesColumn
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.chat.components.OutcomeSplitBar
import io.rudione.chatone.presentation.chat.components.eventDeadline
import io.rudione.chatone.util.format.groupedNumber
import io.rudione.chatone.util.icons.TwitchPointsIcon
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private val PredictionBlue = Color(0xFF387AFF)
private val CardShape = RoundedCornerShape(12.dp)

@Composable
internal fun HiddenPredictionCard(prediction: PredictionData, onShow: () -> Unit) {
    val total = prediction.outcomes.sumOf { it.channelPoints }.toLong()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.points_prediction_show), onClick = onShow)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(PredictionBlue),
            contentAlignment = Alignment.Center
        ) {
            Icon(Lucide.ChartNoAxesColumn, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                prediction.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                predictionStatusText(prediction),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(TwitchPointsIcon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(13.dp))
                Text(
                    groupedNumber(total),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                stringResource(Res.string.points_prediction_pool),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutcomeSplitBar(prediction, Modifier.width(64.dp), height = 4.dp)
        }
    }
}

@Composable
private fun predictionStatusText(prediction: PredictionData): String {
    val deadline = eventDeadline(prediction.createdAt, prediction.predictionWindow)
    val expired = deadline != null && deadline <= Clock.System.now().toEpochMilliseconds()
    return when {
        prediction.status == "RESOLVED" -> stringResource(Res.string.event_prediction_resolved)
        prediction.status == "CANCELED" -> stringResource(Res.string.event_prediction_canceled)
        prediction.status == "LOCKED" || expired -> stringResource(Res.string.event_prediction_locked)
        else -> stringResource(Res.string.event_prediction_open)
    }
}
