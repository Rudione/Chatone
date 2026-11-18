package io.rudione.chatone.presentation.chat.components

import chatone.composeapp.generated.resources.ui_cancel_reply
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_hide_pin
import chatone.composeapp.generated.resources.chat_replying_to
import chatone.composeapp.generated.resources.chat_unpin_message
import chatone.composeapp.generated.resources.event_label_pinned
import org.jetbrains.compose.resources.stringResource
import io.rudione.chatone.presentation.chat.ChatSpillRequest
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.model.GenericEmote
import io.rudione.chatone.presentation.chat.AnimatedEmoteImage
import io.rudione.chatone.presentation.components.LiquidGlassSurface
import io.rudione.chatone.presentation.components.chatoneGlassPanel
import io.rudione.chatone.util.chat.plainText
import kotlinx.coroutines.delay
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Pin
import io.rudione.chatone.icons.lucide.User
import io.rudione.chatone.icons.lucide.X

@Composable
internal fun ReplyBar(
    displayName: String,
    messagePreview: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(3.dp).height(28.dp).clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.chat_replying_to, displayName),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    messagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ChatoneIconButton(onClick = onCancel, modifier = Modifier.size(24.dp)) {
                Icon(
                    Lucide.X,
                    contentDescription = stringResource(Res.string.ui_cancel_reply),
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun rememberStaggeredMessages(
    source: List<DisplayMessage>,
    enabled: Boolean,
    stepMs: Long
): List<DisplayMessage> {
    if (!enabled) return source
    var visible by remember { mutableStateOf(source) }
    LaunchedEffect(source) {
        val visibleIds = visible.map { it.id }.toHashSet()
        val sourceIds = source.map { it.id }.toHashSet()
        val trimmed = visible.filter { it.id in sourceIds }
            .map { cur -> source.firstOrNull { it.id == cur.id } ?: cur }
        val newOnes = source.filter { it.id !in visibleIds }
        val isBulk = visible.isEmpty() || newOnes.size > 3 || newOnes.size > source.size / 2
        if (newOnes.isEmpty() || isBulk) {
            visible = source; return@LaunchedEffect
        }
        val tailStart = source.size - newOnes.size
        if (tailStart < 0 || source.subList(tailStart, source.size)
                .map { it.id } != newOnes.map { it.id }
        ) {
            visible = source; return@LaunchedEffect
        }
        var working = trimmed
        var lastUser: String? = (working.lastOrNull() as? DisplayMessage.PrivMsg)?.userId
        for (msg in newOnes) {
            val user = (msg as? DisplayMessage.PrivMsg)?.userId
            if (lastUser != null && user != null && user != lastUser) delay(stepMs)
            working = working + msg; visible = working; lastUser = user ?: lastUser
        }
    }
    return visible
}

@Composable
internal fun EmoteAutocompleteRow(
    emotes: List<GenericEmote>,
    selectedIndex: Int = -1,
    onSelect: (GenericEmote) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) listState.animateScrollToItem(
            selectedIndex
        )
    }
    Box(
        modifier = modifier.fillMaxSize().zIndex(10f)
            .pointerInput(Unit) { detectTapGestures(onPress = { onDismiss() }) }) {
        LiquidGlassSurface(
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(start = 8.dp, end = 8.dp, bottom = 6.dp).heightIn(max = 120.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            backgroundAlphaHigh = 0.80f,
            backgroundAlphaLow = 0.65f,
            borderAlphaHigh = 0f,
            borderAlphaLow = 0f
        ) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(emotes, key = { _, e -> e.code }, contentType = { _, _ -> "emote" }) { idx, emote ->
                    val isSelected = idx == selectedIndex
                    Surface(
                        onClick = { onSelect(emote); onDismiss() },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).then(
                            if (isSelected) Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                RoundedCornerShape(8.dp)
                            ) else Modifier
                        ).height(32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedEmoteImage(
                                url = emote.url2x.ifEmpty { emote.url1x },
                                contentDescription = emote.code,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = emote.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MentionAutocompleteRow(
    usernames: List<String>,
    selectedIndex: Int = -1,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) listState.animateScrollToItem(
            selectedIndex
        )
    }
    Box(
        modifier = modifier.fillMaxSize().zIndex(10f)
            .pointerInput(Unit) { detectTapGestures(onPress = { onDismiss() }) }) {
        LiquidGlassSurface(
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(start = 8.dp, end = 8.dp, bottom = 6.dp).heightIn(max = 120.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            backgroundAlphaHigh = 0.80f,
            backgroundAlphaLow = 0.65f,
            borderAlphaHigh = 0f,
            borderAlphaLow = 0f
        ) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(usernames, key = { _, u -> u }, contentType = { _, _ -> "username" }) { idx, username ->
                    val isSelected = idx == selectedIndex
                    Surface(
                        onClick = { onSelect(username); onDismiss() },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).then(
                            if (isSelected) Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                RoundedCornerShape(8.dp)
                            ) else Modifier
                        ).height(32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Lucide.User,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(
                                    alpha = 0.6f
                                )
                            )
                            Text(
                                text = "@$username",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
