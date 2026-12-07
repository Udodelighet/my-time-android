package ru.mytime.android.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class Period(val title: String) {
    DAY("День"), WEEK("Неделя"), MONTH("Месяц");

    fun firstDay(date: LocalDate): LocalDate = when (this) {
        DAY -> date
        WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MONTH -> date.withDayOfMonth(1)
    }

    fun move(date: LocalDate, offset: Long): LocalDate = when (this) {
        DAY -> date.plusDays(offset)
        WEEK -> date.plusWeeks(offset)
        MONTH -> date.plusMonths(offset)
    }
}

fun LocalDate.startMillis(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()

fun dayRange(date: LocalDate, zone: ZoneId, cutoff: Long = Long.MAX_VALUE): TimeRange {
    val start = date.startMillis(zone)
    return TimeRange(start, minOf(date.plusDays(1).startMillis(zone), cutoff).coerceAtLeast(start))
}

fun formatTime(millis: Long): String {
    val minutes = millis / 60_000
    if (millis in 1..59_999) return "< 1 мин"
    val hours = minutes / 60
    return if (hours > 0) "${hours} ч ${minutes % 60} мин" else "${minutes} мин"
}
