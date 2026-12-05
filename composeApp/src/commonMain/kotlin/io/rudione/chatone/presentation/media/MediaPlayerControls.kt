package io.rudione.chatone.presentation.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.media_back_10
import chatone.composeapp.generated.resources.media_boost
import chatone.composeapp.generated.resources.media_close
import chatone.composeapp.generated.resources.media_exit_fullscreen
import chatone.composeapp.generated.resources.media_forward_10
import chatone.composeapp.generated.resources.media_fullscreen
import chatone.composeapp.generated.resources.media_mute
import chatone.composeapp.generated.resources.media_pause
import chatone.composeapp.generated.resources.media_play
import chatone.composeapp.generated.resources.media_unmute
import chatone.composeapp.generated.resources.media_volume
import chatone.composeapp.generated.resources.player_settings
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Pause
import io.rudione.chatone.icons.lucide.Play
import io.rudione.chatone.icons.lucide.RotateCcw
import io.rudione.chatone.icons.lucide.Volume2
import io.rudione.chatone.icons.lucide.VolumeX
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.icons.material.Icons
import io.rudione.chatone.icons.material.rounded.Fullscreen
import io.rudione.chatone.icons.material.rounded.FullscreenExit
import io.rudione.chatone.icons.material.rounded.Settings
import io.rudione.chatone.presentation.components.ChatoneSlider
import io.rudione.chatone.presentation.components.expressive.GlassIconButton
import io.rudione.chatone.presentation.components.expressive.expressiveGlass
import io.rudione.chatone.presentation.profile.formatDuration
import org.jetbrains.compose.resources.stringResource

@Immutable
class MediaFrameActions(
    val onClose: () -> Unit,
    val onTogglePlay: () -> Unit,
    val onSeekBy: (seconds: Int) -> Unit,
    val onToggleMute: () -> Unit,
    val onVolume: (Float) -> Unit,
    val onOpenSettings: () -> Unit,
    val onToggleFullscreen: (() -> Unit)?,
    val onDoubleTap: (() -> Unit)?,
    val onBoost: (Boolean) -> Unit
)

@Composable
internal fun MediaControls(
    clock: PlaybackClock,
    playing: Boolean,
    loading: Boolean,
    volume: MediaVolume,
    title: String?,
    fullscreen: Boolean,
    scrubbing: Float?,
    actions: MediaFrameActions,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onInteract: () -> Unit
) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.5f),
                0.3f to Color.Transparent,
                0.62f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.66f)
            )
        )
    ) {
        TopBar(title, actions, onInteract)
        if (!loading) {
            CenterButtons(playing, actions, onInteract, Modifier.align(Alignment.Center))
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (fullscreen) 12.dp else 6.dp)
        ) {
            ChatoneSlider(
                value = scrubbing ?: clock.fraction,
                onValueChange = onScrub,
                onValueChangeFinished = onScrubFinished,
                enabled = clock.durationMs > 0L,
                knobSize = 14.dp,
                inactive = OnVideoTrack,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PlaybackTime(clock, scrubbing, Modifier.weight(1f))
                VolumeControls(volume, actions, onInteract)
                actions.onToggleFullscreen?.let { toggle ->
                    PlainIconButton(
                        icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        description = stringResource(if (fullscreen) Res.string.media_exit_fullscreen else Res.string.media_fullscreen),
                        onClick = {
                            toggle()
                            onInteract()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.TopBar(title: String?, actions: MediaFrameActions, onInteract: () -> Unit) {
    Row(
        Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassIconButton(
            Lucide.X,
            stringResource(Res.string.media_close),
            actions.onClose,
            Modifier.expressiveGlass(CircleShape, elevation = 2.dp),
            size = 40.dp
        )
        Text(
            title.orEmpty(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        GlassIconButton(
            Icons.Rounded.Settings,
            stringResource(Res.string.player_settings),
            {
                actions.onOpenSettings()
                onInteract()
            },
            Modifier.expressiveGlass(CircleShape, elevation = 2.dp),
            size = 40.dp
        )
    }
}

@Composable
private fun CenterButtons(playing: Boolean, actions: MediaFrameActions, onInteract: () -> Unit, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        SkipButton(forward = false) {
            actions.onSeekBy(-SKIP_SECONDS)
            onInteract()
        }
        GlassIconButton(
            icon = if (playing) Lucide.Pause else Lucide.Play,
            contentDescription = stringResource(if (playing) Res.string.media_pause else Res.string.media_play),
            onClick = {
                actions.onTogglePlay()
                onInteract()
            },
            modifier = Modifier.expressiveGlass(CircleShape, elevation = 4.dp),
            size = 60.dp
        )
        SkipButton(forward = true) {
            actions.onSeekBy(SKIP_SECONDS)
            onInteract()
        }
    }
}

@Composable
private fun SkipButton(forward: Boolean, onClick: () -> Unit) {
    val description = stringResource(if (forward) Res.string.media_forward_10 else Res.string.media_back_10)
    Box(
        Modifier.size(46.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Lucide.RotateCcw,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(30.dp).graphicsLayer { if (forward) scaleX = -1f }
        )
        Text(SKIP_SECONDS.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VolumeControls(volume: MediaVolume, actions: MediaFrameActions, onInteract: () -> Unit) {
    PlainIconButton(
        icon = if (volume.muted) Lucide.VolumeX else Lucide.Volume2,
        description = stringResource(if (volume.muted) Res.string.media_unmute else Res.string.media_mute),
        onClick = {
            actions.onToggleMute()
            onInteract()
        }
    )
    val volumeLabel = stringResource(Res.string.media_volume)
    ChatoneSlider(
        value = if (volume.muted) 0f else volume.level,
        onValueChange = {
            actions.onVolume(it)
            onInteract()
        },
        trackHeight = 3.dp,
        knobSize = 11.dp,
        inactive = OnVideoTrack,
        modifier = Modifier.width(VOLUME_SLIDER_WIDTH).semantics { contentDescription = volumeLabel }
    )
    Spacer(Modifier.width(4.dp))
}

@Composable
private fun PlainIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PlaybackTime(clock: PlaybackClock, scrubbing: Float?, modifier: Modifier = Modifier) {
    val shown = scrubbing?.let { (it * clock.durationMs).toLong() } ?: clock.positionMs
    Text(
        "${formatDuration((shown / 1000).toInt())} / ${formatDuration((clock.durationMs / 1000).toInt())}",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        modifier = modifier
    )
}

@Composable
internal fun PlaybackProgressLine(clock: PlaybackClock, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Spacer(
        modifier.drawBehind {
            drawRect(OnVideoTrack)
            val fraction = clock.fraction
            if (fraction > 0f) drawRect(accent, size = Size(size.width * fraction, size.height))
        }
    )
}

@Composable
internal fun BoostBadge(modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("2×", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(Res.string.media_boost), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

internal const val SKIP_SECONDS = 10
private val OnVideoTrack = Color.White.copy(alpha = 0.28f)
private val VOLUME_SLIDER_WIDTH = 84.dp
