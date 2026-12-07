package ru.mytime.android.domain

enum class Category(val title: String, val shortTitle: String, val color: Long) {
    SOCIAL("Соцсети", "Соц.", 0xFFE0B476),
    VIDEO("Видео", "Видео", 0xFFB7A0ED),
    AI("ИИ", "ИИ", 0xFF7FCBB1),
    BROWSER("Браузеры", "Брауз.", 0xFF80AEF5),
    SHOPPING("Покупки", "Покуп.", 0xFFED9FAF),
    BOOKS("Книги", "Книги", 0xFF76CDE0),
    OTHER("Другое", "Другое", 0xFF8292A3);

    companion object {
        fun fromKey(key: String?) = if (key == "CHAT") SOCIAL else entries.firstOrNull { it.name == key } ?: OTHER

        fun savedOverride(packageName: String, key: String?): Category? = when (key) {
            // Old, broader categories can be refined where the app's identity is known.
            "CHAT" -> knownAppCategory(packageName, "") ?: SOCIAL
            "STUDY", "GAMES" -> knownAppCategory(packageName, "") ?: OTHER
            else -> entries.firstOrNull { it.name == key }
        }
    }
}

/** The widget has room for four named categories and a single remainder. */
internal fun widgetCategories(totals: Map<Category, Long>): List<Pair<Category, Long>> {
    val named = Category.entries.asSequence()
        .filter { it != Category.OTHER }
        .map { it to totals.getOrDefault(it, 0L) }
        .filter { it.second > 0L }
        .sortedByDescending { it.second }
        .take(4)
        .toList()
    val remaining = totals.values.sum() - named.sumOf { it.second }
    return if (remaining > 0L) named + (Category.OTHER to remaining) else named
}
