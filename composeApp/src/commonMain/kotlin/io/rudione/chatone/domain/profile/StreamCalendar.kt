package io.rudione.chatone.domain.profile

import androidx.compose.runtime.Immutable
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

@Immutable
data class StreamMonth(
    val firstDay: LocalDate,
    val length: Int,
    val days: Map<LocalDate, List<ChannelVideo>>,
    val totalStreams: Int,
    val totalSeconds: Long,
    val topCategory: String?,
    val expired: Boolean
) {
    val leadingBlanks: Int get() = firstDay.dayOfWeek.isoDayNumber - 1
    val averageSeconds: Long get() = if (totalStreams == 0) 0 else totalSeconds / totalStreams
    val latestDay: LocalDate? get() = days.keys.maxOrNull()

    fun dateAt(cell: Int): LocalDate? {
        val day = cell - leadingBlanks + 1
        return if (day in 1..length) LocalDate(firstDay.year, firstDay.month, day) else null
    }

    fun contains(date: LocalDate): Boolean = date.year == firstDay.year && date.month == firstDay.month

    companion object {
        const val GRID_WEEKS = 6
    }
}

@Immutable
data class StreamCalendar(
    val today: LocalDate,
    val months: List<StreamMonth>,
    val categories: List<CategoryShare>
) {
    val topCategory: String? get() = categories.firstOrNull()?.name
    val maxPerDay: Int get() = months.maxOfOrNull { month -> month.days.values.maxOfOrNull { it.size } ?: 0 } ?: 0

    companion object {
        const val MONTHS = 12

        fun windowStart(today: LocalDate): LocalDate =
            LocalDate(today.year, today.month, 1).minus(MONTHS - 1, DateTimeUnit.MONTH)

        fun build(videos: List<ChannelVideo>, today: LocalDate, zone: TimeZone): StreamCalendar {
            val start = windowStart(today)
            val archives = videos.filter { it.kind == VideoKind.ARCHIVE }
            val dated = archives.mapNotNull { video ->
                video.createdAtMs?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(zone).date to video }
            }
            val horizon = dated.minOfOrNull { it.first } ?: today
            val byDay = dated
                .filter { (date, _) -> date in start..today }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, list) -> list.sortedBy { it.createdAtMs } }
            val categories = archives
                .filter { it.category.isNotBlank() }
                .groupBy { it.category }
                .map { (name, list) -> CategoryShare(name, list.firstOrNull { it.categoryArtUrl.isNotBlank() }?.categoryArtUrl.orEmpty(), list.size) }
                .sortedByDescending { it.streams }
            return StreamCalendar(
                today = today,
                months = (0 until MONTHS).map { month(start.plus(it, DateTimeUnit.MONTH), byDay, horizon) },
                categories = categories
            )
        }

        private fun month(first: LocalDate, byDay: Map<LocalDate, List<ChannelVideo>>, horizon: LocalDate): StreamMonth {
            val last = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
            val days = byDay.filterKeys { it in first..last }
            val videos = days.values.flatten()
            val top = videos.filter { it.category.isNotBlank() }
                .groupingBy { it.category }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
            return StreamMonth(
                firstDay = first,
                length = last.day,
                days = days,
                totalStreams = videos.size,
                totalSeconds = videos.sumOf { it.lengthSeconds.toLong() },
                topCategory = top,
                expired = last < horizon
            )
        }
    }
}
