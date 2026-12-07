package ru.mytime.android.domain

data class TimeRange(val start: Long, val end: Long) {
    init { require(start <= end) }

    val duration get() = end - start

    fun intersect(other: TimeRange): TimeRange? {
        val left = maxOf(start, other.start)
        val right = minOf(end, other.end)
        return if (right > left) TimeRange(left, right) else null
    }
}

enum class Signal {
    RESUMED, PAUSED, STOPPED, SCREEN_ON, SCREEN_OFF, LOCKED, UNLOCKED, STARTUP, SHUTDOWN,
}

data class UsageSignal(
    val time: Long,
    val kind: Signal,
    val packageName: String = "",
    val activity: String = "",
    val systemEvent: Boolean = true,
)

/** A null owner represents a known screen-off or locked interval. Unknown time has no slice. */
data class UsageSlice(val range: TimeRange, val owner: String?)
data class Replay(val slices: List<UsageSlice>, val unlocks: List<Long>, val sawKeyguard: Boolean)

const val SYSTEM_SURFACE = "<system>"

fun replayUsage(events: List<UsageSignal>, window: TimeRange): Replay {
    val slices = mutableListOf<UsageSlice>()
    val unlocks = mutableListOf<Long>()
    val foreground = linkedMapOf<Pair<String, String>, String>()
    var interactive: Boolean? = null
    var locked: Boolean? = null
    var sawKeyguard = false
    var previouslyLockedByEvent = false
    var cursor = events.firstOrNull()?.time ?: return Replay(emptyList(), emptyList(), false)

    fun append(until: Long) {
        val span = TimeRange(cursor, until).intersect(window) ?: return
        val owner = when {
            interactive == false || locked == true -> null
            interactive == true && locked == false -> foreground.values.lastOrNull() ?: SYSTEM_SURFACE
            else -> return
        }
        val last = slices.lastOrNull()
        if (last != null && last.owner == owner && last.range.end == span.start) {
            slices[slices.lastIndex] = UsageSlice(TimeRange(last.range.start, span.end), owner)
        } else {
            slices.add(UsageSlice(span, owner))
        }
    }

    for (event in events) {
        if (event.time >= window.end) break
        append(event.time)
        cursor = event.time
        val activity = event.packageName to event.activity
        when (event.kind) {
            Signal.RESUMED -> {
                foreground.remove(activity)
                foreground[activity] = event.packageName
            }
            Signal.PAUSED, Signal.STOPPED -> foreground.remove(activity)
            Signal.SCREEN_ON -> interactive = true
            Signal.SCREEN_OFF -> interactive = false
            Signal.LOCKED -> {
                locked = true
                previouslyLockedByEvent = previouslyLockedByEvent || event.systemEvent
                sawKeyguard = sawKeyguard || event.systemEvent
            }
            Signal.UNLOCKED -> {
                if (previouslyLockedByEvent && event.systemEvent && event.time >= window.start) unlocks.add(event.time)
                previouslyLockedByEvent = false
                locked = false
                sawKeyguard = sawKeyguard || event.systemEvent
            }
            Signal.SHUTDOWN, Signal.STARTUP -> {
                foreground.clear()
                // Shutdown delivery can precede actual power-off. Leave the gap unobserved.
                interactive = null
                locked = null
                previouslyLockedByEvent = false
            }
        }
    }
    append(window.end)
    return Replay(slices, unlocks, sawKeyguard)
}

data class UsageTotals(
    val millisByPackage: Map<String, Long>,
    val observedMillis: Long,
    val requestedMillis: Long,
    val unlocks: Int?,
    val longestSessionMillis: Long?,
) {
    val totalMillis get() = millisByPackage.values.sum()
    val available get() = observedMillis > 0
    val complete get() = available && observedMillis == requestedMillis
    val hasDisplayableTotal get() = complete || totalMillis > 0
}

fun summarize(
    window: TimeRange,
    slices: List<UsageSlice>,
    unlocks: List<Long> = emptyList(),
    sawKeyguard: Boolean = false,
): UsageTotals {
    var observed = 0L
    var longest = 0L
    var activeRun = 0L
    var previousEnd = window.start
    var firstActive: Long? = null
    var endOfLastActive: Long? = null
    val packages = mutableMapOf<String, Long>()

    for (slice in slices) {
        val clip = slice.range.intersect(window) ?: continue
        observed += clip.duration
        if (slice.owner == null || clip.start != previousEnd) activeRun = 0
        if (slice.owner != null) {
            packages[slice.owner] = (packages[slice.owner] ?: 0L) + clip.duration
            activeRun += clip.duration
            longest = maxOf(longest, activeRun)
            if (firstActive == null) firstActive = clip.start
            endOfLastActive = clip.end
        }
        previousEnd = clip.end
    }
    val complete = observed > 0 && observed == window.duration
    val longestClosed = complete && firstActive != window.start && endOfLastActive != window.end
    return UsageTotals(
        packages.toMap(),
        observed,
        window.duration,
        if (complete && sawKeyguard) unlocks.count { it >= window.start && it < window.end } else null,
        if (longestClosed) longest else null,
    )
}
