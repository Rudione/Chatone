package io.rudione.chatone.presentation.chat.components


import io.rudione.chatone.domain.platform.PlatformFeature
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.presentation.components.connectionStatusResource
import io.rudione.chatone.presentation.components.ChatConnectionIndicator
import io.rudione.chatone.data.remote.TwitchIrcClient
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_offline
import chatone.composeapp.generated.resources.screen_chat_menu_copy_link
import chatone.composeapp.generated.resources.screen_chat_menu_popout_chat
import chatone.composeapp.generated.resources.stream_open_in_browser
import chatone.composeapp.generated.resources.stream_player_quality
import chatone.composeapp.generated.resources.stream_tooltip_hint
import chatone.composeapp.generated.resources.unit_hour_short
import chatone.composeapp.generated.resources.unit_minute_short
import org.jetbrains.compose.resources.stringResource
import io.rudione.chatone.presentation.profile.PageNavigator
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import io.rudione.chatone.util.platform.setText
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.rudione.chatone.data.remote.dto.ChannelData
import io.rudione.chatone.data.repository.StreamerModeController
import io.rudione.chatone.presentation.components.onSecondaryClick
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.presentation.stream.LocalStreamPlayerHost
import io.rudione.chatone.presentation.stream.StreamOpenQuality
import io.rudione.chatone.presentation.stream.StreamPlayerEvent
import io.rudione.chatone.presentation.stream.rememberStreamHeaderHint
import io.rudione.chatone.presentation.stream.rememberStreamLauncher
import io.rudione.chatone.presentation.stream.streamLatencyText
import io.rudione.chatone.presentation.theme.ChatoneTheme
import io.rudione.chatone.util.platform.DeviceFormFactor
import io.rudione.chatone.util.platform.currentFormFactor
import kotlin.time.Clock
import org.koin.compose.koinInject
import io.rudione.chatone.presentation.channelmenu.ChannelMenuItem
import io.rudione.chatone.presentation.channelmenu.ChannelMenuModel
import io.rudione.chatone.presentation.channelmenu.ChannelOptionsMenu
import io.rudione.chatone.icons.lucide.Globe
import io.rudione.chatone.icons.lucide.Link
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessagesSquare
import io.rudione.chatone.icons.lucide.Play
import kotlin.time.Instant

internal fun formatStreamUptime(
    startedAt: String,
    hourUnit: String,
    minuteUnit: String
): String {
    return try {
        val start = Instant.parse(startedAt)
        val elapsed = Clock.System.now() - start
        val h = elapsed.inWholeHours
        val m = elapsed.inWholeMinutes % 60
        if (h > 0) "${h}$hourUnit ${m}$minuteUnit" else "${m}$minuteUnit"
    } catch (_: Exception) {
        ""
    }
}

private val LiveRed = Color(0xFFE91916)

@Composable
internal fun ChannelHeaderBlock(
    channelLogin: String,
    channelDisplayName: String,
    liveStream: ChannelData?,
    connectionState: TwitchIrcClient.ConnectionState,
    onReconnect: () -> Unit,
    channelMenu: ChannelMenuModel,
    singleLine: Boolean = false,
    compactLatency: Boolean = false
) {
    var showStreamMenu by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val isLive = liveStream != null
    val phoneStyle = remember { currentFormFactor() == DeviceFormFactor.PHONE }
    val playerHost = LocalStreamPlayerHost.current
    val streamLauncher = rememberStreamLauncher()
    val streamHint = if (phoneStyle) rememberStreamHeaderHint(channelLogin) else null
    val shownLive = isLive || streamHint?.playerShowsLive == true
    val watching = streamHint?.watched == true

    val profiles: PageNavigator = koinInject()
    val registry: PlatformRegistry = koinInject()
    val twitchChannel = remember(channelLogin) { ChannelRef.isTwitchKey(channelLogin) }
    val playable = remember(channelLogin) {
        twitchChannel || registry.descriptorOf(ChannelRef.platformOfKey(channelLogin))?.supports(PlatformFeature.STREAM_PLAYBACK) == true
    }
    val channelUrl = remember(channelLogin) {
        if (twitchChannel) "https://twitch.tv/$channelLogin" else ChannelRef.fromKey(channelLogin)?.let(registry::linkOf)
    }
    val opensProfile = twitchChannel && phoneStyle && profiles.isSupported
    val headerClickable = opensProfile || (playable && isLive && !watching)
    val headerInteraction = remember { MutableInteractionSource() }
    val headerHovered by headerInteraction.collectIsHoveredAsState()
    val headerPressed by headerInteraction.collectIsPressedAsState()
    val headerFill by animateColorAsState(
        MaterialTheme.colorScheme.onSurface.copy(
            alpha = when {
                !headerClickable -> 0f
                headerPressed -> 0.12f
                headerHovered -> 0.06f
                else -> 0f
            }
        ),
        tween(140),
        label = "headerFill"
    )
    val headerCore: @Composable () -> Unit = {
        val headerModifier = Modifier
            .tactilePress(headerInteraction, pressedScale = if (headerClickable) 0.96f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .drawBehind { if (headerFill.alpha > 0f) drawRect(headerFill) }
            .onSecondaryClick { if (twitchChannel) showStreamMenu = true }
            .clickable(enabled = headerClickable, interactionSource = headerInteraction, indication = null) {
                when {
                    opensProfile -> profiles.openChannel(channelLogin)
                    playerHost != null -> playerHost.onEvent(StreamPlayerEvent.Open(channelLogin))
                    channelUrl != null -> uriHandler.openUri(channelUrl)
                }
            }
            .padding(horizontal = 4.dp, vertical = 1.dp)
        if (phoneStyle) {
            val secondary = streamHint?.latencySeconds?.let { streamLatencyText(it, compactLatency) }
                ?: liveStream?.startedAt?.takeIf { it.isNotEmpty() }
                    ?.let { formatStreamUptime(it, stringResource(Res.string.unit_hour_short), stringResource(Res.string.unit_minute_short)) }
                    ?.takeIf { it.isNotEmpty() }
            PhoneChannelHeader(
                title = "#${channelDisplayName.ifBlank { channelLogin }}",
                live = shownLive,
                statusHint = stringResource(connectionStatusResource(connectionState)),
                secondary = secondary,
                singleLine = singleLine,
                modifier = headerModifier
            )
        } else {
            DesktopChannelHeader(
                title = "#${channelDisplayName.ifBlank { channelLogin }}",
                liveStream = liveStream,
                connectionState = connectionState,
                onReconnect = onReconnect,
                modifier = headerModifier
            )
        }
    }

    Box(modifier = Modifier.padding(horizontal = 4.dp)) {
        if (isLive && !phoneStyle) {
            LiquidGlassRichTooltipBox(
                tooltipContent = {
                    val streamerModeState by koinInject<StreamerModeController>()
                        .state.collectAsState()
                    val hideThumbs = streamerModeState.enabled && streamerModeState.options.hideThumbnails
                    StreamInfoContent(
                        liveStream = liveStream,
                        showPreview = !hideThumbs,
                        footer = stringResource(Res.string.stream_tooltip_hint),
                        modifier = Modifier.width(280.dp)
                    )
                }
            ) {
                headerCore()
            }
        } else {
            headerCore()
        }

        ChannelOptionsMenu(
            expanded = showStreamMenu,
            onDismissRequest = { showStreamMenu = false },
            model = channelMenu
        ) { close ->
            val login = channelLogin.lowercase()
            channelUrl?.let { url ->
                ChannelMenuItem(stringResource(Res.string.stream_open_in_browser), Lucide.Globe) {
                    close()
                    uriHandler.openUri(url)
                }
            }
            if (twitchChannel) {
                ChannelMenuItem(stringResource(Res.string.screen_chat_menu_popout_chat), Lucide.MessagesSquare) {
                    close()
                    uriHandler.openUri("https://www.twitch.tv/popout/$login/chat?popout=")
                }
            }
            channelUrl?.let { url ->
                ChannelMenuItem(stringResource(Res.string.screen_chat_menu_copy_link), Lucide.Link) {
                    close()
                    scope.launch { clipboard.setText(url) }
                }
            }
            StreamOpenQuality.entries.forEach { quality ->
                ChannelMenuItem(stringResource(Res.string.stream_player_quality, (quality.label)), Lucide.Play) {
                    close()
                    streamLauncher.open(channelLogin, quality)
                }
            }
        }
    }
}

@Composable
private fun PhoneChannelHeader(
    title: String,
    live: Boolean,
    statusHint: String,
    secondary: String?,
    singleLine: Boolean,
    modifier: Modifier
) {
    val secondaryStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontFeatureSettings = "tnum"
    )
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    val titleRow: @Composable () -> Unit = {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(5.dp))
        LiquidGlassTooltipBox(tooltip = statusHint) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (live) LiveRed else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
            )
        }
    }
    if (singleLine || secondary == null) {
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            titleRow()
            if (secondary != null) {
                Spacer(Modifier.width(6.dp))
                Text(secondary, style = secondaryStyle, color = secondaryColor, maxLines = 1)
            }
        }
    } else {
        Column(modifier = modifier) {
            Row(verticalAlignment = Alignment.CenterVertically) { titleRow() }
            Text(secondary, style = secondaryStyle, color = secondaryColor, maxLines = 1)
        }
    }
}

@Composable
private fun DesktopChannelHeader(
    title: String,
    liveStream: ChannelData?,
    connectionState: TwitchIrcClient.ConnectionState,
    onReconnect: () -> Unit,
    modifier: Modifier
) {
    val isLive = liveStream != null
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
            ChatConnectionIndicator(connectionState, onReconnect, automaticHintEnabled = false)

        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(4.dp).clip(CircleShape)
                    .background(
                        if (isLive) LiveRed
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
            )
            Spacer(Modifier.width(2.dp))
            Text(
                if (isLive) "LIVE" else stringResource(Res.string.chat_offline),
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = if (isLive) FontWeight.Bold else FontWeight.Normal,
                color = if (isLive) LiveRed
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            if (liveStream != null && liveStream.startedAt.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    formatStreamUptime(liveStream.startedAt, stringResource(Res.string.unit_hour_short), stringResource(Res.string.unit_minute_short)),
                    fontSize = 8.sp,
                    lineHeight = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}
