package io.rudione.chatone.presentation.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.channel_page_calendar_hint
import chatone.composeapp.generated.resources.channel_page_calendar_less
import chatone.composeapp.generated.resources.channel_page_calendar_more
import chatone.composeapp.generated.resources.channel_page_calendar_title
import chatone.composeapp.generated.resources.channel_page_day_streams
import chatone.composeapp.generated.resources.channel_page_views
import io.rudione.chatone.domain.profile.ChannelVideo
import io.rudione.chatone.domain.profile.StreamCalendar
import io.rudione.chatone.presentation.chat.compactCount
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

@Composable
internal fun StreamCalendarCard(calendar: StreamCalendar, onOpenVideo: (ChannelVideo) -> Unit, modifier: Modifier = Modifier) {
    val months = calendar.months
    val pager = rememberPagerState(initialPage = months.lastIndex) { months.size }
    var selected by remember { mutableStateOf(months.lastOrNull()?.latestDay) }
    LaunchedEffect(pager.settledPage, calendar) {
        val month = months.getOrNull(pager.settledPage) ?: return@LaunchedEffect
        if (selected?.let(month::contains) != true) selected = month.latestDay
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(Res.string.channel_page_calendar_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(Res.string.channel_page_calendar_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalPager(
            state = pager,
            pageSpacing = 10.dp,
            contentPadding = PaddingValues(horizontal = 14.dp),
            verticalAlignment = Alignment.Top,
            key = { months[it].firstDay.toEpochDays() },
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            StreamMonthCard(
                month = months[page],
                today = calendar.today,
                maxPerDay = calendar.maxPerDay,
                selected = selected,
                onSelect = { selected = it }
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            PageDots(count = months.size, current = pager.currentPage, modifier = Modifier.weight(1f))
            Legend()
        }
        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                (fadeIn(tween(180)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow))) togetherWith
                    (fadeOut(tween(100)) + shrinkVertically(tween(160)))
            },
            label = "calendarDay"
        ) { date ->
            val videos = date?.let { day -> months.firstOrNull { it.contains(day) }?.days?.get(day) }.orEmpty()
            if (date != null && videos.isNotEmpty()) DayStreams(date, videos, onOpenVideo)
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            val active = index == current
            val width by animateDpAsState(if (active) 14.dp else 5.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "monthDot")
            Box(
                Modifier.width(width).height(5.dp).clip(CircleShape).background(
                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                )
            )
        }
    }
}

@Composable
private fun Legend() {
    val accent = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(Res.string.channel_page_calendar_less), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LegendLevels.forEach { level ->
            Box(
                Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(
                    if (level == 0f) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f) else streamHeat(accent, level)
                )
            )
        }
        Text(stringResource(Res.string.channel_page_calendar_more), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayStreams(date: LocalDate, videos: List<ChannelVideo>, onOpenVideo: (ChannelVideo) -> Unit) {
    val zone = TimeZone.currentSystemDefault()
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            pluralStringResource(Res.plurals.channel_page_day_streams, videos.size, formatDay(date), videos.size),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        videos.forEach { video ->
            val time = video.createdAtMs?.let {
                val local = Instant.fromEpochMilliseconds(it).toLocalDateTime(zone)
                "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
            }
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onOpenVideo(video) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(video.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(time, video.category.takeIf { it.isNotBlank() }, stringResource(Res.string.channel_page_views, compactCount(video.views))).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(formatDuration(video.lengthSeconds), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private val LegendLevels = listOf(0f, 0.34f, 0.67f, 1f)

internal fun formatDay(date: LocalDate): String {
    val day = date.day.toString().padStart(2, '0')
    val month = (date.month.ordinal + 1).toString().padStart(2, '0')
    return "$day.$month.${date.year}"
}
