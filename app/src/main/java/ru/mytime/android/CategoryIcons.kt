package ru.mytime.android

import androidx.annotation.DrawableRes
import ru.mytime.android.domain.Category

@DrawableRes
internal fun Category.categoryIcon(): Int = when (this) {
    Category.SOCIAL -> R.drawable.ic_chat
    Category.VIDEO -> R.drawable.ic_video
    Category.AI -> R.drawable.ic_ai
    Category.BROWSER -> R.drawable.ic_browser
    Category.SHOPPING -> R.drawable.ic_shopping
    Category.BOOKS -> R.drawable.ic_books
    Category.OTHER -> R.drawable.ic_other
}
