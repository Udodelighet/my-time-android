package ru.mytime.android.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import ru.mytime.android.domain.Category
import ru.mytime.android.domain.SYSTEM_SURFACE
import ru.mytime.android.domain.knownAppCategory

class AppCatalog(context: Context) {
    private val packages = context.packageManager

    fun lookup(packageName: String, remembered: ObservedApp? = null): ObservedApp? {
        if (packageName == SYSTEM_SURFACE) return ObservedApp(packageName, "Система", Category.OTHER.name)
        val info = try {
            @Suppress("DEPRECATION")
            packages.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        val label = info?.loadLabel(packages)?.toString() ?: remembered?.label ?: packageName
        val known = knownAppCategory(packageName, label)
        if (info == null) {
            return known?.let { ObservedApp(packageName, label, it.name) } ?: remembered
        }
        val category = known ?: when (info.category) {
            ApplicationInfo.CATEGORY_VIDEO -> Category.VIDEO
            ApplicationInfo.CATEGORY_SOCIAL -> Category.SOCIAL
            else -> Category.OTHER
        }
        return ObservedApp(packageName, label, category.name)
    }

    fun launcherApps(): List<ObservedApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        return packages.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .mapNotNull(::lookup)
    }

    fun icon(packageName: String): Drawable? = try {
        packages.getApplicationIcon(packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
