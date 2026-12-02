package io.rudione.chatone.presentation.components.rows

import androidx.compose.ui.graphics.vector.ImageVector
import io.rudione.chatone.icons.lucide.ChevronRight
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.takeOrElse
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.ChatoneDropdownMenu
import io.rudione.chatone.presentation.components.ChatoneSlider
import io.rudione.chatone.presentation.components.FitText
import io.rudione.chatone.presentation.components.expressive.HelpHint
import io.rudione.chatone.presentation.settings.search.SearchText
import io.rudione.chatone.presentation.settings.settingsAnchor

internal val LocalSettingsSearch = compositionLocalOf { "" }

@Composable
fun HighlightedSettingsText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val q = LocalSettingsSearch.current.trim()
    if (maxLines == 1 && q.length < 2) {
        FitText(
            text,
            modifier = modifier,
            style = style.copy(letterSpacing = letterSpacing.takeOrElse { style.letterSpacing }),
            color = color,
            fontWeight = fontWeight,
            minFontSize = 10.sp
        )
        return
    }
    val highlight = Color(0xFFFFEE58).copy(alpha = 0.25f)
    val annotated = remember(text, q) {
        val ranges = if (q.length < 2) emptyList() else SearchText.highlightRanges(text, q)
        buildAnnotatedString {
            append(text)
            ranges.forEach { range ->
                addStyle(SpanStyle(background = highlight, fontWeight = FontWeight.SemiBold), range.first, range.last + 1)
            }
        }
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        letterSpacing = letterSpacing,
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
fun RowDivider() {
    if (SettingsMetrics.compact) return
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = SettingsMetrics.rowHorizontal),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    )
}

@Composable
internal fun settingsTitleStyle(): TextStyle =
    if (SettingsMetrics.compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge

@Composable
internal fun SettingsRowFrame(
    modifier: Modifier = Modifier,
    anchor: String? = null,
    startPadding: Dp = SettingsMetrics.rowHorizontal,
    interaction: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val inset = SettingsMetrics.rowInset
    Row(
        modifier = modifier
            .then(if (anchor != null) Modifier.settingsAnchor(anchor) else Modifier)
            .fillMaxWidth()
            .heightIn(min = SettingsMetrics.rowMinHeight)
            .padding(horizontal = inset, vertical = SettingsMetrics.rowInsetVertical)
            .clip(SettingsMetrics.rowShape)
            .then(interaction)
            .padding(
                start = (startPadding - inset).coerceAtLeast(0.dp),
                end = SettingsMetrics.rowHorizontal - inset,
                top = SettingsMetrics.rowVertical - SettingsMetrics.rowInsetVertical,
                bottom = SettingsMetrics.rowVertical - SettingsMetrics.rowInsetVertical
            ),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
internal fun RowScope.SettingsRowTitle(title: String, help: String?, enabled: Boolean = true) {
    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        HighlightedSettingsText(
            title,
            style = settingsTitleStyle(),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!help.isNullOrBlank()) HelpHint(title = title, text = help, size = SettingsMetrics.helpHint)
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val toggle = Modifier.toggleable(
        value = checked,
        enabled = enabled,
        role = if (SettingsMetrics.compact) Role.Checkbox else Role.Switch,
        interactionSource = source,
        indication = LocalIndication.current,
        onValueChange = onCheckedChange
    )
    if (SettingsMetrics.compact) {
        SettingsRowFrame(anchor = title, startPadding = SettingsMetrics.rowHorizontal - CHECK_HALO, interaction = toggle) {
            SettingsToggle(checked = checked, onCheckedChange = null, enabled = enabled, interactionSource = source)
            Spacer(Modifier.width(4.dp))
            SettingsRowTitle(title, subtitle, enabled)
        }
    } else {
        SettingsRowFrame(anchor = title, interaction = toggle) {
            SettingsRowTitle(title, subtitle, enabled)
            Spacer(Modifier.width(SettingsMetrics.controlGap))
            SettingsToggle(checked = checked, onCheckedChange = null, enabled = enabled, interactionSource = source)
        }
    }
}

@Composable
fun NavigationRow(
    title: String,
    help: String? = null,
    icon: ImageVector? = null,
    value: String? = null,
    trailing: ImageVector = Lucide.ChevronRight,
    onClick: () -> Unit
) {
    SettingsRowFrame(anchor = title, interaction = Modifier.clickable(onClick = onClick)) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(SettingsMetrics.icon), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(SettingsMetrics.controlGap))
        }
        SettingsRowTitle(title, help)
        if (value != null) SettingsValueText(value, Modifier.padding(horizontal = 6.dp))
        Icon(trailing, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ListRow(
    title: String,
    value: String,
    options: List<String>,
    help: String? = null,
    onSelected: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.settingsAnchor(title)) {
        SettingsRowFrame(interaction = Modifier.clickable { expanded = true }) {
            SettingsRowTitle(title, help)
            Spacer(Modifier.width(SettingsMetrics.controlGap))
            SettingsSelectValue(value)
        }
        ChatoneDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option, style = MaterialTheme.typography.bodyMedium) },
                    trailingIcon = if (option == value) {
                        { Icon(Lucide.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary) }
                    } else null,
                    onClick = {
                        onSelected(index)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun DropdownRow(
    label: String,
    description: String,
    options: List<String>,
    selected: Int,
    onSelected: (Int) -> Unit
) {
    ListRow(
        title = label,
        value = options.getOrElse(selected) { "" },
        options = options,
        help = description.takeIf { it.isNotBlank() },
        onSelected = onSelected
    )
}

@Composable
fun SliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    help: String? = null,
    onValueChange: (Float) -> Unit
) {
    SettingsSliderLayout(label, valueLabel, help) { modifier ->
        ChatoneSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = modifier,
            trackHeight = SettingsMetrics.sliderTrack,
            knobSize = SettingsMetrics.sliderKnob
        )
    }
}

@Composable
fun SliderRow(
    title: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    isFloat: Boolean = false,
    onFloatChange: ((Float) -> Unit)? = null,
    onValueChange: ((Float) -> Unit)? = null
) {
    val change = (if (isFloat) onFloatChange else onValueChange) ?: return
    SettingsSliderLayout(title, valueLabel) { modifier ->
        ChatoneSlider(
            value = if (isFloat) value / 100f else value.toFloat(),
            onValueChange = change,
            valueRange = valueRange,
            steps = steps,
            modifier = modifier,
            trackHeight = SettingsMetrics.sliderTrack,
            knobSize = SettingsMetrics.sliderKnob
        )
    }
}

@Composable
internal fun SettingsSliderLayout(
    title: String,
    valueLabel: String,
    help: String? = null,
    slider: @Composable (Modifier) -> Unit
) {
    if (SettingsMetrics.compact) {
        SettingsRowFrame(anchor = title) {
            SettingsRowTitle(title, help)
            Spacer(Modifier.width(SettingsMetrics.controlGap))
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                slider(Modifier.width(SettingsMetrics.sliderWidth).height(SLIDER_HEIGHT))
            }
            SettingsValueText(valueLabel, Modifier.widthIn(min = VALUE_MIN_WIDTH).padding(start = 8.dp))
        }
    } else {
        Column(
            modifier = Modifier
                .settingsAnchor(title)
                .padding(horizontal = SettingsMetrics.rowHorizontal, vertical = SettingsMetrics.rowVertical)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SettingsRowTitle(title, help)
                SettingsValueText(valueLabel)
            }
            slider(Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun SettingsValueText(value: String, modifier: Modifier = Modifier) {
    Text(
        value,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        maxLines = 1
    )
}

private val CHECK_HALO = 5.dp
private val VALUE_MIN_WIDTH = 44.dp
private val SLIDER_HEIGHT = 20.dp
