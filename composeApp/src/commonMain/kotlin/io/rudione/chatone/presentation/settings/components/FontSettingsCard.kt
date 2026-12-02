package io.rudione.chatone.presentation.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.settings_font_add_file
import chatone.composeapp.generated.resources.settings_font_family
import chatone.composeapp.generated.resources.settings_font_italic
import chatone.composeapp.generated.resources.settings_font_remove
import chatone.composeapp.generated.resources.settings_font_reset
import chatone.composeapp.generated.resources.settings_font_strikethrough
import chatone.composeapp.generated.resources.settings_font_style
import chatone.composeapp.generated.resources.settings_font_underline
import chatone.composeapp.generated.resources.settings_typography
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.icons.lucide.RotateCcw
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneButton
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.ChatoneDropdownMenu
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.rows.RowDivider
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import io.rudione.chatone.presentation.components.rows.SettingsRowFrame
import io.rudione.chatone.presentation.components.rows.SettingsRowTitle
import io.rudione.chatone.presentation.components.rows.SettingsSelectValue
import io.rudione.chatone.presentation.components.rows.SettingsChipRow
import io.rudione.chatone.presentation.components.rows.SettingsToggleChip
import io.rudione.chatone.presentation.settings.SettingsEvent
import io.rudione.chatone.presentation.settings.SettingsState
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.util.font.BUNDLED_FONT_INTER
import io.rudione.chatone.util.font.listAvailableFontNames
import io.rudione.chatone.util.font.pickFontFile
import io.rudione.chatone.util.font.resolveFontFamilyWithBundled
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun FontSettingsCard(
    state: SettingsState,
    vm: SettingsViewModel
) {
    val send: (SettingsEvent) -> Unit = vm::sendEvent
    SettingsGroup(stringResource(Res.string.settings_typography)) {
        FontFamilyRow(state, send)
        RowDivider()
        FontDecorationRow(state, send)
        FontPreview(state, onReset = {
            send(SettingsEvent.OnFontFamilyChanged(BUNDLED_FONT_INTER))
            send(SettingsEvent.OnFontItalicChanged(false))
            send(SettingsEvent.OnFontUnderlineChanged(false))
            send(SettingsEvent.OnFontStrikethroughChanged(false))
        })
    }
}

@Composable
private fun FontFamilyRow(state: SettingsState, send: (SettingsEvent) -> Unit) {
    val fontNames = remember(state.customFontPaths) { listAvailableFontNames(state.customFontPaths) }
    var expanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val title = stringResource(Res.string.settings_font_family)
    Box {
        SettingsRowFrame(anchor = title, interaction = Modifier.clickable { expanded = true }) {
            SettingsRowTitle(title, null)
            Spacer(Modifier.width(SettingsMetrics.controlGap))
            SettingsSelectValue(state.fontFamilyName)
        }
        ChatoneDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = MENU_MAX_HEIGHT)
        ) {
            fontNames.forEach { name ->
                val customPath = state.customFontPaths.firstOrNull { it.fileStem() == name }
                DropdownMenuItem(
                    text = {
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = resolveFontFamilyWithBundled(name, state.customFontPaths),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Box(Modifier.size(14.dp)) {
                            if (name == state.fontFamilyName) {
                                Icon(Lucide.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    },
                    trailingIcon = customPath?.let { path ->
                        {
                            ChatoneIconButton(
                                onClick = {
                                    send(SettingsEvent.OnRemoveCustomFontPath(path))
                                    if (state.fontFamilyName == name) send(SettingsEvent.OnFontFamilyChanged(BUNDLED_FONT_INTER))
                                    expanded = false
                                },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    Lucide.X,
                                    contentDescription = stringResource(Res.string.settings_font_remove),
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    onClick = {
                        send(SettingsEvent.OnFontFamilyChanged(name))
                        expanded = false
                    }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.settings_font_add_file), style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = { Icon(Lucide.Plus, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                onClick = {
                    expanded = false
                    scope.launch {
                        pickFontFile()?.takeIf { it.isNotBlank() }?.let { send(SettingsEvent.OnAddCustomFontPath(it)) }
                    }
                }
            )
        }
    }
}

@Composable
private fun FontDecorationRow(state: SettingsState, send: (SettingsEvent) -> Unit) {
    val family = resolveFontFamilyWithBundled(state.fontFamilyName, state.customFontPaths)
    SettingsChipRow(stringResource(Res.string.settings_font_style)) {
        SettingsToggleChip(
            label = stringResource(Res.string.settings_font_italic),
            checked = state.fontStyleItalic,
            onCheckedChange = { send(SettingsEvent.OnFontItalicChanged(it)) }
        ) { tint -> DecorationGlyph(GLYPH_ITALIC, tint, TextStyle(fontFamily = family, fontStyle = FontStyle.Italic)) }
        SettingsToggleChip(
            label = stringResource(Res.string.settings_font_underline),
            checked = state.fontUnderline,
            onCheckedChange = { send(SettingsEvent.OnFontUnderlineChanged(it)) }
        ) { tint -> DecorationGlyph(GLYPH_UNDERLINE, tint, TextStyle(fontFamily = family, textDecoration = TextDecoration.Underline)) }
        SettingsToggleChip(
            label = stringResource(Res.string.settings_font_strikethrough),
            checked = state.fontStrikethrough,
            onCheckedChange = { send(SettingsEvent.OnFontStrikethroughChanged(it)) }
        ) { tint -> DecorationGlyph(GLYPH_STRIKE, tint, TextStyle(fontFamily = family, textDecoration = TextDecoration.LineThrough)) }
    }
}

@Composable
private fun DecorationGlyph(glyph: String, tint: Color, style: TextStyle) {
    Text(
        glyph,
        style = MaterialTheme.typography.labelLarge.merge(style),
        fontWeight = FontWeight.SemiBold,
        color = tint,
        maxLines = 1
    )
}

@Composable
private fun FontPreview(state: SettingsState, onReset: () -> Unit) {
    val family = resolveFontFamilyWithBundled(state.fontFamilyName, state.customFontPaths)
    val decoration = when {
        state.fontUnderline && state.fontStrikethrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
        state.fontUnderline -> TextDecoration.Underline
        state.fontStrikethrough -> TextDecoration.LineThrough
        else -> TextDecoration.None
    }
    val style = TextStyle(
        fontFamily = family,
        fontStyle = if (state.fontStyleItalic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = decoration
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsMetrics.rowHorizontal, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SettingsMetrics.controlGap)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(SettingsMetrics.fieldShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(PREVIEW_LINE, style = MaterialTheme.typography.bodyMedium.merge(style), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(PREVIEW_DIGITS, style = MaterialTheme.typography.bodySmall.merge(style), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        ChatoneButton(
            text = stringResource(Res.string.settings_font_reset),
            onClick = onReset,
            tone = ChatoneButtonTone.Neutral,
            icon = Lucide.RotateCcw,
            height = SettingsMetrics.buttonHeight
        )
    }
}

private fun String.fileStem(): String = substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')

private const val GLYPH_ITALIC = "I"
private const val GLYPH_UNDERLINE = "U"
private const val GLYPH_STRIKE = "S"
private const val PREVIEW_LINE = "Aa Бб The quick brown fox"
private const val PREVIEW_DIGITS = "0123456789 #!@$%"
private val MENU_MAX_HEIGHT = 280.dp
