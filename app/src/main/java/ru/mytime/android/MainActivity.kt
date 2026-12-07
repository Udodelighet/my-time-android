package ru.mytime.android

import android.app.Application
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.mytime.android.data.AppTime
import ru.mytime.android.data.Preferences
import ru.mytime.android.data.Statistics
import ru.mytime.android.data.ThemeChoice
import ru.mytime.android.data.WidgetBackground
import ru.mytime.android.domain.Category
import ru.mytime.android.domain.Period
import ru.mytime.android.ui.MyTimeScreen
import ru.mytime.android.ui.MyTimeTheme
import ru.mytime.android.widget.RefreshWork
import ru.mytime.android.widget.Widgets
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val model: MainModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RefreshWork.schedule(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val ops = getSystemService(AppOpsManager::class.java)
                val listener = AppOpsManager.OnOpChangedListener { _, _ ->
                    runOnUiThread { model.refresh() }
                }
                ops.startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, packageName, listener)
                try {
                    while (isActive) {
                        model.refresh()
                        delay(60_000)
                    }
                } finally {
                    ops.stopWatchingMode(listener)
                }
            }
        }
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val dark = when (state.preferences.theme) {
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            SideEffect {
                val bar = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            MyTimeTheme(dark) {
                MyTimeScreen(state, model, myTimeApp.catalog) {
                    try {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(this, "В настройках Android найди «Доступ к статистике использования»", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

data class Selection(
    val period: Period = Period.DAY,
    val date: LocalDate? = null,
    val app: String? = null,
    val category: Category? = null,
    val settings: Boolean = false,
    val categoryCatalog: Boolean = false,
)

data class MainState(
    val selection: Selection = Selection(),
    val preferences: Preferences = Preferences(),
    val statistics: Statistics? = null,
    val allowed: Boolean = false,
    val refreshing: Boolean = false,
    val readError: Boolean = false,
    val editableApps: List<AppTime> = emptyList(),
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as MyTimeApp
    private val selection = MutableStateFlow(
        Selection(
            period = saved.get<String>("period")?.let(Period::valueOf) ?: Period.DAY,
            date = saved.get<String>("date")?.let(LocalDate::parse),
            app = saved["app"],
            category = saved.get<String>("category")?.let(Category::fromKey),
            settings = saved["settings"] ?: false,
            categoryCatalog = saved["categoryCatalog"] ?: false,
        ),
    )
    private val refreshState = MutableStateFlow(RefreshState(app.importer.allowed()))

    val state = combine(selection, app.settings.preferences, app.repository.revisions, refreshState) {
            input, preferences, _, refresh -> Triple(input, preferences, refresh)
        }.mapLatest { (input, preferences, refresh) ->
            try {
                val data = app.repository.statistics(input.period, input.date, preferences.categories, input.app)
                val editable = if (input.categoryCatalog) app.repository.editableApps(preferences.categories) else emptyList()
                MainState(input, preferences, data, refresh.allowed, refresh.running, refresh.error, editable)
            } catch (_: android.database.sqlite.SQLiteException) {
                MainState(input, preferences, allowed = refresh.allowed, readError = true)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainState(allowed = app.importer.allowed()))

    fun selectPeriod(period: Period) = change { it.copy(period = period) }

    fun navigate(offset: Long) = change {
        val today = LocalDate.now()
        val target = it.period.move(it.period.firstDay(it.date ?: today), offset)
        it.copy(date = if (target >= it.period.firstDay(today)) null else target)
    }

    fun selectDate(date: LocalDate) = change { it.copy(date = date.takeIf { day -> day < LocalDate.now() }) }
    fun selectCategory(category: Category?) = change { it.copy(category = category) }
    fun openApp(packageName: String?) = change { it.copy(app = packageName) }
    fun showSettings(show: Boolean) = change { it.copy(settings = show, categoryCatalog = false) }
    fun showCategoryCatalog(show: Boolean) = change { it.copy(categoryCatalog = show) }

    private fun change(action: (Selection) -> Selection) {
        selection.update(action)
        with(selection.value) {
            saved["period"] = period.name
            saved["date"] = date?.toString()
            saved["app"] = app
            saved["category"] = category?.name
            saved["settings"] = settings
            saved["categoryCatalog"] = categoryCatalog
        }
    }

    fun setTheme(theme: ThemeChoice) = viewModelScope.launch {
        app.settings.setTheme(theme)
        Widgets.updateAll(app)
    }

    fun setWidgetBackground(background: WidgetBackground) = viewModelScope.launch {
        app.settings.setWidgetBackground(background)
        Widgets.updateAll(app)
    }

    fun setCategory(packageName: String, category: Category?) = viewModelScope.launch {
        app.settings.setCategory(packageName, category)
        Widgets.updateAll(app)
    }

    fun refresh() {
        if (refreshState.value.running) return
        refreshState.value = RefreshState(app.importer.allowed(), running = true)
        viewModelScope.launch {
            var error = false
            try {
                app.importer.refresh()
                Widgets.updateAll(app)
            } catch (_: android.database.sqlite.SQLiteException) {
                error = true
            } finally {
                refreshState.value = RefreshState(app.importer.allowed(), error = error)
            }
        }
    }

    private data class RefreshState(val allowed: Boolean, val running: Boolean = false, val error: Boolean = false)
}
