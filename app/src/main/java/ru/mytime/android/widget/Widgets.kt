package ru.mytime.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.mytime.android.MainActivity
import ru.mytime.android.R
import ru.mytime.android.categoryIcon
import ru.mytime.android.data.ThemeChoice
import ru.mytime.android.data.WidgetBackground
import ru.mytime.android.domain.Category
import ru.mytime.android.domain.Period
import ru.mytime.android.domain.formatTime
import ru.mytime.android.domain.widgetCategories
import ru.mytime.android.myTimeApp
import java.text.DateFormat
import kotlin.math.roundToInt

abstract class UsageWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        RefreshWork.schedule(context)
        RefreshWork.now(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        RefreshWork.now(context)
    }
}

class CompactWidget : UsageWidget()
class DetailedWidget : UsageWidget()

object Widgets {
    private val updateLock = Mutex()

    suspend fun updateAll(context: Context) = updateLock.withLock {
        val manager = AppWidgetManager.getInstance(context)
        val compact = manager.getAppWidgetIds(ComponentName(context, CompactWidget::class.java))
        val detailed = manager.getAppWidgetIds(ComponentName(context, DetailedWidget::class.java))
        if (compact.isEmpty() && detailed.isEmpty()) return@withLock
        val app = context.myTimeApp
        val preferences = app.settings.preferences.first()
        val stats = app.repository.statistics(Period.DAY, null, preferences.categories)
        val allowed = app.importer.allowed()
        val dark = when (preferences.theme) {
            ThemeChoice.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
            ThemeChoice.LIGHT -> false
            ThemeChoice.DARK -> true
        }
        val background = when (preferences.widgetBackground) {
            WidgetBackground.SOLID -> if (dark) R.drawable.widget_dark else R.drawable.widget_light
            WidgetBackground.TINTED -> if (dark) R.drawable.widget_tinted_dark else R.drawable.widget_tinted_light
            WidgetBackground.CLEAR -> null
        }
        val value = when {
            !allowed -> "Нужен доступ"
            !stats.totals.hasDisplayableTotal -> "Нет данных"
            else -> formatTime(stats.totals.totalMillis)
        }
        val updateTime = stats.updatedAt?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(java.util.Date(it)) }
        val note = when {
            !allowed -> "Открой настройки"
            stats.totals.available && !stats.totals.complete -> updateTime?.let { "Часть дня · $it" } ?: "Данные за часть дня"
            stats.totals.available && updateTime != null -> "Обновлено в $updateTime"
            else -> "Открой «Моё время»"
        }
        val primary = if (dark || background == null) 0xFFFFFFFF.toInt() else 0xFF192B3D.toInt()
        val secondary = when {
            background == null -> 0xFFE7F1FB.toInt()
            preferences.widgetBackground == WidgetBackground.SOLID ->
                if (dark) 0xFFB4C8DB.toInt() else 0xFF425974.toInt()
            dark -> 0xFFE7F1FB.toInt()
            else -> 0xFF273849.toInt()
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val categoryRows = widgetCategories(stats.categories)
        for (id in compact + detailed) {
            val rich = id in detailed
            val options = manager.getAppWidgetOptions(id)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, if (rich) 248 else 112)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, if (rich) 112 else 55)
            // Widget bounds are narrower and taller in portrait on launchers that report a range.
            val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val width = if (landscape) options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minWidth) else minWidth
            val height = if (landscape) minHeight else options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minHeight)
            val scaled = context.resources.configuration.fontScale > 1.15f
            val showData = allowed && stats.totals.hasDisplayableTotal

            fun render(width: Int, height: Int): RemoteViews {
                val spacious = width >= 280 && height >= 175 && !scaled
                val comfortable = width >= 235 && height >= 140 && !scaled
                val views = RemoteViews(context.packageName, if (rich) R.layout.widget_detailed else R.layout.widget_compact)
                views.setViewVisibility(R.id.widget_background, if (background == null) View.GONE else View.VISIBLE)
                if (background != null) views.setImageViewResource(R.id.widget_background, background)
                views.setTextColor(R.id.widget_title, secondary)
                views.setTextColor(R.id.widget_total, primary)
                views.setTextViewText(R.id.widget_total, value)
                val totalSize = when {
                    !showData && (width < 255 || scaled) -> 18f
                    rich && scaled -> 18f
                    rich && spacious -> 36f
                    rich && comfortable -> 30f
                    rich && width >= 240 && !scaled -> 25f
                    rich -> 20f
                    width >= 150 && height >= 75 && !scaled -> 29f
                    scaled || width < 112 -> 18f
                    else -> 23f
                }
                views.setTextViewTextSize(R.id.widget_total, TypedValue.COMPLEX_UNIT_SP, totalSize)
                views.setOnClickPendingIntent(R.id.widget_root, open)
                views.setContentDescription(R.id.widget_total, "Сегодня, $value. $note")
                if (!rich) return views

                if (spacious) {
                    val padding = (14 * context.resources.displayMetrics.density).roundToInt()
                    views.setViewPadding(R.id.widget_content, padding, padding, padding, padding)
                }
                val titleSize = if (spacious) 18f else if (comfortable) 16f else 13f
                views.setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP, titleSize)
                views.setViewVisibility(R.id.widget_legend, if (showData && categoryRows.isNotEmpty()) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.widget_bar, if (showData) View.VISIBLE else View.GONE)
                if (showData) views.setImageViewBitmap(R.id.widget_bar, bar(categoryRows, dark))
                views.setTextColor(R.id.widget_note, secondary)
                views.setTextViewText(R.id.widget_note, note)
                views.setTextViewTextSize(R.id.widget_note, TypedValue.COMPLEX_UNIT_SP, if (spacious) 13f else 11f)
                views.setViewVisibility(R.id.widget_note, if (!showData || comfortable) View.VISIBLE else View.GONE)
                columns.forEachIndexed { index, column ->
                    val row = categoryRows.getOrNull(index)
                    views.setViewVisibility(column.root, if (row == null) View.GONE else View.VISIBLE)
                    if (row == null) return@forEachIndexed
                    val (category, millis) = row
                    val text = if (width >= 370 && !scaled) formatTime(millis) else shortTime(millis)
                    val title = if (category == Category.OTHER) "Остальные" else category.title
                    val wideColumn = (width - 28) / categoryRows.size >= 62 && !scaled
                    val label = when {
                        wideColumn -> title
                        category == Category.OTHER -> "Остал."
                        else -> category.shortTitle
                    }
                    views.setImageViewResource(column.icon, category.categoryIcon())
                    val timeSize = if (spacious) 16f else if (comfortable) 14f else 11f
                    views.setTextViewText(column.time, text)
                    views.setTextColor(column.time, primary)
                    views.setTextViewTextSize(column.time, TypedValue.COMPLEX_UNIT_SP, timeSize)
                    views.setTextViewText(column.label, label)
                    views.setTextColor(column.label, secondary)
                    views.setTextViewTextSize(column.label, TypedValue.COMPLEX_UNIT_SP, if (spacious) 13f else if (comfortable) 12f else 11f)
                    views.setViewVisibility(column.label, if (height < 105 || scaled) View.GONE else View.VISIBLE)
                    views.setContentDescription(column.time, "$title, ${formatTime(millis)}")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val iconSize = if (spacious) 34f else if (comfortable) 28f else 22f
                        views.setViewLayoutHeight(column.icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
                    }
                }
                return views
            }

            val sizes = if (rich && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            } else null
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !sizes.isNullOrEmpty()) {
                RemoteViews(sizes.distinct().take(16).associateWith { render(it.width.toInt(), it.height.toInt()) })
            } else render(width, height)
            manager.updateAppWidget(id, views)
        }
    }

    private fun shortTime(millis: Long): String {
        val minutes = millis / 60_000
        return when {
            minutes >= 60 -> "${minutes / 60}ч${(minutes % 60).toString().padStart(2, '0')}м"
            millis in 1..59_999 -> "<1 мин"
            else -> "$minutes мин"
        }
    }

    private fun bar(categories: List<Pair<Category, Long>>, dark: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(640, 20, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = if (dark) 0xFF364E67.toInt() else 0xFFD1DFED.toInt()
        canvas.drawRoundRect(0f, 0f, 640f, 20f, 10f, 10f, paint)
        val total = categories.sumOf { it.second }
        if (total <= 0L) return bitmap

        val clip = android.graphics.Path().apply { addRoundRect(0f, 0f, 640f, 20f, 10f, 10f, android.graphics.Path.Direction.CW) }
        canvas.clipPath(clip)
        var used = 0L
        categories.forEach { (category, millis) ->
            val left = (640.0 * used / total).toFloat()
            used += millis
            val right = (640.0 * used / total).toFloat()
            paint.color = category.color.toInt()
            canvas.drawRect(left, 0f, right, 20f, paint)
        }
        return bitmap
    }

    private data class LegendColumn(val root: Int, val icon: Int, val time: Int, val label: Int)

    private val columns = listOf(
        LegendColumn(R.id.slot_1, R.id.slot_1_icon, R.id.slot_1_time, R.id.slot_1_label),
        LegendColumn(R.id.slot_2, R.id.slot_2_icon, R.id.slot_2_time, R.id.slot_2_label),
        LegendColumn(R.id.slot_3, R.id.slot_3_icon, R.id.slot_3_time, R.id.slot_3_label),
        LegendColumn(R.id.slot_4, R.id.slot_4_icon, R.id.slot_4_time, R.id.slot_4_label),
        LegendColumn(R.id.slot_5, R.id.slot_5_icon, R.id.slot_5_time, R.id.slot_5_label),
    )
}
