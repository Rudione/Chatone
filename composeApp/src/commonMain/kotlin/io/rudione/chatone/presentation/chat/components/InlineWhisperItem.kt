package io.rudione.chatone.presentation.chat.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_copy_message
import chatone.composeapp.generated.resources.whisper_inline_label
import chatone.composeapp.generated.resources.whisper_inline_write
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.model.HighlightRule
import io.rudione.chatone.icons.lucide.Copy
import io.rudione.chatone.icons.lucide.Lock
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.SendHorizontal
import io.rudione.chatone.presentation.components.ChatPanelSurface
import io.rudione.chatone.presentation.components.LiquidGlassDropdownItem
import io.rudione.chatone.presentation.components.PortalPopup
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.onUnclaimedSecondaryClick
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.util.platform.setText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun InlineWhisperItem(
    message: DisplayMessage.WhisperMsg,
    tint: Color,
    chatFontSizeSp: Float,
    onWrite: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuAt by remember { mutableStateOf<IntOffset?>(null) }
    val view = remember(message) { message.asPrivMsgView() }
    val openMenu: (Offset) -> Unit = { menuAt = IntOffset(it.x.roundToInt(), it.y.roundToInt()) }
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .drawBehind {
                    drawRect(tint.copy(alpha = 0.09f))
                    val inset = 5.dp.toPx()
                    val width = 3.dp.toPx()
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(4.dp.toPx(), inset),
                        size = Size(width, (size.height - inset * 2).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(width / 2f, width / 2f)
                    )
                }
                .animatedBorder(1.dp, CardShape) { tint.copy(alpha = 0.22f) }
                .onUnclaimedSecondaryClick(openMenu)
                .pointerInput(Unit) { detectTapGestures(onLongPress = openMenu) }
                .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            WhisperTag(tint = tint, fontSizeSp = chatFontSizeSp, onClick = onWrite)
            Spacer(Modifier.width(6.dp))
            PinnedMessageText(
                message = view,
                expanded = true,
                onOpenLink = onOpenLink,
                fontSizeSp = chatFontSizeSp,
                modifier = Modifier.weight(1f)
            )
        }
        menuAt?.let { at ->
            WhisperMenu(
                offset = at,
                text = message.text,
                onWrite = onWrite,
                onDismiss = { menuAt = null }
            )
        }
    }
}

@Composable
private fun WhisperTag(tint: Color, fontSizeSp: Float, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val k = fontSizeSp / 12f
    Row(
        modifier = Modifier
            .padding(top = (2f * k).dp)
            .tactilePress(source, pressedScale = 0.9f)
            .clip(CircleShape)
            .drawBehind { drawRect(tint.copy(alpha = 0.18f)) }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(Lucide.Lock, contentDescription = null, tint = tint, modifier = Modifier.size((10f * k).dp))
        Text(
            stringResource(Res.string.whisper_inline_label),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = (10f * k).sp, lineHeight = (14f * k).sp),
            fontWeight = FontWeight.SemiBold,
            color = tint
        )
    }
}

@Composable
private fun WhisperMenu(offset: IntOffset, text: String, onWrite: () -> Unit, onDismiss: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    PortalPopup(
        alignment = Alignment.TopStart,
        offset = offset + IntOffset(8, 8),
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true),
        onDismissRequest = onDismiss
    ) {
        ChatPanelSurface(
            modifier = Modifier.widthIn(min = 160.dp, max = 240.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            Column {
                LiquidGlassDropdownItem(
                    text = stringResource(Res.string.whisper_inline_write),
                    icon = Lucide.SendHorizontal,
                    onClick = {
                        onDismiss()
                        onWrite()
                    }
                )
                LiquidGlassDropdownItem(
                    text = stringResource(Res.string.chat_copy_message),
                    icon = Lucide.Copy,
                    onClick = {
                        onDismiss()
                        scope.launch { clipboard.setText(text) }
                    }
                )
            }
        }
    }
}

private fun DisplayMessage.WhisperMsg.asPrivMsgView(): DisplayMessage.PrivMsg = DisplayMessage.PrivMsg(
    id = id,
    timestamp = timestamp,
    channel = channel,
    userId = userId,
    username = username,
    displayName = displayName,
    tokens = tokens,
    color = color,
    badges = emptyList(),
    isModerator = false,
    isSubscriber = false,
    isVip = false,
    isBroadcaster = false,
    isMention = false,
    isAction = false
)

@Composable
internal fun rememberWhisperTint(rules: List<HighlightRule>): Color {
    val color = rules.firstOrNull { it.id == HighlightRule.WHISPER_RULE.id }?.color ?: HighlightRule.WHISPER_RULE.color
    return remember(color) { Color(color) }
}

private val CardShape = RoundedCornerShape(12.dp)
