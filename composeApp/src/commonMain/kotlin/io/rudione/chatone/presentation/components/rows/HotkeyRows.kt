package io.rudione.chatone.presentation.components.rows

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.hotkey_needs_modifier
import chatone.composeapp.generated.resources.settings_hotkey_not_set
import chatone.composeapp.generated.resources.settings_recording
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.util.system.HotkeyBindings
import org.jetbrains.compose.resources.stringResource

@Composable
fun HotkeyRow(
    title: String,
    subtitle: String,
    currentHotkey: String,
    allowMouseButtons: Boolean = false,
    requireModifier: Boolean = false,
    warning: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onHotkeyChanged: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsRowFrame(anchor = title) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(10.dp))
            }
            SettingsRowTitle(title, subtitle.takeIf { it.isNotBlank() })
            Spacer(Modifier.width(SettingsMetrics.controlGap))
            HotkeyCaptureField(
                currentHotkey = currentHotkey,
                allowMouseButtons = allowMouseButtons,
                requireModifier = requireModifier,
                onHotkeyChanged = onHotkeyChanged
            )
        }
        if (!warning.isNullOrBlank()) {
            Text(
                warning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = SettingsMetrics.rowHorizontal).padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
fun HotkeyCaptureField(
    currentHotkey: String,
    modifier: Modifier = Modifier,
    allowMouseButtons: Boolean = false,
    requireModifier: Boolean = false,
    onHotkeyChanged: (String) -> Unit
) {
    var isRecording by remember { mutableStateOf(false) }
    var rejected by remember { mutableStateOf(false) }
    fun commit(combo: String) {
        onHotkeyChanged(combo)
        isRecording = false
        rejected = false
    }
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        if (isRecording) scheme.primary.copy(alpha = 0.14f) else scheme.onSurface.copy(alpha = 0.06f),
        tween(140),
        label = "hotkeyFill"
    )
    val edge = if (isRecording) scheme.primary.copy(alpha = 0.7f) else scheme.onSurface.copy(alpha = 0.09f)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = SettingsMetrics.fieldHeight)
                .widthIn(min = FIELD_MIN_WIDTH)
                .clip(SettingsMetrics.fieldShape)
                .drawBehind { drawRect(fill) }
                .border(1.dp, edge, SettingsMetrics.fieldShape)
                .then(if (allowMouseButtons) Modifier.mouseButtonCapture({ isRecording }, ::commit) else Modifier)
                .onKeyEvent { event ->
                    if (!isRecording) return@onKeyEvent false
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent true
                    if (event.key == Key.Escape) {
                        commit("")
                        return@onKeyEvent true
                    }
                    when (val result = captureCombo(event.key, event.isCtrlPressed || event.isMetaPressed, event.isAltPressed, event.isShiftPressed, requireModifier)) {
                        CaptureResult.Ignore -> Unit
                        CaptureResult.Rejected -> rejected = true
                        is CaptureResult.Combo -> commit(result.value)
                    }
                    true
                }
                .clickable {
                    isRecording = true
                    rejected = false
                }
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                when {
                    isRecording && rejected -> stringResource(Res.string.hotkey_needs_modifier)
                    isRecording -> stringResource(Res.string.settings_recording)
                    currentHotkey.isBlank() -> stringResource(Res.string.settings_hotkey_not_set)
                    else -> currentHotkey.uppercase().replace("+", " + ")
                },
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                color = when {
                    isRecording && rejected -> scheme.error
                    isRecording -> scheme.primary
                    currentHotkey.isBlank() -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
                    else -> scheme.onSurface
                }
            )
        }
        if (currentHotkey.isNotBlank() || isRecording) {
            ChatoneIconButton(onClick = { commit("") }, modifier = Modifier.size(SettingsMetrics.fieldHeight)) {
                Icon(Lucide.X, null, modifier = Modifier.size(12.dp), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

private fun Modifier.mouseButtonCapture(recording: () -> Boolean, commit: (String) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (!recording() || event.type != PointerEventType.Press) continue
                val name = when {
                    event.buttons.isSecondaryPressed -> "mouse2"
                    event.buttons.isTertiaryPressed -> "mouse3"
                    event.buttons.isBackPressed -> "mouse4"
                    event.buttons.isForwardPressed -> "mouse5"
                    else -> null
                } ?: continue
                event.changes.forEach { it.consume() }
                commit(name)
            }
        }
    }

private sealed interface CaptureResult {
    data object Ignore : CaptureResult
    data object Rejected : CaptureResult
    data class Combo(val value: String) : CaptureResult
}

private fun captureCombo(key: Key, ctrl: Boolean, alt: Boolean, shift: Boolean, requireModifier: Boolean): CaptureResult {
    val isCtrlKey = key in CtrlKeys
    val isAltKey = key in AltKeys
    val isShiftKey = key in ShiftKeys
    if (requireModifier && (isCtrlKey || isAltKey || isShiftKey)) return CaptureResult.Ignore
    if (isCtrlKey && !alt && !shift) return CaptureResult.Combo("ctrl")
    if (isAltKey) {
        val parts = buildList {
            if (ctrl) add("ctrl")
            add("alt")
            if (shift) add("shift")
        }
        return CaptureResult.Combo(parts.joinToString("+"))
    }
    if (isShiftKey && !alt && !ctrl) return CaptureResult.Combo("shift")
    val combo = buildList {
        if (ctrl) add("ctrl")
        if (alt) add("alt")
        if (shift) add("shift")
        hotkeyKeyToName(key).takeIf { it.isNotEmpty() }?.let(::add)
    }.joinToString("+")
    if (requireModifier && !HotkeyBindings.isSafeTrigger(combo)) return CaptureResult.Rejected
    return CaptureResult.Combo(combo)
}

private val CtrlKeys = setOf(Key.CtrlLeft, Key.CtrlRight, Key.MetaLeft, Key.MetaRight)
private val AltKeys = setOf(Key.AltLeft, Key.AltRight)
private val ShiftKeys = setOf(Key.ShiftLeft, Key.ShiftRight)
private val FIELD_MIN_WIDTH = 104.dp

private fun hotkeyKeyToName(key: Key): String = when (key) {
    Key.Spacebar -> "space"
    Key.Enter -> "enter"
    Key.Tab -> "tab"
    Key.Backspace -> "backspace"
    Key.Delete -> "delete"
    Key.MoveHome -> "home"
    Key.MoveEnd -> "end"
    Key.PageUp -> "pageup"
    Key.PageDown -> "pagedown"
    Key.DirectionUp -> "up"
    Key.DirectionDown -> "down"
    Key.DirectionLeft -> "left"
    Key.DirectionRight -> "right"
    Key.F1 -> "f1"
    Key.F2 -> "f2"
    Key.F3 -> "f3"
    Key.F4 -> "f4"
    Key.F5 -> "f5"
    Key.F6 -> "f6"
    Key.F7 -> "f7"
    Key.F8 -> "f8"
    Key.F9 -> "f9"
    Key.F10 -> "f10"
    Key.F11 -> "f11"
    Key.F12 -> "f12"
    else -> {
        val code = key.keyCode
        when {
            code in 65L..90L -> ('A' + (code - 65).toInt()).lowercaseChar().toString()
            code in 48L..57L -> (code - 48).toString()
            else -> ""
        }
    }
}
