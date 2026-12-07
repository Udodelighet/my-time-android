package ru.mytime.android.data

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.mytime.android.domain.Signal
import ru.mytime.android.domain.TimeRange
import ru.mytime.android.domain.UsageSignal
import ru.mytime.android.domain.replayUsage
import kotlin.math.abs

class UsageImporter(
    private val context: Context,
    private val database: UsageDatabase,
    private val catalog: AppCatalog,
) {
    private val mutex = Mutex()
    private val dao = database.usage()
    private val appOps = context.getSystemService(AppOpsManager::class.java)
    private val stats = context.getSystemService(UsageStatsManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)

    fun allowed(): Boolean {
        @Suppress("DEPRECATION")
        return appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        mutex.withLock { importOnce() }
    }

    private suspend fun importOnce() {
        if (!allowed() || !context.getSystemService(UserManager::class.java).isUserUnlocked) return
        val now = System.currentTimeMillis()
        val cutoff = now - DELIVERY_BUFFER
        val sample = (if (power.isInteractive) INTERACTIVE else 0) or (if (keyguard.isKeyguardLocked) LOCKED else 0)
        val elapsed = SystemClock.elapsedRealtime()
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        val previous = dao.state()
        val clockChanged = previous != null &&
            (boot == previous.boot && elapsed >= previous.elapsedTime) &&
            abs((now - previous.wallTime) - (elapsed - previous.elapsedTime)) > CLOCK_TOLERANCE
        val floor = if (clockChanged) now else previous?.floor ?: 0L
        val earliest = maxOf(now - LOOKBACK, floor)
        val start = maxOf(earliest, previous?.cursor ?: earliest)
        if (start >= cutoff) {
            if (clockChanged) {
                dao.putState(previous.copy(wallTime = now, elapsedTime = elapsed, boot = boot, floor = floor, sampledScreen = sample))
            }
            return
        }

        val signals = readSignals(earliest, cutoff) ?: return
        if (!allowed()) return
        val anchor = previous?.takeIf { it.sampledScreen != null && it.wallTime in earliest until cutoff }
        val replay = replayUsage(
            if (anchor == null) signals else (signals + snapshotSignals(anchor)).sortedBy { it.time },
            TimeRange(start, cutoff),
        )
        val observedApps = replay.slices.mapNotNull { it.owner }.distinct().mapNotNull(catalog::lookup)
        // Keep the cursor at the last observation when a part of the window remains unknown.
        val observedThrough = replay.slices.lastOrNull()?.range?.end ?: previous?.cursor ?: earliest
        database.withTransaction {
            dao.putSlices(replay.slices.map { RecordedSlice(it.range.start, it.range.end, it.owner) })
            dao.putUnlocks(replay.unlocks.filter { it < observedThrough }.map(::RecordedUnlock))
            dao.putApps(observedApps)
            dao.putState(
                ImportState(
                    cursor = observedThrough,
                    wallTime = now,
                    elapsedTime = elapsed,
                    boot = boot,
                    floor = floor,
                    sawKeyguard = replay.sawKeyguard || previous?.sawKeyguard == true,
                    sampledScreen = sample,
                ),
            )
        }
    }

    private fun snapshotSignals(state: ImportState): List<UsageSignal> {
        val sample = requireNotNull(state.sampledScreen)
        return listOf(
            UsageSignal(state.wallTime, if (sample and INTERACTIVE != 0) Signal.SCREEN_ON else Signal.SCREEN_OFF, systemEvent = false),
            UsageSignal(state.wallTime, if (sample and LOCKED != 0) Signal.LOCKED else Signal.UNLOCKED, systemEvent = false),
        )
    }

    private fun readSignals(start: Long, end: Long): List<UsageSignal>? {
        val results = try {
            stats.queryEvents(start, end)
        } catch (_: SecurityException) {
            return null
        } ?: return null

        val event = UsageEvents.Event()
        val signals = mutableListOf<UsageSignal>()
        while (results.hasNextEvent() && results.getNextEvent(event)) {
            val kind = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> Signal.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> Signal.PAUSED
                UsageEvents.Event.ACTIVITY_STOPPED -> Signal.STOPPED
                UsageEvents.Event.SCREEN_INTERACTIVE -> Signal.SCREEN_ON
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> Signal.SCREEN_OFF
                UsageEvents.Event.KEYGUARD_SHOWN -> Signal.LOCKED
                UsageEvents.Event.KEYGUARD_HIDDEN -> Signal.UNLOCKED
                UsageEvents.Event.DEVICE_STARTUP -> Signal.STARTUP
                UsageEvents.Event.DEVICE_SHUTDOWN -> Signal.SHUTDOWN
                else -> continue
            }
            if (kind in ACTIVITY_SIGNALS && event.packageName.isNullOrEmpty()) continue
            signals.add(UsageSignal(event.timeStamp, kind, event.packageName.orEmpty(), event.className.orEmpty()))
        }
        return signals.sortedBy { it.time }
    }

    companion object {
        private const val LOOKBACK = 72 * 60 * 60 * 1000L
        const val DELIVERY_BUFFER = 3_000L
        private const val INTERACTIVE = 1
        private const val LOCKED = 2
        private const val CLOCK_TOLERANCE = 10_000L
        private val ACTIVITY_SIGNALS = setOf(Signal.RESUMED, Signal.PAUSED, Signal.STOPPED)
    }
}
