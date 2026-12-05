package io.rudione.chatone.presentation.profile

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.channel_page_calendar_expired
import chatone.composeapp.generated.resources.channel_page_calendar_month_empty
import chatone.composeapp.generated.resources.channel_page_stat_average
import chatone.composeapp.generated.resources.channel_page_stat_hours
import chatone.composeapp.generated.resources.channel_page_stat_streams
import chatone.composeapp.generated.resources.channel_page_stat_top_category
import chatone.composeapp.generated.resources.channel_page_weekdays_short
import chatone.composeapp.generated.resources.profile_archive_months
import io.rudione.chatone.domain.profile.StreamMonth
import io.rudione.chatone.presentation.components.expressive.expressiveGlass
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

private val CellGap = 4.dp
private const val CELL_RATIO = 1.2f
private const val NO_VALUE = "—"

@Composable
internal fun StreamMonthCard(
    month: StreamMonth,
    today: LocalDate,
    maxPerDay: Int,
    selected: LocalDate?,
    onSelect: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(monthTitle(month.firstDay), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        WeekdayRow()
        Box {
            MonthGrid(month, today, maxPerDay, selected, onSelect)
            if (month.totalStreams == 0) {
                Text(
                    stringResource(if (month.expired) Res.string.channel_page_calendar_expired else Res.string.channel_page_calendar_month_empty),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp)
                        .expressiveGlass(RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
        MonthStats(month)
    }
}

@Composable
private fun WeekdayRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
        stringArrayResource(Res.array.channel_page_weekdays_short).forEach { day ->
            Text(
                day,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MonthGrid(month: StreamMonth, today: LocalDate, maxPerDay: Int, selected: LocalDate?, onSelect: (LocalDate?) -> Unit) {
    val dimmed = month.totalStreams == 0
    Column(
        verticalArrangement = Arrangement.spacedBy(CellGap),
        modifier = Modifier.graphicsLayer { alpha = if (dimmed) 0.45f else 1f }
    ) {
        repeat(StreamMonth.GRID_WEEKS) { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                repeat(DAYS_IN_WEEK) { weekday ->
                    val date = month.dateAt(week * DAYS_IN_WEEK + weekday)
                    Box(Modifier.weight(1f).aspectRatio(CELL_RATIO)) {
                        if (date != null) {
                            DayCell(
                                day = date.day,
                                count = month.days[date]?.size ?: 0,
                                max = maxPerDay,
                                future = date > today,
                                today = date == today,
                                selected = date == selected,
                                onClick = { onSelect(if (selected == date) null else date) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: Int, count: Int, max: Int, future: Boolean, today: Boolean, selected: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (selected) 1.12f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dayScale"
    )
    val scheme = MaterialTheme.colorScheme
    val level = count.toFloat() / max.coerceAtLeast(1)
    val fill = when {
        future -> Color.Transparent
        count == 0 -> scheme.onSurface.copy(alpha = 0.06f)
        else -> streamHeat(scheme.primary, level)
    }
    val label = when {
        future -> scheme.onSurface.copy(alpha = 0.3f)
        count > 0 && level >= STRONG_LEVEL -> scheme.onPrimary
        count > 0 -> scheme.onSurface
        else -> scheme.onSurfaceVariant
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill)
            .then(
                when {
                    selected -> Modifier.border(2.dp, scheme.onSurface, shape)
                    today -> Modifier.border(1.5.dp, scheme.primary, shape)
                    else -> Modifier
                }
            )
            .clickable(enabled = count > 0, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            day.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (count > 0 || today) FontWeight.Bold else FontWeight.Normal,
            color = label
        )
    }
}

@Composable
private fun MonthStats(month: StreamMonth) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        StatTile(stringResource(Res.string.channel_page_stat_streams), month.totalStreams.toString(), Modifier.weight(1f))
        StatTile(stringResource(Res.string.channel_page_stat_hours), formatHours(month.totalSeconds), Modifier.weight(1f))
        StatTile(
            stringResource(Res.string.channel_page_stat_average),
            if (month.totalStreams == 0) NO_VALUE else formatDuration(month.averageSeconds.toInt()),
            Modifier.weight(1f)
        )
    }
    StatTile(stringResource(Res.string.channel_page_stat_top_category), month.topCategory ?: NO_VALUE, Modifier.fillMaxWidth())
}

@Composable
private fun StatTile(caption: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun monthTitle(firstDay: LocalDate): String {
    val name = stringArrayResource(Res.array.profile_archive_months).getOrElse(firstDay.month.ordinal) { (firstDay.month.ordinal + 1).toString() }
    return "$name ${firstDay.year}"
}

internal fun streamHeat(accent: Color, level: Float): Color =
    lerp(accent.copy(alpha = 0.35f), accent, level.coerceIn(0f, 1f))

private const val DAYS_IN_WEEK = 7
private const val STRONG_LEVEL = 0.6f
