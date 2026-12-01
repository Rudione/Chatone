package io.rudione.chatone.presentation.broadcast

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_branded
import chatone.composeapp.generated.resources.stream_dashboard_branded_hint
import chatone.composeapp.generated.resources.stream_dashboard_language
import chatone.composeapp.generated.resources.stream_dashboard_language_other
import chatone.composeapp.generated.resources.stream_dashboard_labels
import chatone.composeapp.generated.resources.stream_dashboard_labels_hint
import chatone.composeapp.generated.resources.stream_dashboard_section_audience
import chatone.composeapp.generated.resources.stream_label_drugs
import chatone.composeapp.generated.resources.stream_label_gambling
import chatone.composeapp.generated.resources.stream_label_politics
import chatone.composeapp.generated.resources.stream_label_profanity
import chatone.composeapp.generated.resources.stream_label_sexual
import chatone.composeapp.generated.resources.stream_label_violence
import io.rudione.chatone.domain.broadcast.BroadcastLanguages
import io.rudione.chatone.domain.broadcast.BroadcastSettings
import io.rudione.chatone.domain.broadcast.ContentLabel
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.ChevronDown
import io.rudione.chatone.icons.lucide.Languages
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.ShieldAlert
import io.rudione.chatone.presentation.components.ChatoneDropdownMenu
import io.rudione.chatone.presentation.components.ChatoneSwitch
import io.rudione.chatone.presentation.components.expressive.HelpHint
import io.rudione.chatone.presentation.components.workspace.SectionCard
import io.rudione.chatone.presentation.components.workspace.SectionDivider
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val LanguageMenuMaxHeight = 360.dp
private val LanguageLabelMaxWidth = 160.dp

@Composable
internal fun DashboardAudienceCard(
    base: BroadcastSettings,
    draft: BroadcastSettings,
    send: (StreamDashboardEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val changed = !draft.language.equals(base.language, ignoreCase = true) ||
        draft.labels != base.labels || draft.brandedContent != base.brandedContent
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.stream_dashboard_section_audience),
        icon = Lucide.ShieldAlert,
        trailing = { ChangedMark(changed) }
    ) {
        Column(Modifier.fillMaxWidth()) {
            LanguageRow(draft.language) { send(StreamDashboardEvent.PickLanguage(it)) }
            SectionDivider()
            LabelHeader()
            ContentLabel.entries.forEach { label ->
                ToggleRow(
                    text = stringResource(label.titleRes()),
                    checked = label in draft.labels,
                    onToggle = { send(StreamDashboardEvent.ToggleLabel(label)) }
                )
            }
            SectionDivider()
            ToggleRow(
                text = stringResource(Res.string.stream_dashboard_branded),
                checked = draft.brandedContent,
                onToggle = { send(StreamDashboardEvent.SetBranded(!draft.brandedContent)) },
                help = stringResource(Res.string.stream_dashboard_branded_hint)
            )
        }
    }
}

@Composable
private fun LanguageRow(code: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val fill by animateColorAsState(if (hovered || open) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh, tween(140), label = "languageFill")
    val chevron by animateFloatAsState(if (open) 180f else 0f, tween(200), label = "languageChevron")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Lucide.Languages, null, Modifier.size(15.dp), tint = scheme.onSurfaceVariant)
        Text(
            stringResource(Res.string.stream_dashboard_language),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = 8.dp)
        )
        Box {
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .drawBehind { drawRect(fill) }
                    .clickable(interaction, indication = null, role = Role.DropdownList) { open = !open }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    languageLabel(code),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = LanguageLabelMaxWidth)
                )
                Icon(Lucide.ChevronDown, null, Modifier.padding(start = 4.dp).size(14.dp).graphicsLayer { rotationZ = chevron }, tint = scheme.onSurfaceVariant)
            }
            ChatoneDropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier.heightIn(max = LanguageMenuMaxHeight)
            ) {
                val options = remember { BroadcastLanguages.all.map { it.code } + BroadcastLanguages.OTHER }
                options.forEach { option ->
                    val selected = option.equals(code, ignoreCase = true)
                    DropdownMenuItem(
                        text = {
                            Text(
                                languageLabel(option),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        trailingIcon = if (selected) {
                            { Icon(Lucide.Check, null, Modifier.size(15.dp), tint = scheme.primary) }
                        } else null,
                        onClick = {
                            open = false
                            onPick(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun languageLabel(code: String): String {
    if (code.equals(BroadcastLanguages.OTHER, ignoreCase = true) || code.isBlank()) {
        return stringResource(Res.string.stream_dashboard_language_other)
    }
    val language = BroadcastLanguages.find(code) ?: return code.uppercase()
    return "${language.endonym} · ${language.code.uppercase()}"
}

@Composable
private fun LabelHeader() {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(Res.string.stream_dashboard_labels),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        HelpHint(
            title = stringResource(Res.string.stream_dashboard_labels),
            text = stringResource(Res.string.stream_dashboard_labels_hint),
            size = 26.dp
        )
    }
}

@Composable
private fun ToggleRow(text: String, checked: Boolean, onToggle: () -> Unit, help: String? = null) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val fill by animateColorAsState(
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (hovered) 0.04f else 0f),
        tween(120),
        label = "toggleRowFill"
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .drawBehind { drawRect(fill) }
            .clickable(interaction, indication = null, role = Role.Switch, onClick = onToggle)
            .padding(start = 8.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = help == null)
            )
            if (help != null) HelpHint(title = text, text = help, size = 24.dp)
        }
        ChatoneSwitch(checked = checked, onCheckedChange = { onToggle() }, modifier = Modifier.padding(start = 8.dp))
    }
}

private fun ContentLabel.titleRes(): StringResource = when (this) {
    ContentLabel.POLITICS -> Res.string.stream_label_politics
    ContentLabel.DRUGS -> Res.string.stream_label_drugs
    ContentLabel.SEXUAL_THEMES -> Res.string.stream_label_sexual
    ContentLabel.VIOLENCE -> Res.string.stream_label_violence
    ContentLabel.GAMBLING -> Res.string.stream_label_gambling
    ContentLabel.PROFANITY -> Res.string.stream_label_profanity
}
