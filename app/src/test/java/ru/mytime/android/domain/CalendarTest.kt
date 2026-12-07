package ru.mytime.android.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarTest {
    @Test
    fun calendarDaysFollowDstAndRebinWithTimeZone() {
        val berlin = ZoneId.of("Europe/Berlin")
        val spring = LocalDate.of(2026, 3, 29)
        val autumn = LocalDate.of(2026, 10, 25)
        assertEquals(23 * 3_600_000L, dayRange(spring, berlin).duration)
        assertEquals(25 * 3_600_000L, dayRange(autumn, berlin).duration)
        val time = spring.startMillis(ZoneOffset.UTC) - 30 * 60_000
        val slice = UsageSlice(TimeRange(time, time + 60 * 60_000), "one")
        assertEquals(60 * 60_000L, summarize(dayRange(spring, berlin), listOf(slice)).totalMillis)
        assertEquals(30 * 60_000L, summarize(dayRange(spring, ZoneOffset.UTC), listOf(slice)).totalMillis)
        assertFalse(summarize(dayRange(spring, berlin), listOf(slice)).complete)
    }

    @Test
    fun weeksStartOnMondayAndMonthsUseCalendarLengths() {
        val date = LocalDate.of(2026, 3, 1)
        assertEquals(LocalDate.of(2026, 2, 23), Period.WEEK.firstDay(date))
        assertEquals(LocalDate.of(2026, 4, 1), Period.MONTH.move(Period.MONTH.firstDay(date), 1))
        assertEquals(LocalDate.of(2026, 2, 28), Period.DAY.move(date, -1))
    }

    @Test
    fun formatsSubMinuteAndWholeMinutesDifferently() {
        assertEquals("0 мин", formatTime(0))
        assertEquals("< 1 мин", formatTime(1799))
        assertEquals("2 ч 18 мин", formatTime(138 * 60_000L))
    }
}
