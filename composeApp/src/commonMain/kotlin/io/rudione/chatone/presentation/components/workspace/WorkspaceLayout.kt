package io.rudione.chatone.presentation.components.workspace

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.ui_close
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneButton
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.expressive.ScallopBadge
import io.rudione.chatone.util.system.isDesktopPlatform
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private val CardShape = RoundedCornerShape(16.dp)

@Composable
fun WorkspaceHeader(
    title: String,
    subtitle: String?,
    liveKey: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: @Composable ColumnScope.() -> Unit = {}
) {
    Column(modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LiveDot(pulseKey = liveKey)
                }
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            actions()
            ChatoneIconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Lucide.X, stringResource(Res.string.ui_close), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        bottom()
    }
}

@Composable
fun SelectableCard(
    selected: Boolean,
    fresh: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val container = animateColorAsState(
        when {
            selected -> scheme.primary.copy(alpha = 0.14f).compositeOver(scheme.surfaceContainer)
            hovered -> scheme.surfaceContainerHigh
            else -> scheme.surfaceContainer
        },
        tween(180),
        label = "selectableFill"
    )
    val selection = animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "selectableBar")
    val glow = remember { Animatable(0f) }
    LaunchedEffect(fresh) {
        if (!fresh) {
            glow.animateTo(0f, tween(600))
            return@LaunchedEffect
        }
        repeat(3) {
            glow.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            glow.animateTo(0.35f, tween(520, easing = FastOutSlowInEasing))
        }
    }
    val accent = scheme.primary
    val outline = scheme.outlineVariant
    Box(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .drawBehind {
                drawRect(container.value)
                val bar = selection.value
                if (bar > 0f) {
                    drawRoundRect(accent.copy(alpha = bar), size = Size(4.dp.toPx() * bar, size.height), cornerRadius = CornerRadius(2.dp.toPx()))
                }
            }
            .animatedBorder(1.dp, CardShape) {
                val shine = glow.value
                if (shine > 0f) accent.copy(alpha = 0.25f + 0.6f * shine) else outline.copy(alpha = 0.35f + 0.3f * selection.value)
            }
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        content = content
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .animatedBorder(1.dp, CardShape) { accent.copy(alpha = 0.10f) }
            .padding(vertical = 8.dp)
    ) {
        if (title != null) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) Icon(icon, null, Modifier.size(14.dp), tint = accent)
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                trailing()
            }
        }
        content()
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    hint: String? = null,
    action: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ScallopBadge(icon = icon, size = 88.dp, animated = !isDesktopPlatform)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        if (hint != null) {
            Spacer(Modifier.height(4.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        if (action != null) {
            Spacer(Modifier.height(14.dp))
            ChatoneButton(text = action.first, onClick = action.second, tone = ChatoneButtonTone.Neutral)
        }
    }
}

@Composable
fun QuickChip(text: String, selected: Boolean, enabled: Boolean = true, trailingIcon: ImageVector? = null, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val fill = animateColorAsState(
        if (selected) primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        tween(160),
        label = "quickChipFill"
    )
    val content = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .drawBehind { drawRect(fill.value) }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
        if (trailingIcon != null) Icon(trailingIcon, null, Modifier.size(12.dp), tint = content)
    }
}

enum class ToastTone { SUCCESS, NEUTRAL, ERROR }

class WorkspaceToast(val text: String, val tone: ToastTone)

@Composable
fun WorkspaceToastHost(toast: WorkspaceToast?, onShown: () -> Unit, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf<WorkspaceToast?>(null) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(toast) {
        val next = toast ?: return@LaunchedEffect
        if (shown != null) appear.animateTo(0f, tween(140))
        shown = next
        appear.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
        delay(TOAST_MS)
        appear.animateTo(0f, tween(220))
        shown = null
        onShown()
    }
    val current = shown ?: return
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (current.tone) {
        ToastTone.SUCCESS -> Color(0xFF1F3B2A) to Color(0xFF7EE2A0)
        ToastTone.NEUTRAL -> scheme.surfaceContainerHighest to scheme.onSurface
        ToastTone.ERROR -> scheme.errorContainer to scheme.onErrorContainer
    }
    Box(
        modifier
            .padding(bottom = 20.dp, start = 16.dp, end = 16.dp)
            .graphicsLayer {
                val t = appear.value
                alpha = t.coerceIn(0f, 1f)
                translationY = (1f - t) * 24.dp.toPx()
                scaleX = 0.92f + 0.08f * t
                scaleY = scaleX
            }
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(current.text, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private const val TOAST_MS = 2_600L
