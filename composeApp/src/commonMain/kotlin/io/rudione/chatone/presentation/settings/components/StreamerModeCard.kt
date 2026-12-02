package io.rudione.chatone.presentation.settings.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.streamer_mode_help
import chatone.composeapp.generated.resources.streamer_mode_switch
import chatone.composeapp.generated.resources.streamer_mode_title
import chatone.composeapp.generated.resources.streamer_status_no_obs
import chatone.composeapp.generated.resources.streamer_status_on_live
import chatone.composeapp.generated.resources.streamer_status_on_obs
import chatone.composeapp.generated.resources.streamer_status_paused_live
import chatone.composeapp.generated.resources.streamer_status_paused_obs
import chatone.composeapp.generated.resources.streamer_status_waiting_live
import chatone.composeapp.generated.resources.streamer_trigger_hint
import chatone.composeapp.generated.resources.streamer_trigger_manual
import chatone.composeapp.generated.resources.streamer_trigger_obs
import chatone.composeapp.generated.resources.streamer_trigger_obs_live
import chatone.composeapp.generated.resources.streamer_trigger_title
import io.rudione.chatone.data.repository.StreamerModeAutomation
import io.rudione.chatone.data.repository.StreamerModeController
import io.rudione.chatone.domain.streamer.StreamerAutomationRules
import io.rudione.chatone.domain.streamer.StreamerModeTrigger
import io.rudione.chatone.domain.streamer.StreamerSignals
import io.rudione.chatone.presentation.components.rows.DropdownRow
import io.rudione.chatone.presentation.components.rows.RowDivider
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import io.rudione.chatone.presentation.components.rows.SwitchRow
import io.rudione.chatone.presentation.components.workspace.WorkspaceSuccess
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val LiveTint = Color(0xFFE91916)
private val WaitingTint = Color(0xFFE5A93A)

private enum class StreamerStatus(val text: StringResource, val tint: StatusTint) {
    NO_OBS(Res.string.streamer_status_no_obs, StatusTint.IDLE),
    WAITING_LIVE(Res.string.streamer_status_waiting_live, StatusTint.WAITING),
    ON_OBS(Res.string.streamer_status_on_obs, StatusTint.ON),
    ON_LIVE(Res.string.streamer_status_on_live, StatusTint.LIVE),
    PAUSED_OBS(Res.string.streamer_status_paused_obs, StatusTint.IDLE),
    PAUSED_LIVE(Res.string.streamer_status_paused_live, StatusTint.IDLE)
}

private enum class StatusTint { IDLE, WAITING, ON, LIVE }

@Composable
internal fun StreamerModeCard(
    controller: StreamerModeController = koinInject(),
    automation: StreamerModeAutomation = koinInject()
) {
    val state by controller.state.collectAsState()
    val signals by automation.signals.collectAsState()
    val trigger = state.options.trigger
    val status = if (automation.isSupported) statusOf(signals, state.enabled) else null

    SettingsGroup(stringResource(Res.string.streamer_mode_title), help = stringResource(Res.string.streamer_mode_help)) {
        SwitchRow(
            title = stringResource(Res.string.streamer_mode_switch),
            checked = state.enabled,
            onCheckedChange = controller::setEnabled
        )
        StatusLine(status)
        if (automation.isSupported) {
            RowDivider()
            val triggers = StreamerModeTrigger.entries
            DropdownRow(
                label = stringResource(Res.string.streamer_trigger_title),
                description = stringResource(Res.string.streamer_trigger_hint),
                options = triggers.map { stringResource(it.labelRes()) },
                selected = triggers.indexOf(trigger),
                onSelected = { index -> controller.setOptions { it.copy(trigger = triggers[index]) } }
            )
        }
    }
}

private fun statusOf(signals: StreamerSignals?, enabled: Boolean): StreamerStatus? {
    val current = signals ?: return null
    if (current.trigger == StreamerModeTrigger.MANUAL) return null
    val live = current.trigger == StreamerModeTrigger.OBS_LIVE
    return when {
        !current.obsRunning -> StreamerStatus.NO_OBS
        StreamerAutomationRules.wanted(current) != true -> StreamerStatus.WAITING_LIVE
        enabled -> if (live) StreamerStatus.ON_LIVE else StreamerStatus.ON_OBS
        else -> if (live) StreamerStatus.PAUSED_LIVE else StreamerStatus.PAUSED_OBS
    }
}

@Composable
private fun StatusLine(status: StreamerStatus?) {
    AnimatedContent(
        targetState = status,
        transitionSpec = {
            (fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 2 }) togetherWith
                (fadeOut(tween(140)) + slideOutVertically(tween(180)) { -it / 2 })
        },
        label = "streamerStatus"
    ) { shown ->
        if (shown == null) {
            Spacer(Modifier.height(0.dp))
            return@AnimatedContent
        }
        val scheme = MaterialTheme.colorScheme
        val tint by animateColorAsState(
            when (shown.tint) {
                StatusTint.IDLE -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
                StatusTint.WAITING -> WaitingTint
                StatusTint.ON -> WorkspaceSuccess
                StatusTint.LIVE -> LiveTint
            },
            tween(200),
            label = "streamerStatusTint"
        )
        Row(
            Modifier.padding(start = SettingsMetrics.rowHorizontal, end = SettingsMetrics.rowHorizontal, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(tint))
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(shown.text),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun StreamerModeTrigger.labelRes(): StringResource = when (this) {
    StreamerModeTrigger.MANUAL -> Res.string.streamer_trigger_manual
    StreamerModeTrigger.OBS_RUNNING -> Res.string.streamer_trigger_obs
    StreamerModeTrigger.OBS_LIVE -> Res.string.streamer_trigger_obs_live
}
