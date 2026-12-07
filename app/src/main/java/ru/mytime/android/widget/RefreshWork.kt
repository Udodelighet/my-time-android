package ru.mytime.android.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ru.mytime.android.myTimeApp
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class RefreshWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        return try {
            applicationContext.myTimeApp.importer.refresh()
            Widgets.updateAll(applicationContext)
            RefreshWork.scheduleMidnight(applicationContext)
            Result.success()
        } catch (_: android.database.sqlite.SQLiteException) {
            Result.retry()
        }
    }
}

object RefreshWork {
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "usage-periodic",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES, 10, TimeUnit.MINUTES).build(),
        )
        scheduleMidnight(context)
    }

    fun now(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "usage-refresh", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<RefreshWorker>().build(),
        )
    }

    fun scheduleMidnight(context: Context) {
        val now = ZonedDateTime.now()
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        val delay = Duration.between(now.toInstant(), midnight.toInstant()).toMillis().coerceAtLeast(1L)
        WorkManager.getInstance(context).enqueueUniqueWork(
            "usage-midnight-${midnight.toEpochSecond()}",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RefreshWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build(),
        )
    }
}

class ClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                RefreshWork.schedule(context)
                RefreshWork.now(context)
            }
        }
    }
}
