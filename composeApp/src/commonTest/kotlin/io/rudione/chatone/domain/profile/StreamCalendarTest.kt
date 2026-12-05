package io.rudione.chatone.domain.profile

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StreamCalendarTest {

    private val zone = TimeZone.UTC
    private val today = LocalDate(2026, 10, 28)

    private fun video(id: String, date: LocalDate, hours: Int, category: String, kind: VideoKind = VideoKind.ARCHIVE) = ChannelVideo(
        id = id,
        title = id,
        lengthSeconds = hours * 3600,
        views = 0,
        createdAtMs = date.atStartOfDayIn(zone).toEpochMilliseconds() + 3_600_000,
        thumbnailUrl = "",
        category = category,
        categoryArtUrl = "",
        kind = kind
    )

    @Test
    fun coversTwelveMonthsEndingWithTheCurrentOne() {
        val calendar = StreamCalendar.build(emptyList(), today, zone)
        assertEquals(StreamCalendar.MONTHS, calendar.months.size)
        assertEquals(LocalDate(2025, 11, 1), calendar.months.first().firstDay)
        assertEquals(LocalDate(2026, 10, 1), calendar.months.last().firstDay)
        assertNull(calendar.topCategory)
        assertTrue(calendar.months.dropLast(1).all { it.expired })
        assertFalse(calendar.months.last().expired)
    }

    @Test
    fun groupsArchivesPerDayAndSummarisesEachMonth() {
        val videos = listOf(
            video("a", today, 2, "Dota 2"),
            video("b", today, 4, "Dota 2"),
            video("c", LocalDate(2026, 10, 20), 3, "Just Chatting"),
            video("h", today, 1, "Dota 2", VideoKind.HIGHLIGHT),
            video("sep", LocalDate(2026, 9, 3), 5, "Minecraft"),
            video("old", LocalDate(2025, 1, 1), 1, "Minecraft")
        )
        val calendar = StreamCalendar.build(videos, today, zone)
        val october = calendar.months.last()
        assertEquals(listOf("a", "b"), october.days[today]?.map { it.id })
        assertEquals(3, october.totalStreams)
        assertEquals(9L * 3600, october.totalSeconds)
        assertEquals(3L * 3600, october.averageSeconds)
        assertEquals("Dota 2", october.topCategory)
        assertEquals(2, calendar.maxPerDay)
        val september = calendar.months[calendar.months.lastIndex - 1]
        assertEquals(1, september.totalStreams)
        assertTrue(calendar.months.none { it.expired })
        assertEquals(listOf("Dota 2", "Minecraft", "Just Chatting"), calendar.categories.map { it.name })
    }

    @Test
    fun monthsBeforeTheOldestRecordingAreExpired() {
        val videos = listOf(
            video("c", LocalDate(2026, 10, 20), 3, "Just Chatting"),
            video("d", LocalDate(2026, 9, 15), 2, "Just Chatting")
        )
        val calendar = StreamCalendar.build(videos, today, zone)
        assertFalse(calendar.months[calendar.months.lastIndex - 1].expired)
        assertTrue(calendar.months[calendar.months.lastIndex - 2].expired)
    }

    @Test
    fun gridCellsStartOnMonday() {
        val october = StreamCalendar.build(emptyList(), today, zone).months.last()
        assertEquals(3, october.leadingBlanks)
        assertNull(october.dateAt(2))
        assertEquals(LocalDate(2026, 10, 1), october.dateAt(3))
        assertEquals(LocalDate(2026, 10, 31), october.dateAt(33))
        assertNull(october.dateAt(34))
    }
}
