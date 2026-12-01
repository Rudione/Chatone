package io.rudione.chatone.presentation.chat.broadcast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.broadcast.BroadcastCategoryRef
import io.rudione.chatone.domain.broadcast.BroadcastChange
import io.rudione.chatone.icons.lucide.Gamepad2
import io.rudione.chatone.icons.lucide.Languages
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Tag
import io.rudione.chatone.icons.lucide.Type
import io.rudione.chatone.util.link.TwitchLinks
import org.jetbrains.compose.resources.stringResource

private const val LABEL_SCALE = 0.8f
private const val LABEL_GAP_DP = 7
private const val COMPACT_LABEL_SHARE = 0.3f
private const val ICON_SCALE = 1.05f
private const val LINE_CENTER_SHARE = 0.36f
private const val EDGE_GAP_DP = 6

@Immutable
internal class RowEdge(val width: Dp, val content: @Composable (Modifier) -> Unit)

@Composable
internal fun StreamUpdateRows(
    changes: List<BroadcastChange>,
    fontSize: Float,
    expanded: Boolean,
    settled: Boolean,
    progress: () -> Float,
    onTruncated: (Int, Boolean) -> Unit,
    leading: RowEdge,
    trailing: RowEdge,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val labelStyle = remember(fontSize) {
        TextStyle(fontSize = (fontSize * LABEL_SCALE).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, color = StreamUpdateAccent)
    }
    val valueStyle = remember(fontSize, scheme.onSurface) {
        TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface)
    }
    val labels = changes.map { stringResource(it.labelRes()) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = remember(labels, labelStyle, density) {
        with(density) { (labels.maxOfOrNull { measurer.measure(it, labelStyle).size.width } ?: 0).toDp() }
    }
    val lineCenter = remember(fontSize, density) { with(density) { (fontSize * LINE_CENTER_SHARE).sp.roundToPx() } }
    BoxWithConstraints(modifier) {
        val compact = labelWidth > maxWidth * COMPACT_LABEL_SHARE
        val iconSize = (fontSize * ICON_SCALE).dp
        Column(Modifier.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(if (expanded) 5.dp else 1.dp)) {
            changes.forEachIndexed { index, change ->
                val timing = remember(index) { RowTiming.forRow(index) }
                Row {
                    if (index == 0) leading.content(lineAligned(lineCenter)) else Spacer(Modifier.width(leading.width))
                    Spacer(Modifier.width(EDGE_GAP_DP.dp))
                    Row(Modifier.weight(1f).alignByBaseline().rowReveal(progress, timing)) {
                        if (compact) {
                            Icon(
                                change.icon(),
                                contentDescription = labels[index],
                                tint = StreamUpdateAccent,
                                modifier = Modifier.size(iconSize).then(lineAligned(lineCenter))
                            )
                        } else {
                            Text(labels[index], style = labelStyle, maxLines = 1, modifier = Modifier.width(labelWidth).alignByBaseline())
                        }
                        Spacer(Modifier.width(LABEL_GAP_DP.dp))
                        Box(Modifier.weight(1f).alignByBaseline()) {
                            ChangeValue(
                                change = change,
                                style = valueStyle,
                                fontSize = fontSize,
                                expanded = expanded,
                                settled = settled,
                                progress = progress,
                                timing = timing,
                                onLayout = { onTruncated(index, it.hasVisualOverflow) }
                            )
                        }
                    }
                    Spacer(Modifier.width(EDGE_GAP_DP.dp))
                    if (index == 0) trailing.content(lineAligned(lineCenter)) else Spacer(Modifier.width(trailing.width))
                }
            }
        }
    }
}

private fun RowScope.lineAligned(lineCenter: Int): Modifier = Modifier.alignBy { it.measuredHeight / 2 + lineCenter }

private fun BroadcastChange.icon(): ImageVector = when (this) {
    is BroadcastChange.Title -> Lucide.Type
    is BroadcastChange.Category -> Lucide.Gamepad2
    is BroadcastChange.Tags -> Lucide.Tag
    is BroadcastChange.Language -> Lucide.Languages
}

@Composable
private fun ChangeValue(
    change: BroadcastChange,
    style: TextStyle,
    fontSize: Float,
    expanded: Boolean,
    settled: Boolean,
    progress: () -> Float,
    timing: RowTiming,
    onLayout: (TextLayoutResult) -> Unit
) {
    when (change) {
        is BroadcastChange.Title -> SwapValue(change.before, change.after, style, fontSize, expanded, settled, progress, timing, onLayout)
        is BroadcastChange.Language -> SwapValue(
            languageName(change.before), languageName(change.after), style, fontSize, expanded, settled, progress, timing, onLayout
        )
        is BroadcastChange.Category -> CategoryValue(change, style, fontSize, expanded, settled, progress, timing, onLayout)
        is BroadcastChange.Tags -> Text(
            tagsLine(change, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)),
            style = style,
            maxLines = if (expanded) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = onLayout
        )
    }
}

@Composable
private fun SwapValue(
    before: String,
    after: String,
    style: TextStyle,
    fontSize: Float,
    expanded: Boolean,
    settled: Boolean,
    progress: () -> Float,
    timing: RowTiming,
    onLayout: (TextLayoutResult) -> Unit
) {
    if (expanded) {
        Column {
            Text(after, style = style, onTextLayout = onLayout)
            WasLine(before, fontSize)
        }
        return
    }
    val strike = MaterialTheme.colorScheme.onSurfaceVariant
    RollingSwap(
        progress = progress,
        timing = timing,
        settled = settled,
        old = { layer ->
            Text(
                before,
                style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = layer.animatedStrike(strike, progress, timing)
            )
        },
        new = { layer ->
            Text(after, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, onTextLayout = onLayout, modifier = layer)
        }
    )
}

@Composable
private fun CategoryValue(
    change: BroadcastChange.Category,
    style: TextStyle,
    fontSize: Float,
    expanded: Boolean,
    settled: Boolean,
    progress: () -> Float,
    timing: RowTiming,
    onLayout: (TextLayoutResult) -> Unit
) {
    val afterName = categoryName(change.after)
    val beforeName = categoryName(change.before)
    if (expanded) {
        Column {
            CategoryLine(change.after, afterName, style, fontSize, maxLines = Int.MAX_VALUE, onLayout = onLayout)
            WasLine(beforeName, fontSize, Modifier.padding(start = artWidth(fontSize) + 5.dp))
        }
        return
    }
    val strike = MaterialTheme.colorScheme.onSurfaceVariant
    RollingSwap(
        progress = progress,
        timing = timing,
        settled = settled,
        old = { layer ->
            CategoryLine(
                change.before,
                beforeName,
                style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                fontSize,
                maxLines = 1,
                modifier = layer,
                textModifier = Modifier.animatedStrike(strike, progress, timing)
            )
        },
        new = { layer -> CategoryLine(change.after, afterName, style, fontSize, maxLines = 1, modifier = layer, onLayout = onLayout) }
    )
}

@Composable
private fun CategoryLine(
    category: BroadcastCategoryRef,
    name: String,
    style: TextStyle,
    fontSize: Float,
    maxLines: Int,
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
    onLayout: (TextLayoutResult) -> Unit = {}
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CategoryArt(category, fontSize)
        Spacer(Modifier.width(5.dp))
        Text(name, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, onTextLayout = onLayout, modifier = textModifier)
    }
}

@Composable
private fun CategoryArt(category: BroadcastCategoryRef, fontSize: Float) {
    val height = (fontSize * ART_HEIGHT_SCALE).dp
    Box(
        Modifier
            .size(artWidth(fontSize), height)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        val url = TwitchLinks.boxArtUrl(category.id)
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

private fun artWidth(fontSize: Float) = (fontSize * ART_HEIGHT_SCALE * ART_RATIO).dp

private const val ART_HEIGHT_SCALE = 1.4f
private const val ART_RATIO = 0.72f
