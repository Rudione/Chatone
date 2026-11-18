package io.rudione.chatone.presentation.automod

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.add
import chatone.composeapp.generated.resources.automod_add_variant
import chatone.composeapp.generated.resources.automod_alternates
import chatone.composeapp.generated.resources.automod_back_to_list
import chatone.composeapp.generated.resources.automod_channel_login
import chatone.composeapp.generated.resources.automod_channel_placeholder
import chatone.composeapp.generated.resources.automod_filter_all
import chatone.composeapp.generated.resources.automod_filter_global
import chatone.composeapp.generated.resources.automod_filter_local
import chatone.composeapp.generated.resources.automod_hold_to_delete
import chatone.composeapp.generated.resources.automod_scope_global
import chatone.composeapp.generated.resources.automod_scope_local_channel
import io.rudione.chatone.domain.model.*
import io.rudione.chatone.icons.lucide.Activity
import io.rudione.chatone.icons.lucide.ArrowLeft
import io.rudione.chatone.icons.lucide.Globe
import io.rudione.chatone.icons.lucide.Hash
import io.rudione.chatone.icons.lucide.Info
import io.rudione.chatone.icons.lucide.Link
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessageCircle
import io.rudione.chatone.icons.lucide.Repeat
import io.rudione.chatone.icons.lucide.Rocket
import io.rudione.chatone.icons.lucide.SlidersHorizontal
import io.rudione.chatone.icons.lucide.Sparkles
import io.rudione.chatone.icons.lucide.Trash2
import io.rudione.chatone.icons.lucide.Users
import io.rudione.chatone.icons.lucide.Zap
import io.rudione.chatone.presentation.chat.components.LiquidGlassRichTooltipBox
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.ChatoneSegmentedControl
import io.rudione.chatone.presentation.components.ChatoneSwitch
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.ExpressiveCheckChip
import io.rudione.chatone.presentation.components.workspace.FactPill
import io.rudione.chatone.presentation.components.workspace.HoldChip
import io.rudione.chatone.presentation.components.workspace.SectionCard
import io.rudione.chatone.presentation.theme.ChatoneTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AutomodFilter.label(): String = when (this) {
    AutomodFilter.ALL -> stringResource(Res.string.automod_filter_all)
    AutomodFilter.GLOBAL -> stringResource(Res.string.automod_filter_global)
    AutomodFilter.LOCAL -> stringResource(Res.string.automod_filter_local)
}

internal fun AutomodFilter.accepts(scope: AutomodScope): Boolean = when (this) {
    AutomodFilter.ALL -> true
    AutomodFilter.GLOBAL -> scope == AutomodScope.GLOBAL
    AutomodFilter.LOCAL -> scope == AutomodScope.LOCAL
}

@Composable
internal fun DetailSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    SectionCard(title = title, icon = icon) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
internal fun DetailHero(
    icon: ImageVector?,
    iconText: String?,
    tint: Color,
    title: String,
    subtitle: String,
    enabled: Boolean,
    stateLabel: String,
    onEnabled: (Boolean) -> Unit,
    onBack: (() -> Unit)?
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) {
            ChatoneIconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                Icon(Lucide.ArrowLeft, stringResource(Res.string.automod_back_to_list), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        RuleBadge(icon, iconText, tint, 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ChatoneSwitch(enabled, onEnabled)
            Text(
                stateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun RuleBadge(icon: ImageVector?, text: String?, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        when {
            icon != null -> Icon(icon, null, Modifier.size(size * 0.5f), tint = tint)
            text != null -> Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tint)
        }
    }
}

@Composable
internal fun ScopeTag(scope: AutomodScope, channelLogin: String?) {
    val scheme = MaterialTheme.colorScheme
    when (scope) {
        AutomodScope.GLOBAL -> FactPill(stringResource(Res.string.automod_scope_global), scheme.primary, Lucide.Globe)
        AutomodScope.LOCAL -> FactPill(channelLogin?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.automod_filter_local), scheme.tertiary, Lucide.Hash)
    }
}

@Composable
internal fun scopeLabel(scope: AutomodScope, channelLogin: String?): String = when (scope) {
    AutomodScope.GLOBAL -> stringResource(Res.string.automod_scope_global)
    AutomodScope.LOCAL -> channelLogin?.takeIf { it.isNotBlank() }?.let { "#$it" } ?: stringResource(Res.string.automod_scope_local_channel)
}

@Composable
internal fun ScopeSection(
    title: String,
    scope: AutomodScope,
    channelLogin: String?,
    currentChannelLogin: String?,
    onChange: (AutomodScope, String?) -> Unit
) {
    DetailSection(title, Lucide.Globe) {
        ScopeSelector(scope) { next ->
            onChange(next, if (next == AutomodScope.GLOBAL) null else channelLogin ?: currentChannelLogin?.lowercase())
        }
        AnimatedVisibility(
            visible = scope == AutomodScope.LOCAL,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
        ) {
            Md3TextField(
                stringResource(Res.string.automod_channel_login),
                channelLogin.orEmpty(),
                currentChannelLogin ?: stringResource(Res.string.automod_channel_placeholder)
            ) { onChange(scope, it.lowercase().trim().takeIf { value -> value.isNotBlank() }) }
        }
    }
}

@Composable
internal fun DeleteRuleButton(label: String, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp), horizontalArrangement = Arrangement.End) {
        HoldChip(
            label = label,
            holdLabel = stringResource(Res.string.automod_hold_to_delete),
            icon = Lucide.Trash2,
            tint = MaterialTheme.colorScheme.error,
            onConfirmed = onDelete
        )
    }
}

internal fun chatRuleIcon(type: ChatRuleType): ImageVector? = when (type) {
    ChatRuleType.SPAM_RATE -> Lucide.Activity
    ChatRuleType.ALL_CAPS -> null
    ChatRuleType.LINKS -> Lucide.Link
    ChatRuleType.EMOTE_SPAM -> Lucide.Sparkles
    ChatRuleType.NEW_ACCOUNT -> Lucide.Users
    ChatRuleType.DUPLICATE_MESSAGE -> Lucide.Repeat
    ChatRuleType.CONSECUTIVE_NUMBERS -> Lucide.Hash
    ChatRuleType.MESSAGE_LENGTH -> Lucide.SlidersHorizontal
    ChatRuleType.STREAM_ONLINE, ChatRuleType.STREAM_OFFLINE -> Lucide.Zap
    ChatRuleType.FIRST_MESSAGE_GREETING -> Lucide.MessageCircle
    ChatRuleType.RAID_WELCOME -> Lucide.Rocket
}

internal fun chatRuleBadgeText(type: ChatRuleType): String? = if (type == ChatRuleType.ALL_CAPS) "Aa" else null

@Composable
internal fun wordActionTint(action: AutomodAction): Color {
    val extra = ChatoneTheme.extraColors
    return when (action) {
        AutomodAction.DELETE -> extra.modDelete
        AutomodAction.TIMEOUT -> extra.modTimeout
        AutomodAction.BAN -> extra.modBan
    }
}

@Composable
internal fun ScopeSelector(scope: AutomodScope, onSelect: (AutomodScope) -> Unit) {
    ChatoneSegmentedControl(
        options = listOf(
            AutomodScope.GLOBAL to stringResource(Res.string.automod_scope_global),
            AutomodScope.LOCAL to stringResource(Res.string.automod_scope_local_channel)
        ),
        selected = scope,
        onSelect = onSelect,
        fillWidth = true
    )
}

@Composable
internal fun Md3TextField(
    label: String,
    value: String,
    placeholder: String,
    multiline: Boolean = false,
    onChange: (String) -> Unit
) {
    ChatoneTextField(
        value = value,
        onValueChange = onChange,
        label = label,
        placeholder = placeholder,
        modifier = Modifier.fillMaxWidth(),
        singleLine = !multiline,
        textStyle = MaterialTheme.typography.bodyMedium
    )
}

@Composable
internal fun Md3NumberField(
    label: String,
    value: Long,
    helper: String? = null,
    modifier: Modifier = Modifier,
    onChange: (Long) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ChatoneTextField(
            value = text,
            onValueChange = { t ->
                val f = t.filter { it.isDigit() }
                text = f
                f.toLongOrNull()?.let { onChange(it) }
            },
            label = label,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.bodyMedium
        )
        if (!helper.isNullOrBlank()) {
            Text(
                helper, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExemptionChips(
    mods: Boolean, vips: Boolean, subs: Boolean,
    modsLabel: String, vipsLabel: String, subsLabel: String,
    onMods: (Boolean) -> Unit, onVips: (Boolean) -> Unit, onSubs: (Boolean) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ExpressiveCheckChip(modsLabel, mods, onMods)
        ExpressiveCheckChip(vipsLabel, vips, onVips)
        ExpressiveCheckChip(subsLabel, subs, onSubs)
    }
}

@Composable
internal fun Md3Toggle(
    label: String,
    desc: String?,
    value: Boolean,
    modifier: Modifier = Modifier,
    guide: String? = null,
    onChange: (Boolean) -> Unit
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!guide.isNullOrBlank()) {
                    LiquidGlassRichTooltipBox(
                        tooltipContent = {
                            Column(
                                Modifier.widthIn(max = 220.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    guide, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    ) {
                        Icon(
                            Lucide.Info, contentDescription = label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (!desc.isNullOrBlank())
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
        }
        ChatoneSwitch(value, onChange)
    }
}

@Composable
internal fun AlternatesEditor(alternates: List<String>, onChange: (List<String>) -> Unit) {
    var draft by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(Res.string.automod_alternates),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        alternates.forEachIndexed { idx, alt ->
            Row(
                Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    alt, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
                )
                ChatoneIconButton(
                    { onChange(alternates.toMutableList().also { it.removeAt(idx) }) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Lucide.Trash2, "Remove", tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatoneTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = stringResource(Res.string.automod_add_variant),
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall
            )
            FilledTonalButton(onClick = {
                val v = draft.trim()
                if (v.isNotEmpty() && v !in alternates) {
                    onChange(alternates + v); draft = ""
                }
            }) { Text(stringResource(Res.string.add)) }
        }
    }
}

@Composable
internal fun chatRuleTypeColor(type: ChatRuleType): Color =
    Color(ChatoneTheme.colorTokens.automodColorFor(type))

@Composable
internal fun actionColor(action: AutomodAction): Color = when (action) {
    AutomodAction.DELETE -> MaterialTheme.colorScheme.onSurfaceVariant
    AutomodAction.TIMEOUT -> Color(ChatoneTheme.colorTokens.modTimeout)
    AutomodAction.BAN -> MaterialTheme.colorScheme.error
}
