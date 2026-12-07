package ru.mytime.android.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.mytime.android.domain.Category
import ru.mytime.android.domain.Period
import ru.mytime.android.domain.SYSTEM_SURFACE
import ru.mytime.android.domain.TimeRange
import ru.mytime.android.domain.UsageSlice
import ru.mytime.android.domain.UsageTotals
import ru.mytime.android.domain.dayRange
import ru.mytime.android.domain.knownAppCategory
import ru.mytime.android.domain.startMillis
import ru.mytime.android.domain.summarize
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class AppTime(
    val packageName: String,
    val label: String,
    val category: Category,
    val defaultCategory: Category,
    val millis: Long,
)

data class DayTime(val day: LocalDate, val totals: UsageTotals)
data class HourTime(val hour: Int, val totals: UsageTotals)

data class Statistics(
    val today: LocalDate,
    val totals: UsageTotals,
    val days: List<DayTime>,
    val hours: List<HourTime>,
    val apps: List<AppTime>,
    val categories: Map<Category, Long>,
    val todayTotals: UsageTotals,
    val yesterdayTotals: UsageTotals,
    val updatedAt: Long?,
) {
    val averageDays get() = days.filter { it.day < today && it.totals.complete }
    val averageMillis get() = averageDays.takeIf { it.isNotEmpty() }?.let { complete ->
        complete.sumOf { it.totals.totalMillis } / complete.size
    }
}

class UsageRepository(
    private val database: UsageDatabase,
    private val catalog: AppCatalog,
) {
    private val dao = database.usage()
    val revisions = dao.observeState()

    suspend fun statistics(
        period: Period,
        anchor: LocalDate?,
        overrides: Map<String, Category>,
        packageName: String? = null,
    ): Statistics = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val start = period.firstDay(minOf(anchor ?: today, today))
        val calendarEnd = period.move(start, 1)
        val end = minOf(calendarEnd, today.plusDays(1))
        val yesterday = today.minusDays(1)
        val lower = minOf(start, yesterday).startMillis(zone)
        val (state, rows, unlocks, metadata) = database.withTransaction {
            Snapshot(dao.state(), dao.slices(lower, now), dao.unlocks(lower, now), dao.apps())
        }
        val fresh = (now - UsageImporter.DELIVERY_BUFFER).coerceIn(today.startMillis(zone), now)
        val cutoff = if (state != null && fresh - state.cursor in 0L..90_000L) state.cursor.coerceAtLeast(today.startMillis(zone)) else fresh
        val slices = rows.map { UsageSlice(TimeRange(it.start, it.end), it.owner) }
        val window = TimeRange(start.startMillis(zone), minOf(end.startMillis(zone), cutoff))

        fun totals(range: TimeRange): UsageTotals {
            val result = summarize(range, slices, unlocks, state?.sawKeyguard == true)
            if (packageName == null) return result
            return result.copy(millisByPackage = result.millisByPackage.filterKeys { it == packageName })
        }

        val aggregate = totals(window)
        val days = generateSequence(start) { it.plusDays(1) }.takeWhile { it < calendarEnd }.map {
            DayTime(it, totals(dayRange(it, zone, cutoff)))
        }.toList()
        val hours = if (period == Period.DAY) (0..20 step 4).map { hour ->
            val left = start.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
            val right = start.atStartOfDay().plusHours(hour + 4L).atZone(zone).toInstant().toEpochMilli()
            HourTime(hour, totals(TimeRange(left, minOf(right, window.end).coerceAtLeast(left))))
        } else emptyList()

        val known = metadata.associateBy { it.packageName }
        val appNames = if (packageName == null) aggregate.millisByPackage.keys else setOf(packageName)
        val apps = appNames.map { name ->
            val app = catalog.lookup(name, known[name])
            val category = Category.fromKey(app?.category)
            AppTime(name, app?.label ?: name, overrides[name] ?: category, category, aggregate.millisByPackage[name] ?: 0L)
        }.sortedWith(compareByDescending<AppTime> { it.millis }.thenBy { it.label })
        val categories = apps.groupBy { it.category }.mapValues { (_, entries) -> entries.sumOf { it.millis } }

        Statistics(
            today, aggregate, days, hours, apps, categories,
            totals(dayRange(today, zone, cutoff)), totals(dayRange(yesterday, zone)),
            state?.cursor?.takeIf { it <= now },
        )
    }

    suspend fun editableApps(overrides: Map<String, Category>): List<AppTime> = withContext(Dispatchers.IO) {
        (catalog.launcherApps() + dao.apps())
            .distinctBy { it.packageName }
            .filter { it.packageName != SYSTEM_SURFACE }
            .map {
                val default = knownAppCategory(it.packageName, it.label) ?: Category.fromKey(it.category)
                AppTime(it.packageName, it.label, overrides[it.packageName] ?: default, default, 0L)
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    private data class Snapshot(
        val state: ImportState?,
        val rows: List<RecordedSlice>,
        val unlocks: List<Long>,
        val apps: List<ObservedApp>,
    )
}

fun AppTime.hasEditableCategory() = packageName != SYSTEM_SURFACE
