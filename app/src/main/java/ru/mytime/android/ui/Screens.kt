package ru.mytime.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.mytime.android.BuildConfig
import ru.mytime.android.MainModel
import ru.mytime.android.MainState
import ru.mytime.android.R
import ru.mytime.android.Selection
import ru.mytime.android.data.AppCatalog
import ru.mytime.android.data.AppTime
import ru.mytime.android.data.Statistics
import ru.mytime.android.data.ThemeChoice
import ru.mytime.android.data.WidgetBackground
import ru.mytime.android.data.hasEditableCategory
import ru.mytime.android.domain.Category
import ru.mytime.android.domain.Period
import ru.mytime.android.domain.formatTime
import ru.mytime.android.domain.startMillis
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val locale = Locale.forLanguageTag("ru-RU")
private val shortDate = DateTimeFormatter.ofPattern("d MMM", locale)
private val fullDate = DateTimeFormatter.ofPattern("d MMMM uuuu", locale)
private val monthDate = DateTimeFormatter.ofPattern("LLLL uuuu", locale)

@Composable
fun MyTimeScreen(state: MainState, model: MainModel, catalog: AppCatalog, openPermission: () -> Unit) {
    val selection = state.selection
    val isDetail = selection.app != null && !selection.settings
    val app = state.statistics?.apps?.firstOrNull { it.packageName == selection.app }
    val back = {
        when {
            selection.categoryCatalog -> model.showCategoryCatalog(false)
            selection.settings -> model.showSettings(false)
            else -> model.openApp(null)
        }
    }
    BackHandler(selection.settings || isDetail, back)
    val overviewList = rememberLazyListState()
    val detailList = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var chooseDate by remember { mutableStateOf(false) }
    var editablePackage by rememberSaveable { mutableStateOf<String?>(null) }
    val today = state.statistics?.today ?: LocalDate.now()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { insets ->
        BoxWithConstraints(Modifier.fillMaxWidth().padding(insets), contentAlignment = Alignment.TopCenter) {
            val width = maxWidth.coerceAtMost(720.dp)
            if (selection.categoryCatalog) {
                CategoryCatalog(state.editableApps, Modifier.width(width).padding(horizontal = 18.dp), back) {
                    editablePackage = it.packageName
                }
            } else if (selection.settings) {
                LazyColumn(Modifier.width(width).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item { ScreenHeader("Настройки", back) }
                    item { SettingsContent(state, model, openPermission) }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            } else {
                val stats = state.statistics
                val showComparison = !isDetail && selection.period == Period.DAY && (selection.date == null || selection.date == today)
                val appListIndex = 6 + (if (!state.allowed) 1 else 0) + (if (showComparison) 1 else 0)
                LazyColumn(
                    Modifier.width(width).padding(horizontal = 18.dp),
                    state = if (isDetail) detailList else overviewList,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        ScreenHeader(
                            if (isDetail) app?.label ?: "Приложение" else "Моё время",
                            back.takeIf { isDetail },
                            if (isDetail) null else { { model.showSettings(true) } },
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PeriodPicker(selection.period) { model.selectPeriod(it) }
                            HistoryBar(selection, today, { model.navigate(-1) }, { model.navigate(1) }) { chooseDate = true }
                        }
                    }
                    if (!state.allowed) item { PermissionCard(stats?.totals?.available == true, openPermission) }
                    item {
                        HeadlineCard(
                            state, isDetail,
                            retry = model::refresh,
                        )
                    }
                    if (showComparison) item {
                        ComparisonCard(stats?.todayTotals, stats?.yesterdayTotals)
                    }
                    item {
                        Panel {
                            Heading(if (selection.period == Period.DAY) "В течение дня" else "По дням")
                            if (stats != null) UsageChart(stats, selection.period, selection.date ?: today, selection.app)
                            else Text("Данные появятся после загрузки.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (isDetail) {
                        if (app != null) item {
                            Panel {
                                Heading("Категория")
                                CategoryLine(app.category, app.category.title)
                                if (app.hasEditableCategory()) TextButton(
                                    onClick = { editablePackage = app.packageName },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Изменить категорию") }
                            }
                        }
                    } else {
                        item { UnlocksPanel(stats) }
                        item {
                            CategoryPanel(stats, selection.category) { category ->
                                model.selectCategory(category)
                                if (category != null) scope.launch { overviewList.animateScrollToItem(appListIndex) }
                            }
                        }
                        item {
                            Column {
                                Heading("Мои приложения")
                                selection.category?.let { category ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CategoryLine(category, category.title, Modifier.weight(1f))
                                        TextButton(onClick = { model.selectCategory(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                            Text("Все")
                                        }
                                    }
                                }
                            }
                        }
                        val apps = stats?.apps.orEmpty().filter { selection.category == null || it.category == selection.category }
                        if (apps.isEmpty()) item {
                            Panel {
                                Text(
                                    if (stats?.totals?.complete == true) "За этот период здесь пока пусто."
                                    else "За этот период нет записей для списка.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(apps, key = { it.packageName }) { row ->
                            AppRow(row, stats?.totals?.totalMillis ?: 0L, catalog) {
                                model.openApp(row.packageName)
                                scope.launch { detailList.scrollToItem(0) }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
    }

    if (chooseDate) DayDialog(selection.date ?: today, today, { chooseDate = false }) {
        model.selectDate(it)
        chooseDate = false
    }
    val editable = if (selection.categoryCatalog) state.editableApps.firstOrNull { it.packageName == editablePackage }
        else app?.takeIf { it.packageName == editablePackage }
    if (editable != null) CategoryDialog(editable, { editablePackage = null }) {
        model.setCategory(editable.packageName, it)
        editablePackage = null
    }
}

@Composable
private fun ScreenHeader(title: String, onBack: (() -> Unit)?, onSettings: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
        } else {
            Image(painterResource(R.drawable.ic_clock), null, Modifier.size(38.dp))
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
        if (onSettings != null) {
            IconButton(onSettings, Modifier.background(MaterialTheme.colorScheme.surface, CircleShape)) {
                Icon(Icons.Default.Settings, "Настройки")
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PeriodPicker(selected: Period, onSelect: (Period) -> Unit) {
    val stacked = LocalDensity.current.fontScale > 1.5f
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large) {
        FlowRow(
            Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
            maxItemsInEachRow = if (stacked) 1 else 3,
        ) {
            Period.entries.forEach { period ->
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (selected == period) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .selectable(selected == period, role = Role.Tab) { onSelect(period) }
                        .padding(vertical = 9.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        period.title, style = MaterialTheme.typography.labelLarge,
                        color = if (selected == period) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryBar(selection: Selection, today: LocalDate, previous: () -> Unit, next: () -> Unit, calendar: () -> Unit) {
    val selected = minOf(selection.date ?: today, today)
    val period = selection.period
    val start = period.firstDay(selected)
    val current = start == period.firstDay(today)
    val title = when (period) {
        Period.DAY -> when (selected) {
            today -> "Сегодня"
            today.minusDays(1) -> "Вчера"
            else -> selected.format(fullDate)
        }
        Period.WEEK -> "${start.format(shortDate)} – ${start.plusDays(6).format(shortDate)}"
        Period.MONTH -> start.format(monthDate).replaceFirstChar { it.titlecase(locale) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(previous) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Предыдущий период") }
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClickLabel = "Выбрать дату", onClick = calendar).padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.DateRange, null, Modifier.size(17.dp), MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        IconButton(next, enabled = !current) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Следующий период") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(selected: LocalDate, today: LocalDate, dismiss: () -> Unit, confirm: (LocalDate) -> Unit) {
    val cutoff = today.startMillis(ZoneOffset.UTC)
    val picker = remember(selected, today) {
        DatePickerState(
            locale = locale,
            initialSelectedDateMillis = selected.startMillis(ZoneOffset.UTC),
            yearRange = minOf(2000, selected.year)..today.year.coerceAtLeast(selected.year),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= cutoff
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
    }
    DatePickerDialog(
        onDismissRequest = dismiss,
        confirmButton = {
            TextButton(
                enabled = picker.selectedDateMillis != null,
                onClick = {
                    picker.selectedDateMillis?.let { confirm(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                },
            ) { Text("Открыть") }
        },
        dismissButton = { TextButton(dismiss) { Text("Отмена") } },
    ) {
        DatePicker(
            state = picker,
            title = { Text("История", Modifier.padding(start = 24.dp, top = 14.dp)) },
            headline = {
                Text(
                    picker.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().format(fullDate) }
                        ?: "Выбери дату",
                    Modifier.padding(horizontal = 24.dp, vertical = 10.dp), style = MaterialTheme.typography.headlineSmall,
                )
            },
            showModeToggle = false,
        )
    }
}

@Composable
private fun PermissionCard(saved: Boolean, open: () -> Unit) {
    Panel(container = MaterialTheme.colorScheme.surfaceVariant) {
        Heading("Доступ к экранному времени")
        Text(
            if (saved) "Доступ выключен. Сохранённая история доступна. Чтобы обновлять её, включи доступ в настройках Android."
            else "Android может показать, какие приложения были открыты и как долго. Разреши доступ к статистике использования для «Моего времени». История хранится на этом телефоне.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = open, modifier = Modifier.heightIn(min = 48.dp)) { Text("Открыть настройки Android") }
    }
}

@Composable
private fun SettingsContent(state: MainState, model: MainModel, openPermission: () -> Unit) {
    Panel {
        Heading("Оформление")
        Column(Modifier.selectableGroup()) {
            ThemeChoice.entries.forEach { choice ->
                Choice(choice.title, state.preferences.theme == choice) { model.setTheme(choice) }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Panel {
        Heading("Фон виджетов")
        Text("Общая настройка для обоих виджетов. В прозрачном режиме видны обои без подложки.", style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.selectableGroup()) {
            WidgetBackground.entries.forEach { background ->
                Choice(background.title, state.preferences.widgetBackground == background) {
                    model.setWidgetBackground(background)
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Panel {
        Heading("Экранное время")
        Text(if (state.allowed) "Доступ включён" else "Доступ выключен", style = MaterialTheme.typography.titleMedium)
        Text("Разрешением можно управлять в настройках Android. Приложение хранит статистику на этом телефоне.", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = openPermission, modifier = Modifier.heightIn(min = 48.dp)) { Text("Настройки доступа") }
    }
    Spacer(Modifier.height(14.dp))
    Panel {
        Heading("Категории")
        Text("Выбери категорию для любого приложения в списке.", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { model.showCategoryCatalog(true) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Категории приложений")
        }
    }
    Spacer(Modifier.height(14.dp))
    Panel {
        Heading("О приложении")
        Text("Моё время · ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
        Text("Приложение помогает замечать, как проходит время с телефоном.", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CategoryCatalog(apps: List<AppTime>, modifier: Modifier, back: () -> Unit, edit: (AppTime) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val matching = apps.filter { it.label.contains(search.trim(), ignoreCase = true) }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Категории приложений", back) }
        item {
            OutlinedTextField(
                value = search, onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Найти приложение") },
                singleLine = true,
            )
        }
        if (matching.isEmpty()) item {
            Panel { Text("Приложения не найдены.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(matching, key = { it.packageName }) { app ->
            Panel(Modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClickLabel = "Изменить категорию") { edit(app) }) {
                Text(app.label, style = MaterialTheme.typography.titleMedium)
                CategoryLine(app.category, app.category.title)
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun CategoryDialog(app: AppTime, dismiss: () -> Unit, select: (Category?) -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Категория приложения") },
        text = {
            Column(Modifier.selectableGroup()) {
                Text(app.label, style = MaterialTheme.typography.titleMedium)
                Category.entries.forEach { category ->
                    Choice(category.title, app.category == category, category) { select(category) }
                }
                HorizontalDivider()
                TextButton(onClick = { select(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Автоматически · ${app.defaultCategory.title}")
                }
            }
        },
        confirmButton = { TextButton(dismiss) { Text("Закрыть") } },
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, category: Category? = null, select: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = select),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RadioButton(selected, onClick = null)
        if (category == null) Text(label) else CategoryLine(category, label)
    }
}

@Composable
internal fun Heading(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
}

@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = container) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { content() }
    }
}
