package io.rudione.chatone.presentation.chat.notice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
internal data class NoticeInsets(val start: Dp, val end: Dp, val vertical: Dp)

@Immutable
internal data class NoticeSpacing(
    val regular: NoticeInsets,
    val compact: NoticeInsets,
    val compactBelow: Dp = 260.dp,
    val gap: Dp = 6.dp,
    val compactGap: Dp = 4.dp,
    val lineGap: Dp = 1.dp,
    val trailingMinScale: Float = 1f
)

@Composable
internal fun AdaptiveNoticeLayout(
    spacing: NoticeSpacing,
    leading: @Composable () -> Unit,
    headline: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    separator: @Composable () -> Unit = {},
    note: @Composable () -> Unit = {}
) {
    Layout(
        contents = listOf(leading, headline, separator, detail, trailing, note),
        modifier = modifier
    ) { slots, constraints ->
        val compact = constraints.hasBoundedWidth && constraints.maxWidth < spacing.compactBelow.roundToPx()
        val insets = if (compact) spacing.compact else spacing.regular
        val gap = (if (compact) spacing.compactGap else spacing.gap).roundToPx()
        val lineGap = spacing.lineGap.roundToPx()
        val padStart = insets.start.roundToPx()
        val padEnd = insets.end.roundToPx()
        val padV = insets.vertical.roundToPx()
        val leadM = slots[0].firstOrNull()
        val headM = slots[1].firstOrNull()
        val sepM = slots[2].firstOrNull()
        val detailM = slots[3].firstOrNull()
        val trailM = slots[4].firstOrNull()
        val noteM = slots[5].firstOrNull()

        val headWant = headM?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val sepWant = sepM?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val detailWant = detailM?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val bounded = constraints.hasBoundedWidth
        val outer = if (bounded) constraints.maxWidth else Int.MAX_VALUE / 4
        val inner = (outer - padStart - padEnd).coerceAtLeast(0)
        val loose = Constraints(maxWidth = inner)

        val leadP = leadM?.measure(loose)
        val lead = leadP?.let { it.width + gap } ?: 0
        val trailWant = trailM?.maxIntrinsicWidth(Constraints.Infinity)?.takeIf { it > 0 }
        val trailGap = if (trailWant != null) gap else 0
        val inlineWant = lead + headWant + sepWant + detailWant + (trailWant ?: 0) + trailGap
        val inline = !bounded || inlineWant <= inner

        val headP: Placeable?
        val sepP: Placeable?
        val detailP: Placeable?
        val trailP: Placeable?
        val firstRow: Int
        if (inline) {
            trailP = trailM?.measure(loose)
            headP = headM?.measure(Constraints(maxWidth = headWant.coerceAtMost(inner)))
            sepP = sepM?.measure(Constraints(maxWidth = sepWant))
            val used = lead + (headP?.width ?: 0) + (sepP?.width ?: 0) + (trailP?.width ?: 0) + trailGap
            detailP = detailM?.measure(Constraints(maxWidth = if (bounded) (inner - used).coerceAtLeast(0) else detailWant))
            firstRow = maxOf(leadP?.height ?: 0, headP?.height ?: 0, sepP?.height ?: 0, detailP?.height ?: 0, trailP?.height ?: 0)
        } else {
            val trailFloor = ((trailWant ?: 0) * spacing.trailingMinScale.coerceIn(0f, 1f)).toInt()
            val headRoom = (inner - lead - trailFloor - trailGap).coerceAtLeast(0)
            headP = headM?.measure(Constraints(maxWidth = minOf(headWant, headRoom)))
            val trailRoom = (inner - lead - (headP?.width ?: 0) - trailGap).coerceAtLeast(trailFloor)
            trailP = trailM?.measure(Constraints(maxWidth = minOf(trailWant ?: 0, trailRoom)))
            sepP = null
            detailP = detailM?.measure(Constraints(maxWidth = (inner - lead).coerceAtLeast(0)))
            firstRow = maxOf(leadP?.height ?: 0, headP?.height ?: 0, trailP?.height ?: 0)
        }
        val noteP = noteM?.measure(Constraints(maxWidth = (inner - lead).coerceAtLeast(0)))
        val detailRow = if (!inline && detailP != null && detailP.height > 0) detailP.height + lineGap else 0
        val noteRow = if (noteP != null && noteP.height > 0) noteP.height + lineGap else 0
        val contentHeight = firstRow + detailRow + noteRow
        val usedWidth = if (bounded) outer else padStart + padEnd + inlineWant
        val height = (contentHeight + padV * 2).coerceAtLeast(constraints.minHeight)
        val width = usedWidth.coerceAtLeast(constraints.minWidth)

        layout(width, height) {
            val top = padV
            fun center(placeable: Placeable?, x: Int) {
                placeable?.placeRelative(x, top + (firstRow - placeable.height) / 2)
            }
            center(leadP, padStart)
            var x = padStart + lead
            center(headP, x)
            x += headP?.width ?: 0
            if (inline) {
                center(sepP, x)
                x += sepP?.width ?: 0
                center(detailP, x)
            } else {
                detailP?.placeRelative(padStart + lead, top + firstRow + lineGap)
            }
            trailP?.let { center(it, width - padEnd - it.width) }
            noteP?.placeRelative(padStart + lead, top + firstRow + detailRow + lineGap)
        }
    }
}
