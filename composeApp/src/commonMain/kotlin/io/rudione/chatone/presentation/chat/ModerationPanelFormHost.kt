package io.rudione.chatone.presentation.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.mod_panel_cancel_prediction
import chatone.composeapp.generated.resources.panel_color
import chatone.composeapp.generated.resources.poll_cancel
import chatone.composeapp.generated.resources.poll_cancel_confirm
import chatone.composeapp.generated.resources.poll_choices_label
import chatone.composeapp.generated.resources.poll_duration_label
import chatone.composeapp.generated.resources.poll_end
import chatone.composeapp.generated.resources.poll_end_confirm
import chatone.composeapp.generated.resources.poll_start
import chatone.composeapp.generated.resources.prediction_cancel_confirmation
import chatone.composeapp.generated.resources.prediction_complete_confirm
import chatone.composeapp.generated.resources.prediction_complete_confirm_outcome
import chatone.composeapp.generated.resources.prediction_lock
import chatone.composeapp.generated.resources.prediction_outcomes_label
import chatone.composeapp.generated.resources.prediction_resolve_complete
import chatone.composeapp.generated.resources.prediction_start
import chatone.composeapp.generated.resources.prediction_window_label
import chatone.composeapp.generated.resources.prediction_winner
import chatone.composeapp.generated.resources.raid_channel_placeholder
import chatone.composeapp.generated.resources.ui_announcement_message
import chatone.composeapp.generated.resources.ui_channel_to_shoutout
import chatone.composeapp.generated.resources.ui_message_to_pin_via_pin
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Rocket
import io.rudione.chatone.presentation.components.ConfirmRequest
import io.rudione.chatone.presentation.components.workspace.ToolInputRow
import org.jetbrains.compose.resources.stringResource

internal enum class ModForm { PIN, SHOUTOUT, ANNOUNCE, RAID, POLL, PREDICTION, POINTS }

@Composable
internal fun ModFormHost(
    form: ModForm?,
    canRaid: Boolean,
    onDone: () -> Unit,
    onSendPinMessage: (String) -> Unit,
    onShoutout: (String) -> Unit,
    onSendAnnouncement: (String, String) -> Unit,
    onStartRaid: (String) -> Unit,
    onSendRawCommand: (String) -> Unit,
    confirm: (ConfirmRequest) -> Unit,
    accessToken: String,
    channelId: String,
    isBroadcaster: Boolean
) {
    var pinText by remember { mutableStateOf("") }
    var shoutoutTarget by remember { mutableStateOf("") }
    var announcementText by remember { mutableStateOf("") }
    var announcementColor by remember { mutableStateOf("primary") }
    var raidTarget by remember { mutableStateOf("") }
    var pollTitle by remember { mutableStateOf("") }
    var pollChoicesText by remember { mutableStateOf("") }
    var pollDurationSec by remember { mutableStateOf("60") }
    var predictionTitle by remember { mutableStateOf("") }
    var predictionOutcomesText by remember { mutableStateOf("") }
    var predictionWindowSec by remember { mutableStateOf("120") }

    val pollEndLabel = stringResource(Res.string.poll_end)
    val pollEndText = stringResource(Res.string.poll_end_confirm)
    val pollCancelLabel = stringResource(Res.string.poll_cancel)
    val pollCancelText = stringResource(Res.string.poll_cancel_confirm)
    val completeLabel = stringResource(Res.string.prediction_resolve_complete)
    val winnerOneLabel = stringResource(Res.string.prediction_winner, "1")
    val winnerTwoLabel = stringResource(Res.string.prediction_winner, "2")
    val winnerOneText = stringResource(Res.string.prediction_complete_confirm, stringResource(Res.string.prediction_complete_confirm_outcome, "1"))
    val winnerTwoText = stringResource(Res.string.prediction_complete_confirm, stringResource(Res.string.prediction_complete_confirm_outcome, "2"))
    val predictionCancelLabel = stringResource(Res.string.mod_panel_cancel_prediction)
    val predictionCancelText = stringResource(Res.string.prediction_cancel_confirmation)

    FormSlot(form == ModForm.PIN) {
        ToolInputRow(
            value = pinText,
            onValueChange = { pinText = it },
            placeholder = stringResource(Res.string.ui_message_to_pin_via_pin),
            sendColor = MaterialTheme.colorScheme.primary,
            onSend = {
                if (pinText.isNotBlank()) {
                    onSendPinMessage(pinText.trim())
                    pinText = ""
                    onDone()
                }
            }
        )
    }
    FormSlot(form == ModForm.SHOUTOUT) {
        ToolInputRow(
            value = shoutoutTarget,
            onValueChange = { shoutoutTarget = it },
            placeholder = stringResource(Res.string.ui_channel_to_shoutout),
            sendColor = MaterialTheme.colorScheme.tertiary,
            onSend = {
                if (shoutoutTarget.isNotBlank()) {
                    onShoutout(shoutoutTarget.trim().removePrefix("@"))
                    shoutoutTarget = ""
                    onDone()
                }
            }
        )
    }
    FormSlot(form == ModForm.ANNOUNCE) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.panel_color),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                announcementColors().forEach { (name, color) ->
                    val chosen = announcementColor == name
                    Box(
                        Modifier
                            .size(if (chosen) 22.dp else 18.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = if (chosen) 1f else 0.35f))
                            .then(if (chosen) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape) else Modifier)
                            .clickable { announcementColor = name }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            ToolInputRow(
                value = announcementText,
                onValueChange = { announcementText = it },
                placeholder = stringResource(Res.string.ui_announcement_message),
                sendColor = MaterialTheme.colorScheme.primary,
                onSend = {
                    if (announcementText.isNotBlank()) {
                        onSendAnnouncement(announcementText, announcementColor)
                        announcementText = ""
                        onDone()
                    }
                },
                maxLines = 3,
                outerPadding = false
            )
        }
    }
    FormSlot(form == ModForm.RAID && canRaid) {
        ToolInputRow(
            value = raidTarget,
            onValueChange = { raidTarget = it },
            placeholder = stringResource(Res.string.raid_channel_placeholder),
            sendColor = MaterialTheme.colorScheme.secondary,
            sendIcon = Lucide.Rocket,
            onSend = {
                if (raidTarget.isNotBlank()) {
                    onStartRaid(raidTarget.trim().removePrefix("@"))
                    raidTarget = ""
                    onDone()
                }
            }
        )
    }
    FormSlot(form == ModForm.POLL) {
        Column {
            PollPredictionForm(
                title = pollTitle,
                onTitleChange = { pollTitle = it },
                duration = pollDurationSec,
                onDurationChange = { pollDurationSec = it.filter(Char::isDigit).take(4) },
                durationLabel = stringResource(Res.string.poll_duration_label),
                options = pollChoicesText,
                onOptionsChange = { pollChoicesText = it },
                optionsLabel = stringResource(Res.string.poll_choices_label),
                submitLabel = stringResource(Res.string.poll_start),
                submitColor = MaterialTheme.colorScheme.secondary,
                onSubmit = {
                    val duration = pollDurationSec.toIntOrNull()?.coerceIn(15, 1800) ?: 60
                    val choices = pollChoicesText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(5)
                    if (pollTitle.isNotBlank() && choices.size >= 2) {
                        onSendRawCommand("/poll $duration ${pollTitle.trim()} | ${choices.joinToString(" | ")}")
                        pollTitle = ""
                        pollChoicesText = ""
                        onDone()
                    }
                }
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { confirm(ConfirmRequest(pollEndLabel, pollEndText, pollEndLabel, destructive = false) { onSendRawCommand("/endpoll") }) }) {
                    Text(pollEndLabel, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { confirm(ConfirmRequest(pollCancelLabel, pollCancelText, pollCancelLabel) { onSendRawCommand("/cancelpoll") }) }) {
                    Text(pollCancelLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    FormSlot(form == ModForm.PREDICTION) {
        Column {
            PollPredictionForm(
                title = predictionTitle,
                onTitleChange = { predictionTitle = it },
                duration = predictionWindowSec,
                onDurationChange = { predictionWindowSec = it.filter(Char::isDigit).take(4) },
                durationLabel = stringResource(Res.string.prediction_window_label),
                options = predictionOutcomesText,
                onOptionsChange = { predictionOutcomesText = it },
                optionsLabel = stringResource(Res.string.prediction_outcomes_label),
                submitLabel = stringResource(Res.string.prediction_start),
                submitColor = MaterialTheme.colorScheme.tertiary,
                onSubmit = {
                    val window = predictionWindowSec.toIntOrNull()?.coerceIn(30, 1800) ?: 120
                    val outcomes = predictionOutcomesText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(10)
                    if (predictionTitle.isNotBlank() && outcomes.size >= 2) {
                        onSendRawCommand("/prediction $window ${predictionTitle.trim()} | ${outcomes.joinToString(" | ")}")
                        predictionTitle = ""
                        predictionOutcomesText = ""
                        onDone()
                    }
                }
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onSendRawCommand("/lockprediction") }) {
                    Text(stringResource(Res.string.prediction_lock), style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { confirm(ConfirmRequest(winnerOneLabel, winnerOneText, completeLabel, destructive = false) { onSendRawCommand("/completeprediction 1") }) }) {
                    Text(winnerOneLabel, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { confirm(ConfirmRequest(winnerTwoLabel, winnerTwoText, completeLabel, destructive = false) { onSendRawCommand("/completeprediction 2") }) }) {
                    Text(winnerTwoLabel, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { confirm(ConfirmRequest(predictionCancelLabel, predictionCancelText, predictionCancelLabel) { onSendRawCommand("/cancelprediction") }) }) {
                    Text(predictionCancelLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    FormSlot(form == ModForm.POINTS) {
        ChannelPointsSection(accessToken = accessToken, channelId = channelId, isBroadcaster = isBroadcaster)
    }
}

@Composable
private fun FormSlot(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
    ) { content() }
}

@Composable
private fun announcementColors(): List<Pair<String, Color>> = listOf(
    "primary" to MaterialTheme.colorScheme.primary,
    "blue" to Color(0xFF4A90D9),
    "green" to Color(0xFF4CAF50),
    "orange" to Color(0xFFFF9800),
    "purple" to Color(0xFF9C27B0)
)
