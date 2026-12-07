package ru.mytime.android.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import ru.mytime.android.domain.Category
import java.io.IOException

private val Context.myTimeSettings by preferencesDataStore(name = "my_time")
enum class ThemeChoice(val title: String) {
    SYSTEM("Как в системе"), LIGHT("Светлая"), DARK("Тёмная"),
}

enum class WidgetBackground(val title: String) {
    SOLID("Плотный"), TINTED("Полупрозрачный"), CLEAR("Прозрачный");

    companion object {
        fun fromStoredKey(key: String?): WidgetBackground = when (key) {
            "GLASS" -> TINTED
            "TRANSLUCENT" -> CLEAR
            else -> entries.firstOrNull { it.name == key } ?: SOLID
        }
    }
}

data class Preferences(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val categories: Map<String, Category> = emptyMap(),
    val widgetBackground: WidgetBackground = WidgetBackground.SOLID,
)

class SettingsStore(private val context: Context) {
    private val widgetBackgroundKey = stringPreferencesKey("widget_background")
    private val themeKey = stringPreferencesKey("theme")
    private val categoryPrefix = "category:"

    val preferences = context.myTimeSettings.data
        .catch { failure -> if (failure is IOException) emit(emptyPreferences()) else throw failure }
        .map { values ->
            Preferences(
                theme = ThemeChoice.entries.firstOrNull { it.name == values[themeKey] } ?: ThemeChoice.SYSTEM,
                widgetBackground = WidgetBackground.fromStoredKey(values[widgetBackgroundKey]),
                categories = values.asMap().mapNotNull { (key, value) ->
                    if (key.name.startsWith(categoryPrefix)) {
                        val packageName = key.name.removePrefix(categoryPrefix)
                        Category.savedOverride(packageName, value as? String)?.let { packageName to it }
                    } else null
                }.toMap(),
            )
        }

    suspend fun setTheme(theme: ThemeChoice) {
        context.myTimeSettings.edit { it[themeKey] = theme.name }
    }

    suspend fun setWidgetBackground(background: WidgetBackground) {
        context.myTimeSettings.edit { it[widgetBackgroundKey] = background.name }
    }

    suspend fun setCategory(packageName: String, category: Category?) {
        val key = stringPreferencesKey(categoryPrefix + packageName)
        context.myTimeSettings.edit {
            if (category == null) it.remove(key) else it[key] = category.name
        }
    }
}
