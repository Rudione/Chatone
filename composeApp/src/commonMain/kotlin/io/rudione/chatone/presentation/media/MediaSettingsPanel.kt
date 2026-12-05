package io.rudione.chatone.presentation.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.media_download
import chatone.composeapp.generated.resources.media_download_hint
import chatone.composeapp.generated.resources.media_loop
import chatone.composeapp.generated.resources.media_quality
import chatone.composeapp.generated.resources.media_speed
import chatone.composeapp.generated.resources.player_ambient_light
import chatone.composeapp.generated.resources.player_ambient_light_hint
import chatone.composeapp.generated.resources.player_audio_only
import chatone.composeapp.generated.resources.player_landscape_chat
import chatone.composeapp.generated.resources.player_quality_auto
import chatone.composeapp.generated.resources.player_settings
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind
import io.rudione.chatone.domain.media.MediaSource
import io.rudione.chatone.domain.stream.LandscapeChatMode
import io.rudione.chatone.icons.lucide.ChevronRight
import io.rudione.chatone.icons.lucide.Download
import io.rudione.chatone.icons.lucide.Headphones
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Repeat
import io.rudione.chatone.icons.lucide.Sparkles
import io.rudione.chatone.presentation.components.ChatoneChip
import io.rudione.chatone.presentation.components.expressive.PillSegmented
import io.rudione.chatone.presentation.stream.SettingsDivider
import io.rudione.chatone.presentation.stream.SettingsRowIcon
import io.rudione.chatone.presentation.stream.ToggleRow
import io.rudione.chatone.presentation.stream.chatModeLabel
import org.jetbrains.compose.resources.stringResource

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

@Composable
internal fun MediaSettingsPanel(
    state: MediaViewerState,
    landscape: Boolean,
    onEvent: (MediaViewerEvent) -> Unit,
    onDownload: () -> Unit,
    header: (@Composable () -> Unit)? = null
) {
    val details = state.details
    MediaPanel(
        visible = state.settingsVisible && details != null,
        landscape = landscape,
        title = stringResource(Res.string.player_settings),
        onDismiss = { onEvent(MediaViewerEvent.SetSettingsVisible(false)) }
    ) {
        if (details != null) {
            header?.invoke()
            SettingsContent(state, details, onEvent, onDownload)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsContent(
    state: MediaViewerState,
    details: MediaDetails,
    onEvent: (MediaViewerEvent) -> Unit,
    onDownload: () -> Unit
) {
    if (details.sources.size > 1) {
        PanelSectionTitle(stringResource(Res.string.media_quality))
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            details.sources.forEachIndexed { index, source ->
                ChatoneChip(
                    label = sourceLabel(source),
                    onClick = { onEvent(MediaViewerEvent.SelectSource(index)) },
                    selected = index == state.sourceIndex,
                    leadingIcon = if (source.audioOnly) Lucide.Headphones else null,
                    height = 36.dp
                )
            }
        }
    }
    PanelSectionTitle(stringResource(Res.string.media_speed))
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SPEEDS.forEach { speed ->
            ChatoneChip(formatSpeed(speed), { onEvent(MediaViewerEvent.SetSpeed(speed)) }, selected = state.speed == speed, height = 36.dp)
        }
    }
    if (details.replayVideoId != null) {
        PanelSectionTitle(stringResource(Res.string.player_landscape_chat))
        PillSegmented(
            options = LandscapeChatMode.entries.map { it to chatModeLabel(it) },
            selected = state.chatMode,
            onSelect = { onEvent(MediaViewerEvent.SetChatMode(it)) },
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
    SettingsDivider()
    if (details.kind == MediaKind.CLIP) {
        ToggleRow(Lucide.Repeat, stringResource(Res.string.media_loop), null, state.looping) { onEvent(MediaViewerEvent.ToggleLooping) }
    }
    ToggleRow(Lucide.Sparkles, stringResource(Res.string.player_ambient_light), stringResource(Res.string.player_ambient_light_hint), state.ambientLight) {
        onEvent(MediaViewerEvent.SetAmbientLight(it))
    }
    if (state.canDownload) {
        SettingsDivider()
        DownloadRow(onDownload)
    }
}

@Composable
private fun DownloadRow(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsRowIcon(Lucide.Download)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.media_download), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                stringResource(Res.string.media_download_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Lucide.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun sourceLabel(source: MediaSource): String = when {
    source.audioOnly -> stringResource(Res.string.player_audio_only)
    source.label.isBlank() -> stringResource(Res.string.player_quality_auto)
    else -> source.label
}

internal fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}×" else "${speed}×"
