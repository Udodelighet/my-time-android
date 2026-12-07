package ru.mytime.android.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppClassificationTest {
    @Test
    fun recognizesYoutubeVariantsIncludingARepackagedApp() {
        assertEquals(Category.VIDEO, knownAppCategory("com.google.android.youtube", "YouTube"))
        assertEquals(Category.VIDEO, knownAppCategory("app.revanced.android.youtube", ""))
        assertEquals(Category.VIDEO, knownAppCategory("app.rvx.android.youtube", ""))
        assertEquals(Category.VIDEO, knownAppCategory("custom.package", "YouTube ReVanced (Extended)"))
        assertNull(knownAppCategory("app.revanced.android.apps.youtube.music", "YouTube Music ReVanced"))
    }

    @Test
    fun classifiesAppsFromTheUsersList() {
        assertEquals(Category.SOCIAL, knownAppCategory("org.telegram.messenger", "Telegram"))
        assertEquals(Category.SOCIAL, knownAppCategory("com.viber.voip", "Viber"))
        assertEquals(Category.SOCIAL, knownAppCategory("com.instagram.barcelona", "Threads"))
        assertEquals(Category.SOCIAL, knownAppCategory("com.instagram.android", "Instagram"))
        assertEquals(Category.BROWSER, knownAppCategory("com.android.chrome", "Chrome"))
        assertEquals(Category.BROWSER, knownAppCategory("custom.browser", "Adblock Browser"))
        assertEquals(Category.AI, knownAppCategory("com.openai.chatgpt", "ChatGPT"))
        assertEquals(Category.SHOPPING, knownAppCategory("com.wildberries.ru", "Wildberries"))
        assertEquals(Category.SHOPPING, knownAppCategory("custom.store", "Спортмастер"))
        assertEquals(Category.BOOKS, knownAppCategory("com.yandex.mobile.bookmate", ""))
        assertEquals(Category.BOOKS, knownAppCategory("custom.reader", "Яндекс.Книги: аудиокниги"))
        assertEquals(Category.OTHER, knownAppCategory("com.samsung.android.incallui", "Вызов"))
    }

    @Test
    fun canReadOldAndNewCategoryChoices() {
        assertEquals(Category.BROWSER, Category.savedOverride("com.android.chrome", "CHAT"))
        assertEquals(Category.SOCIAL, Category.savedOverride("custom.messenger", "CHAT"))
        assertEquals(Category.OTHER, Category.savedOverride("custom.old.app", "STUDY"))
        assertEquals(Category.OTHER, Category.savedOverride("custom.old.app", "GAMES"))
        assertEquals(Category.OTHER, Category.savedOverride("com.android.chrome", "OTHER"))
        assertEquals(Category.AI, Category.savedOverride("custom.package", "AI"))
        assertEquals(Category.SOCIAL, Category.fromKey("CHAT"))
        assertNull(Category.savedOverride("custom.package", "Unknown"))
    }

    @Test
    fun widgetGroupsSmallCategoriesAndUnclassifiedTimeWithoutLosingTime() {
        val totals = mapOf(
            Category.SOCIAL to 10L, Category.AI to 9L, Category.BROWSER to 8L,
            Category.VIDEO to 7L, Category.BOOKS to 6L, Category.SHOPPING to 5L, Category.OTHER to 12L,
        )
        assertEquals(
            listOf(
                Category.SOCIAL to 10L, Category.AI to 9L, Category.BROWSER to 8L,
                Category.VIDEO to 7L, Category.OTHER to 23L,
            ),
            widgetCategories(totals),
        )
        assertEquals(listOf(Category.BOOKS to 1L), widgetCategories(mapOf(Category.BOOKS to 1L)))
        assertEquals(listOf(Category.OTHER to 2L), widgetCategories(mapOf(Category.OTHER to 2L)))
        assertEquals(emptyList<Pair<Category, Long>>(), widgetCategories(mapOf(Category.AI to 0L)))
    }
}
