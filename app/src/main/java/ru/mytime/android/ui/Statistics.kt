package ru.mytime.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import ru.mytime.android.MainState
import ru.mytime.android.R
import ru.mytime.android.data.AppCatalog
import ru.mytime.android.data.AppTime
import ru.mytime.android.data.Statistics
import ru.mytime.android.categoryIcon
import ru.mytime.android.domain.Category
import ru.mytime.android.domain.Period
import ru.mytime.android.domain.UsageTotals
import ru.mytime.android.domain.formatTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun HeadlineCard(state: MainState, isDetail: Boolean, retry: () -> Unit) {
    val stats = state.statistics
    val current = state.selection.period == Period.DAY &&
        (state.selection.date == null || state.selection.date == stats?.today)
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    val gradient = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surface))
    BoxWithConstraints(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(gradient)) {
        val numberStyle = if (maxWidth < 325.dp || LocalDensity.current.fontScale > 1.2f) {
            MaterialTheme.typography.displayMedium
        } else MaterialTheme.typography.displayLarge
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(if (isDetail) "Время в приложении" else "Экранное время", style = MaterialTheme.typography.titleMedium, color = color)
            val value = when {
                state.readError -> "Нет данных"
                stats == null || state.refreshing && !stats.totals.available -> "Загружаем…"
                !stats.totals.hasDisplayableTotal -> "Нет данных"
                else -> formatTime(stats.totals.totalMillis)
            }
            Text(value, style = numberStyle, color = MaterialTheme.colorScheme.onSurface)
            if (state.readError) {
                Text("Не удалось прочитать статистику.", style = MaterialTheme.typography.bodyMedium, color = color)
                TextButton(onClick = retry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Обновить") }
            } else {
                val note = when {
                    current && stats?.totals?.available == true && !stats.totals.complete -> "Сегодня ещё идёт · данные за часть дня"
                    stats?.totals?.available == true && !stats.totals.complete -> "Данные за часть периода"
                    !state.allowed -> "Доступ выключен"
                    stats?.totals?.available == false && !state.refreshing -> "Записи пока недоступны"
                    current -> "Сегодня · день ещё идёт"
                    else -> null
                }
                note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = color) }
                if (state.selection.period != Period.DAY && stats != null) {
                    val average = stats.averageMillis?.let(::formatTime) ?: "Нет данных"
                    val label = if (state.selection.period == Period.WEEK) "Среднее за неделю" else "Среднее за месяц"
                    Text("$label · $average", style = MaterialTheme.typography.titleMedium, color = color)
                    if (stats.averageDays.isNotEmpty()) {
                        Text("Дней с полными записями: ${stats.averageDays.size}", style = MaterialTheme.typography.bodySmall, color = color)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ComparisonCard(today: UsageTotals?, yesterday: UsageTotals?) {
    Panel {
        Heading("Сегодня и вчера")
        val todayValue = today.describe()
        val yesterdayValue = yesterday.describe()
        if (LocalDensity.current.fontScale > 1.4f) {
            ComparisonValue("Сегодня · пока", todayValue, Modifier)
            ComparisonValue("Вчера", yesterdayValue, Modifier)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ComparisonValue("Сегодня · пока", todayValue, Modifier.weight(1f))
                ComparisonValue("Вчера", yesterdayValue, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ComparisonValue(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

private fun UsageTotals?.describe(): String = when {
    this == null || !hasDisplayableTotal -> "Нет данных"
    !complete -> "${formatTime(totalMillis)} · часть дня"
    else -> formatTime(totalMillis)
}

private data class Bar(
    val shortLabel: String,
    val label: String,
    val time: UsageTotals,
    val current: Boolean,
    val future: Boolean,
) {
    val value get() = when {
        future -> "Ещё впереди"
        !time.hasDisplayableTotal -> "Нет данных"
        else -> formatTime(time.totalMillis)
    }

    val note get() = when {
        future -> null
        current && !time.complete && time.hasDisplayableTotal -> "Ещё идёт · неполные записи"
        current -> "Ещё идёт"
        time.hasDisplayableTotal && !time.complete -> "Неполные записи"
        else -> null
    }
}

@Composable
internal fun UsageChart(stats: Statistics, period: Period, selection: LocalDate, packageName: String?) {
    val ru = Locale.forLanguageTag("ru-RU")
    val actualSelection = minOf(selection, stats.today)
    val today = actualSelection == stats.today
    val currentHour = LocalTime.now().hour
    val bars = if (period == Period.DAY) {
        stats.hours.map { bin ->
            val start = bin.hour.toString().padStart(2, '0')
            val end = (bin.hour + 4).toString().padStart(2, '0')
            Bar(start, "$start:00–$end:00", bin.totals,
                today && currentHour in bin.hour until bin.hour + 4, today && bin.hour > currentHour)
        }
    } else {
        stats.days.map { day ->
            val shortLabel = if (period == Period.WEEK) day.day.format(DateTimeFormatter.ofPattern("EE", ru)).trimEnd('.')
                else day.day.dayOfMonth.toString()
            val label = day.day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", ru))
                .replaceFirstChar { it.titlecase(ru) }
            Bar(shortLabel, label, day.totals, day.day == stats.today, day.day > stats.today)
        }
    }
    if (bars.isEmpty()) return
    val chartStart = stats.days.firstOrNull()?.day ?: actualSelection
    key(period, chartStart, packageName) {
        var selectedIndex by rememberSaveable { mutableIntStateOf(-1) }
        var hoveredIndex by remember { mutableIntStateOf(-1) }
        val visibleIndex = if (hoveredIndex >= 0) hoveredIndex else selectedIndex
        val chosen = bars.getOrNull(visibleIndex)
        Box(Modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = Alignment.CenterStart) {
            if (chosen == null) {
                Text(
                    when (period) {
                        Period.DAY -> "Коснись столбика, чтобы увидеть время за интервал."
                        Period.WEEK -> "Коснись столбика, чтобы увидеть время за день."
                        Period.MONTH -> "Листай график вбок и коснись нужного дня."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column {
                    Text(chosen.label, style = MaterialTheme.typography.labelLarge)
                    Text(chosen.value, style = MaterialTheme.typography.titleLarge)
                    chosen.note?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        val color = MaterialTheme.colorScheme.primary
        val grid = MaterialTheme.colorScheme.outlineVariant
        val maximum = bars.maxOf { it.time.totalMillis }.coerceAtLeast(1L)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxOf(maxWidth, 48.dp * bars.size)
            Row(
                Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
            ) {
                bars.forEachIndexed { index, bar ->
                    val interaction = remember { MutableInteractionSource() }
                    val hovered by interaction.collectIsHoveredAsState()
                    LaunchedEffect(hovered) {
                        if (hovered) hoveredIndex = index
                        else if (hoveredIndex == index) hoveredIndex = -1
                    }
                    val highlighted = visibleIndex == index
                    val highlight = MaterialTheme.colorScheme.primaryContainer
                    Column(
                        Modifier.width(width / bars.size)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (highlighted) highlight else Color.Transparent)
                            .semantics {
                                contentDescription = listOfNotNull(bar.label, bar.value, bar.note).joinToString(", ")
                            }
                            .hoverable(interaction)
                            .selectable(
                                selected = selectedIndex == index,
                                role = Role.Button,
                                onClick = { selectedIndex = index },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.fillMaxWidth().height(100.dp)) {
                            for (step in 0..3) {
                                val y = (size.height - 1f) * step / 3
                                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                            }
                            if (!bar.future) {
                                val inset = 3.dp.toPx()
                                val barWidth = size.width - 2 * inset
                                val height = if (bar.time.hasDisplayableTotal) {
                                    (size.height * (bar.time.totalMillis.toDouble() / maximum).toFloat()).coerceAtLeast(3.dp.toPx())
                                } else 4.dp.toPx()
                                val corner = CornerRadius(minOf(barWidth / 2, 6.dp.toPx()))
                                val top = Offset(inset, size.height - height)
                                if (bar.current && bar.time.hasDisplayableTotal && height > 5.dp.toPx()) {
                                    val stroke = 1.dp.toPx()
                                    drawRoundRect(color, Offset(top.x + stroke, top.y + stroke),
                                        Size(barWidth - 2 * stroke, height - 2 * stroke), corner, style = Stroke(2 * stroke))
                                } else {
                                    val fill = when {
                                        !bar.time.hasDisplayableTotal -> grid
                                        !bar.time.complete -> color.copy(alpha = 0.48f)
                                        else -> color
                                    }
                                    drawRoundRect(fill, top, Size(barWidth, height), corner)
                                }
                            }
                        }
                        Box(Modifier.heightIn(min = 34.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                            Text(bar.shortLabel, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clearAndSetSemantics {})
                        }
                    }
                }
            }
        }
        val caption = when {
            !stats.totals.available -> "Нет записей за этот период."
            !stats.totals.complete -> "У части интервалов нет полных записей."
            bars.any { it.current } -> "Контуром выделено время, которое ещё идёт."
            else -> null
        }
        caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
internal fun CategoryLine(category: Category, label: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Image(painterResource(category.categoryIcon()), null, Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun CategoryPanel(stats: Statistics?, selected: Category?, select: (Category?) -> Unit) {
    Panel {
        Heading("Куда ушло моё время")
        val entries = Category.entries.map { it to (stats?.categories?.get(it) ?: 0L) }
        if (stats?.totals?.available == true) {
            val total = stats.totals.totalMillis
            Row(
                Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                entries.filter { it.second > 0 }.forEach { (category, time) ->
                    Box(Modifier.weight((time.toDouble() / total).toFloat()).height(12.dp).background(Color(category.color)))
                }
            }
        }
        entries.forEach { (category, time) ->
            val highlighted = selected == category
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (highlighted) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                    .semantics { this.selected = highlighted }
                    .clickable(role = Role.Button, onClickLabel = "Показать приложения") { select(category.takeUnless { highlighted }) }
                    .padding(horizontal = 5.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryLine(category, category.title, Modifier.weight(1f))
                Text(
                    when {
                        stats?.totals?.available != true || !stats.totals.complete && time == 0L -> "—"
                        else -> formatTime(time)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
internal fun AppRow(app: AppTime, total: Long, catalog: AppCatalog, open: () -> Unit) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val icon = remember(app.packageName, app.label) { catalog.icon(app.packageName)?.toBitmap(96, 96)?.asImageBitmap() }
    Panel(Modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClickLabel = "Открыть статистику", onClick = open)) {
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(base), contentAlignment = Alignment.Center) {
                if (icon != null) Image(icon, null, Modifier.size(38.dp))
                else Image(painterResource(app.category.categoryIcon()), null, Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(app.label, style = MaterialTheme.typography.titleMedium)
                Text(app.category.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formatTime(app.millis), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
        }
        val fraction = if (total > 0) (app.millis.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(base)) {
            Box(Modifier.fillMaxWidth(fraction).height(5.dp).background(Color(app.category.color)))
        }
    }
}

@Composable
internal fun UnlocksPanel(stats: Statistics?) {
    Panel {
        val unlocks = stats?.totals?.unlocks
        Heading("Разблокировки")
        Text(unlocks?.toString() ?: "Нет данных", style = MaterialTheme.typography.titleLarge)
        if (unlocks == null) {
            Text("Для подсчёта нужна полная запись событий Android.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
