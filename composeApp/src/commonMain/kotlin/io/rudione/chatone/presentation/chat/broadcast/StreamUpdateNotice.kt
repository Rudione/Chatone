package io.rudione.chatone.presentation.chat.broadcast

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_update_header
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.icons.lucide.ChevronDown
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.RadioTower
import io.rudione.chatone.presentation.chat.NoticeBar
import io.rudione.chatone.presentation.chat.components.LiquidGlassRichTooltipBox
import io.rudione.chatone.presentation.chat.resolvedChatFontSizeOf
import io.rudione.chatone.presentation.chat.rememberNoticeEntrance
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.motion.bump
import io.rudione.chatone.presentation.components.motion.easeOutCubic
import io.rudione.chatone.presentation.components.motion.window
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StreamUpdateNotice(message: DisplayMessage.StreamUpdateMsg, chatFontSizeSp: Float) {
    if (message.changes.isEmpty()) return
    val fontSize = (resolvedChatFontSizeOf(chatFontSizeSp) * 0.9f).coerceAtLeast(11f)
    val still = LocalControlMotion.current == ControlMotion.Reduced
    val arrival = rememberNoticeEntrance(message.id, message.timestamp, !still, STREAM_UPDATE_ARRIVAL_MS, LinearEasing)
    val progress = remember(arrival) { { arrival?.value ?: 1f } }
    val settled by remember(arrival) { derivedStateOf { (arrival?.value ?: 1f) >= 1f } }
    var expanded by remember(message.id) { mutableStateOf(false) }
    val overflow = remember(message.id) { mutableStateMapOf<Int, Boolean>() }
    val truncated by remember(overflow) { derivedStateOf { overflow.values.any { it } } }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val hover = animateFloatAsState(if (hovered) 1f else 0f, tween(160), label = "streamUpdateHover")
    val description = stringResource(Res.string.stream_update_header)

    LiquidGlassRichTooltipBox(
        tooltipContent = { StreamUpdateDetails(message.changes, fontSize) },
        enabled = truncated && !expanded
    ) {
        val glyphSize = (fontSize * GLYPH_SCALE).dp
        val chevronSize = (fontSize * CHEVRON_SCALE).dp
        val leading = remember(glyphSize, progress) { RowEdge(glyphSize) { line -> BroadcastGlyph(glyphSize, progress, line) } }
        val trailing = remember(chevronSize, expanded) {
            RowEdge(chevronSize) { line -> ExpandChevron(expanded, hover::value, chevronSize, line) }
        }
        NoticeBar(
            accent = StreamUpdateAccent,
            leading = null,
            modifier = Modifier
                .semantics(mergeDescendants = true) { contentDescription = description }
                .clickable(interaction, indication = null, role = Role.Button) { expanded = !expanded }
                .pointerHoverIcon(PointerIcon.Hand)
                .animateContentSize(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)),
            decoration = Modifier.streamUpdateDecoration(progress, hover::value)
        ) {
            StreamUpdateRows(
                changes = message.changes,
                fontSize = fontSize,
                expanded = expanded,
                settled = settled,
                progress = progress,
                onTruncated = { index, cut -> if (overflow[index] != cut) overflow[index] = cut },
                leading = leading,
                trailing = trailing,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExpandChevron(expanded: Boolean, hover: () -> Float, size: Dp, modifier: Modifier) {
    val turn by animateFloatAsState(if (expanded) 180f else 0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium), label = "streamUpdateChevron")
    Icon(
        Lucide.ChevronDown,
        contentDescription = null,
        tint = StreamUpdateAccent,
        modifier = modifier.size(size).graphicsLayer {
            rotationZ = turn
            alpha = 0.45f + 0.55f * hover()
        }
    )
}

@Composable
private fun BroadcastGlyph(size: Dp, progress: () -> Float, modifier: Modifier) {
    Box(
        modifier
            .size(size)
            .drawBehind {
                val t = progress()
                if (t >= 1f) return@drawBehind
                val glow = bump(window(t, 0f, 0.55f))
                if (glow > 0f) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(StreamUpdateAccent.copy(alpha = 0.45f * glow), Color.Transparent),
                            center = center,
                            radius = this.size.minDimension
                        ),
                        radius = this.size.minDimension
                    )
                }
                val stroke = Stroke(1.3.dp.toPx())
                for (ring in 0 until WAVE_RINGS) {
                    val local = window(t, 0.04f + ring * WAVE_GAP, 0.58f + ring * WAVE_GAP)
                    if (local <= 0f || local >= 1f) continue
                    val radius = this.size.minDimension * (0.42f + 0.78f * easeOutCubic(local))
                    drawCircle(StreamUpdateAccent.copy(alpha = 0.6f * (1f - local)), radius, style = stroke)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Lucide.RadioTower,
            contentDescription = null,
            tint = StreamUpdateAccent,
            modifier = Modifier.size(size * 0.86f).graphicsLayer {
                val pop = bump(window(progress(), 0f, 0.4f))
                scaleX = 1f + 0.16f * pop
                scaleY = scaleX
            }
        )
    }
}

private fun Modifier.streamUpdateDecoration(progress: () -> Float, hover: () -> Float): Modifier = drawWithCache {
    val band = size.width / 3
    val sweep = Brush.horizontalGradient(
        listOf(Color.Transparent, StreamUpdateAccent.copy(alpha = 0.2f), Color.Transparent),
        startX = -band,
        endX = band
    )
    val hoverWash = StreamUpdateAccent.copy(alpha = 0.06f)
    onDrawWithContent {
        val lift = hover()
        if (lift > 0f) drawRect(hoverWash, alpha = lift)
        drawContent()
        val t = progress()
        if (t >= 1f) return@onDrawWithContent
        val phase = window(t, SWEEP_START, 1f)
        if (phase <= 0f || phase >= 1f) return@onDrawWithContent
        val x = -band + (size.width + band * 2) * easeOutCubic(phase)
        translate(left = x) { drawRect(sweep, topLeft = Offset(-band, 0f), size = size.copy(width = band * 2)) }
    }
}

private const val GLYPH_SCALE = 1.3f
private const val CHEVRON_SCALE = 0.95f
private const val WAVE_RINGS = 2
private const val WAVE_GAP = 0.2f
private const val SWEEP_START = 0.3f
