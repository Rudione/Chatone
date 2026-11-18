package io.rudione.chatone.presentation.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.mod_panel_announce
import chatone.composeapp.generated.resources.mod_panel_any
import chatone.composeapp.generated.resources.mod_panel_automod
import chatone.composeapp.generated.resources.mod_panel_chat_modes
import chatone.composeapp.generated.resources.mod_panel_clear
import chatone.composeapp.generated.resources.mod_panel_days
import chatone.composeapp.generated.resources.mod_panel_emote
import chatone.composeapp.generated.resources.mod_panel_followers
import chatone.composeapp.generated.resources.mod_panel_hold_to_clear
import chatone.composeapp.generated.resources.mod_panel_hours
import chatone.composeapp.generated.resources.mod_panel_macros
import chatone.composeapp.generated.resources.mod_panel_min_follow
import chatone.composeapp.generated.resources.mod_panel_minutes
import chatone.composeapp.generated.resources.mod_panel_off
import chatone.composeapp.generated.resources.mod_panel_pin
import chatone.composeapp.generated.resources.mod_panel_points
import chatone.composeapp.generated.resources.mod_panel_poll
import chatone.composeapp.generated.resources.mod_panel_predict
import chatone.composeapp.generated.resources.mod_panel_quick_actions
import chatone.composeapp.generated.resources.mod_panel_raid
import chatone.composeapp.generated.resources.mod_panel_seconds
import chatone.composeapp.generated.resources.mod_panel_shoutout
import chatone.composeapp.generated.resources.mod_panel_slow_mode
import chatone.composeapp.generated.resources.mod_panel_subs
import chatone.composeapp.generated.resources.mod_panel_unban_none
import chatone.composeapp.generated.resources.mod_panel_unban_waiting
import chatone.composeapp.generated.resources.mod_panel_unique
import chatone.composeapp.generated.resources.mod_panel_weeks
import chatone.composeapp.generated.resources.panel_moderation
import chatone.composeapp.generated.resources.ui_close
import chatone.composeapp.generated.resources.unban_title
import io.rudione.chatone.domain.model.Macro
import io.rudione.chatone.icons.lucide.Bot
import io.rudione.chatone.icons.lucide.Coins
import io.rudione.chatone.icons.lucide.Eraser
import io.rudione.chatone.icons.lucide.FingerprintPattern
import io.rudione.chatone.icons.lucide.Heart
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Megaphone
import io.rudione.chatone.icons.lucide.Pin
import io.rudione.chatone.icons.lucide.Radio
import io.rudione.chatone.icons.lucide.Rocket
import io.rudione.chatone.icons.lucide.ShieldCheck
import io.rudione.chatone.icons.lucide.SlidersHorizontal
import io.rudione.chatone.icons.lucide.Smile
import io.rudione.chatone.icons.lucide.Sparkles
import io.rudione.chatone.icons.lucide.Star
import io.rudione.chatone.icons.lucide.TrendingUp
import io.rudione.chatone.icons.lucide.Vote
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.icons.lucide.Zap
import io.rudione.chatone.presentation.components.ChatPanelSurface
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.ChatoneWindowSize
import io.rudione.chatone.presentation.components.ConfirmGateHost
import io.rudione.chatone.presentation.components.LocalWindowSize
import io.rudione.chatone.presentation.components.rememberConfirmGate
import io.rudione.chatone.presentation.components.workspace.ChipRow
import io.rudione.chatone.presentation.components.workspace.EntryTile
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.presentation.components.workspace.HoldChip
import io.rudione.chatone.presentation.components.workspace.SectionCard
import io.rudione.chatone.presentation.components.workspace.SectionLabel
import io.rudione.chatone.presentation.components.workspace.ToolChip
import io.rudione.chatone.presentation.components.workspace.panelEntrance
import io.rudione.chatone.presentation.components.workspace.rememberTapGuard
import io.rudione.chatone.presentation.theme.ChatoneTheme
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val MODE_CONFIRM_TIMEOUT_MS = 4_000L

@Composable
fun ModerationPanel(
    roomState: RoomState,
    channelLogin: String,
    isMod: Boolean,
    pinnedMacros: List<Macro> = emptyList(),
    onUpdateChatSettings: (Map<String, Any>) -> Unit,
    onClearChat: () -> Unit,
    onSendAnnouncement: (message: String, color: String) -> Unit,
    onStartRaid: (targetLogin: String) -> Unit,
    onCancelRaid: () -> Unit,
    onExecuteMacro: (Macro) -> Unit = {},
    onSendPinMessage: (message: String) -> Unit = {},
    onShoutout: (targetLogin: String) -> Unit = {},
    onSendRawCommand: (String) -> Unit = {},
    onOpenLocalAutomod: () -> Unit = {},
    onClose: () -> Unit,
    accessToken: String = "",
    channelId: String = "",
    isBroadcaster: Boolean = false,
    canRaid: Boolean = isBroadcaster,
    onOpenUnbanRequests: (() -> Unit)? = null,
    unbanPendingCount: Int? = null,
    modifier: Modifier = Modifier
) {
    val extra = ChatoneTheme.extraColors
    val primary = MaterialTheme.colorScheme.primary
    val confirmGate = rememberConfirmGate()
    val guard = rememberTapGuard()
    val pendingModes = remember { mutableStateMapOf<String, Long>() }
    LaunchedEffect(roomState) { pendingModes.clear() }
    LaunchedEffect(pendingModes.size) {
        if (pendingModes.isEmpty()) return@LaunchedEffect
        delay(MODE_CONFIRM_TIMEOUT_MS)
        pendingModes.clear()
    }
    ConfirmGateHost(confirmGate)

    var openForm by remember { mutableStateOf<ModForm?>(null) }
    fun toggleForm(form: ModForm) {
        if (guard.allow("form:${form.name}")) openForm = if (openForm == form) null else form
    }
    fun setMode(key: String, settings: Map<String, Any>) {
        if (key in pendingModes || !guard.allow("mode:$key")) return
        pendingModes[key] = 0L
        onUpdateChatSettings(settings)
    }

    val wrapChips = LocalWindowSize.current == ChatoneWindowSize.Large
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary

    ChatPanelSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (wrapChips) Modifier.fillMaxHeight() else Modifier.heightIn(max = 520.dp)),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            HeaderGlow(
                pulseKey = unbanPendingCount ?: 0,
                modifier = Modifier.fillMaxWidth().height(110.dp)
            )
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(Res.string.panel_moderation),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    ChatoneIconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                        Icon(Lucide.X, stringResource(Res.string.ui_close), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (onOpenUnbanRequests != null) {
                    EntryTile(
                        icon = Lucide.ShieldCheck,
                        title = stringResource(Res.string.unban_title),
                        subtitle = if (unbanPendingCount != null && unbanPendingCount > 0) {
                            pluralStringResource(Res.plurals.mod_panel_unban_waiting, unbanPendingCount, unbanPendingCount)
                        } else {
                            stringResource(Res.string.mod_panel_unban_none)
                        },
                        count = unbanPendingCount,
                        onClick = { if (guard.allow("unban")) onOpenUnbanRequests() },
                        modifier = Modifier.padding(horizontal = 10.dp).fillMaxWidth().panelEntrance(0)
                    )
                }

                if (pinnedMacros.isNotEmpty()) {
                    SectionCard(
                        modifier = Modifier.padding(horizontal = 10.dp).panelEntrance(1),
                        title = stringResource(Res.string.mod_panel_macros),
                        icon = Lucide.Zap
                    ) {
                        ChipRow(wrap = wrapChips) {
                            pinnedMacros.forEach { macro ->
                                ToolChip(
                                    label = macro.name,
                                    tint = primary,
                                    iconText = macro.icon,
                                    onClick = { if (guard.allow("macro:${macro.id}")) onExecuteMacro(macro) }
                                )
                            }
                        }
                    }
                }

                SectionCard(
                    modifier = Modifier.padding(horizontal = 10.dp).panelEntrance(2),
                    title = stringResource(Res.string.mod_panel_chat_modes),
                    icon = Lucide.SlidersHorizontal
                ) {
                    ChipRow(wrap = wrapChips) {
                        ToolChip(
                            label = stringResource(Res.string.mod_panel_emote),
                            tint = primary,
                            icon = Lucide.Smile,
                            toggled = roomState.emoteOnly,
                            pending = "emote" in pendingModes,
                            onClick = { setMode("emote", mapOf("emote_mode" to !roomState.emoteOnly)) }
                        )
                        ToolChip(
                            label = stringResource(Res.string.mod_panel_subs),
                            tint = primary,
                            icon = Lucide.Star,
                            toggled = roomState.subsOnly,
                            pending = "subs" in pendingModes,
                            onClick = { setMode("subs", mapOf("subscriber_mode" to !roomState.subsOnly)) }
                        )
                        ToolChip(
                            label = stringResource(Res.string.mod_panel_unique),
                            tint = primary,
                            icon = Lucide.FingerprintPattern,
                            toggled = roomState.r9k,
                            pending = "unique" in pendingModes,
                            onClick = { setMode("unique", mapOf("unique_chat_mode" to !roomState.r9k)) }
                        )
                        ToolChip(
                            label = stringResource(Res.string.mod_panel_followers),
                            tint = primary,
                            icon = Lucide.Heart,
                            toggled = roomState.followersOnly >= 0,
                            pending = "followers" in pendingModes,
                            onClick = {
                                setMode(
                                    "followers",
                                    if (roomState.followersOnly >= 0) mapOf("follower_mode" to false)
                                    else mapOf("follower_mode" to true, "follower_mode_duration" to 10)
                                )
                            }
                        )
                    }

                    SectionLabel(stringResource(Res.string.mod_panel_slow_mode))
                    ChipRow(wrap = wrapChips) {
                        slowModeOptions().forEach { (seconds, label) ->
                            ToolChip(
                                label = label,
                                tint = primary,
                                toggled = roomState.slowMode == seconds,
                                pending = "slow:$seconds" in pendingModes,
                                onClick = {
                                    setMode(
                                        "slow:$seconds",
                                        if (seconds == 0) mapOf("slow_mode" to false)
                                        else mapOf("slow_mode" to true, "slow_mode_wait_time" to seconds)
                                    )
                                }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = roomState.followersOnly >= 0,
                        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
                    ) {
                        Column {
                            SectionLabel(stringResource(Res.string.mod_panel_min_follow))
                            ChipRow(wrap = wrapChips) {
                                followOptions().forEach { (minutes, label) ->
                                    ToolChip(
                                        label = label,
                                        tint = primary,
                                        toggled = roomState.followersOnly == minutes,
                                        pending = "follow:$minutes" in pendingModes,
                                        onClick = {
                                            setMode("follow:$minutes", mapOf("follower_mode" to true, "follower_mode_duration" to minutes))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                SectionCard(
                    modifier = Modifier.padding(horizontal = 10.dp).panelEntrance(3),
                    title = stringResource(Res.string.mod_panel_quick_actions),
                    icon = Lucide.Sparkles,
                    accent = tertiary
                ) {
                    ChipRow(wrap = wrapChips) {
                        ToolChip(
                            label = stringResource(Res.string.mod_panel_automod),
                            tint = primary,
                            icon = Lucide.Bot,
                            onClick = { if (guard.allow("automod")) onOpenLocalAutomod() }
                        )
                        HoldChip(
                            label = stringResource(Res.string.mod_panel_clear),
                            holdLabel = stringResource(Res.string.mod_panel_hold_to_clear),
                            icon = Lucide.Eraser,
                            tint = extra.modDelete,
                            onConfirmed = onClearChat
                        )
                        ToolChip(stringResource(Res.string.mod_panel_announce), tertiary, { toggleForm(ModForm.ANNOUNCE) }, Lucide.Megaphone, toggled = openForm == ModForm.ANNOUNCE)
                        ToolChip(stringResource(Res.string.mod_panel_pin), primary, { toggleForm(ModForm.PIN) }, Lucide.Pin, toggled = openForm == ModForm.PIN)
                        ToolChip(stringResource(Res.string.mod_panel_shoutout), tertiary, { toggleForm(ModForm.SHOUTOUT) }, Lucide.Radio, toggled = openForm == ModForm.SHOUTOUT)
                        if (canRaid) {
                            ToolChip(stringResource(Res.string.mod_panel_raid), secondary, { toggleForm(ModForm.RAID) }, Lucide.Rocket, toggled = openForm == ModForm.RAID)
                        }
                        ToolChip(stringResource(Res.string.mod_panel_poll), secondary, { toggleForm(ModForm.POLL) }, Lucide.Vote, toggled = openForm == ModForm.POLL)
                        ToolChip(stringResource(Res.string.mod_panel_predict), tertiary, { toggleForm(ModForm.PREDICTION) }, Lucide.TrendingUp, toggled = openForm == ModForm.PREDICTION)
                        ToolChip(stringResource(Res.string.mod_panel_points), primary, { toggleForm(ModForm.POINTS) }, Lucide.Coins, toggled = openForm == ModForm.POINTS)
                    }

                    ModFormHost(
                        form = openForm,
                        canRaid = canRaid,
                        onDone = { openForm = null },
                        onSendPinMessage = onSendPinMessage,
                        onShoutout = onShoutout,
                        onSendAnnouncement = onSendAnnouncement,
                        onStartRaid = onStartRaid,
                        onSendRawCommand = onSendRawCommand,
                        confirm = { request -> confirmGate.ask(request) },
                        accessToken = accessToken,
                        channelId = channelId,
                        isBroadcaster = isBroadcaster
                    )
                }
            }
        }
    }
}

@Composable
private fun slowModeOptions(): List<Pair<Int, String>> = listOf(
    0 to stringResource(Res.string.mod_panel_off),
    3 to stringResource(Res.string.mod_panel_seconds, 3),
    5 to stringResource(Res.string.mod_panel_seconds, 5),
    10 to stringResource(Res.string.mod_panel_seconds, 10),
    30 to stringResource(Res.string.mod_panel_seconds, 30),
    60 to stringResource(Res.string.mod_panel_minutes, 1),
    120 to stringResource(Res.string.mod_panel_minutes, 2)
)

@Composable
private fun followOptions(): List<Pair<Int, String>> = listOf(
    0 to stringResource(Res.string.mod_panel_any),
    10 to stringResource(Res.string.mod_panel_minutes, 10),
    30 to stringResource(Res.string.mod_panel_minutes, 30),
    60 to stringResource(Res.string.mod_panel_hours, 1),
    1440 to stringResource(Res.string.mod_panel_days, 1),
    10080 to stringResource(Res.string.mod_panel_weeks, 1)
)
