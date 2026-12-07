package ru.mytime.android.domain

import java.util.Locale

internal fun knownAppCategory(packageName: String, label: String): Category? {
    if (youtubePackages.any { packageName == it || packageName.startsWith("$it.") }) return Category.VIDEO
    knownPackages[packageName]?.let { return it }

    val normalizedLabel = label.lowercase(Locale.ROOT).replace(nonLabelCharacter, " ").trim()
    if (normalizedLabel == "яндекс книги" || normalizedLabel.startsWith("яндекс книги ")) return Category.BOOKS
    return knownLabels[normalizedLabel]
}

private val nonLabelCharacter = Regex("[^\\p{L}\\p{N}]+")
private val youtubePackages = setOf(
    "com.google.android.youtube",
    "com.google.android.apps.youtube.kids",
    "app.revanced.android.youtube",
    "app.revancedextended.android.youtube",
    "app.rvx.android.youtube",
    "com.revanced.android.youtube",
    "com.vanced.android.youtube",
)

private val knownLabels = buildMap {
    listOf(
        "youtube", "youtube kids", "youtube revanced", "revanced youtube", "youtube revanced extended",
        "revanced extended youtube", "youtube rvx", "rvx youtube", "youtube vanced", "vanced youtube",
    ).forEach { put(it, Category.VIDEO) }
    listOf("yandex books", "bookmate", "букмейт").forEach { put(it, Category.BOOKS) }
    put("chatgpt", Category.AI)
    listOf("chrome", "adblock browser", "firefox", "яндекс браузер").forEach { put(it, Category.BROWSER) }
    listOf("wildberries", "вайлдберриз", "спортмастер", "sportmaster", "ozon", "озон")
        .forEach { put(it, Category.SHOPPING) }
    listOf("telegram", "телеграм", "viber", "вайбер", "threads", "instagram", "инстаграм")
        .forEach { put(it, Category.SOCIAL) }
    listOf("вызов", "звонки", "телефон").forEach { put(it, Category.OTHER) }
}

private val knownPackages = buildMap {
    put("com.netflix.mediaclient", Category.VIDEO)
    listOf(
        "org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram",
        "com.viber.voip", "com.instagram.barcelona", "com.instagram.android", "com.whatsapp",
        "com.vkontakte.android", "com.facebook.katana", "com.facebook.orca",
        "com.google.android.apps.messaging", "com.android.messaging",
    ).forEach { put(it, Category.SOCIAL) }
    listOf(
        "com.openai.chatgpt", "com.anthropic.claude", "com.google.android.apps.bard",
        "com.microsoft.copilot", "ai.perplexity.app", "com.deepseek.chat",
    ).forEach { put(it, Category.AI) }
    listOf(
        "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
        "org.adblockplus.browser", "org.adblockplus.browser.beta", "org.mozilla.firefox",
        "com.yandex.browser", "com.sec.android.app.sbrowser", "com.brave.browser",
        "com.microsoft.emmx", "com.opera.browser", "com.opera.mini.native", "com.duckduckgo.mobile.android",
    ).forEach { put(it, Category.BROWSER) }
    listOf(
        "com.wildberries.ru", "com.sportmaster.app", "com.sportmaster.client.mobile.android",
        "ru.ozon.app.android", "market.yandex", "com.alibaba.aliexpresshd",
    ).forEach { put(it, Category.SHOPPING) }
    listOf("com.yandex.books", "com.yandex.bookmate", "com.yandex.mobile.bookmate", "com.bookmate")
        .forEach { put(it, Category.BOOKS) }
    listOf(
        "com.android.dialer", "com.android.incallui", "com.google.android.dialer",
        "com.samsung.android.dialer", "com.samsung.android.incallui",
    ).forEach { put(it, Category.OTHER) }
}
