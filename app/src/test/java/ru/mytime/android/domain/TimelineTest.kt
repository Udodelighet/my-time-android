package ru.mytime.android.domain

import org.junit.Assert.*
import org.junit.Test

class TimelineTest {
    @Test
    fun foregroundTimeIsExclusiveEvenInSplitScreen() {
        val replay = replayUsage(
            unlocked(0) + listOf(
                activity(0, Signal.RESUMED, "one"),
                activity(10, Signal.RESUMED, "two"),
                activity(20, Signal.PAUSED, "two"),
                UsageSignal(25, Signal.LOCKED),
                UsageSignal(30, Signal.SCREEN_OFF),
            ),
            TimeRange(0, 40),
        )
        val totals = summarize(TimeRange(0, 40), replay.slices)
        assertEquals(mapOf("one" to 15L, "two" to 10L), totals.millisByPackage)
        assertEquals(25L, totals.totalMillis)
        assertTrue(totals.complete)
        assertNull(totals.longestSessionMillis) // session may have started before the window
    }

    @Test
    fun closedSessionIncludesAppSwitchesAndStopsOnLock() {
        val replay = replayUsage(
            listOf(
                UsageSignal(0, Signal.LOCKED),
                UsageSignal(1, Signal.SCREEN_ON),
                UsageSignal(2, Signal.UNLOCKED),
                activity(3, Signal.RESUMED, "one"),
                activity(6, Signal.RESUMED, "two"),
                UsageSignal(10, Signal.LOCKED),
                UsageSignal(14, Signal.SCREEN_OFF),
            ),
            TimeRange(0, 20),
        )
        val totals = summarize(TimeRange(0, 20), replay.slices, replay.unlocks, replay.sawKeyguard)
        assertEquals(8L, totals.totalMillis)
        assertEquals(8L, totals.longestSessionMillis)
        assertEquals(1, totals.unlocks)
        assertEquals(1L, totals.millisByPackage[SYSTEM_SURFACE])
    }

    @Test
    fun incompleteHistoryDiffersFromVerifiedZero() {
        val missing = summarize(TimeRange(0, 10), emptyList())
        val idle = summarize(TimeRange(0, 10), listOf(UsageSlice(TimeRange(0, 10), null)))
        assertFalse(missing.available)
        assertNull(missing.unlocks)
        assertTrue(idle.complete)
        assertEquals(0L, idle.totalMillis)
        assertEquals(0L, idle.longestSessionMillis)
    }

    @Test
    fun rebootClearsForegroundAndLeavesAVisibleGap() {
        val replay = replayUsage(
            unlocked(0) + listOf(
                activity(0, Signal.RESUMED, "one"),
                UsageSignal(5, Signal.SHUTDOWN),
                UsageSignal(10, Signal.STARTUP),
                UsageSignal(12, Signal.SCREEN_ON),
                UsageSignal(16, Signal.UNLOCKED),
            ),
            TimeRange(0, 20),
        )
        val totals = summarize(TimeRange(0, 20), replay.slices, replay.unlocks, replay.sawKeyguard)
        assertEquals(mapOf("one" to 5L, SYSTEM_SURFACE to 4L), totals.millisByPackage)
        assertEquals(9L, totals.observedMillis)
        assertFalse(totals.complete)
        assertNull(totals.unlocks)
        assertNull(totals.longestSessionMillis)
    }

    @Test
    fun replayUsesEarlierEventsWithoutDuplicatingThePreviousImport() {
        val events = unlocked(0) + listOf(activity(0, Signal.RESUMED, "one"), UsageSignal(12, Signal.SCREEN_OFF))
        val first = replayUsage(events, TimeRange(0, 10))
        val next = replayUsage(events, TimeRange(10, 20))
        val whole = summarize(TimeRange(0, 20), first.slices + next.slices)
        assertEquals(12L, whole.totalMillis)
        assertEquals(20L, whole.observedMillis)
        assertEquals(2L, summarize(TimeRange(10, 20), first.slices + next.slices).totalMillis)
    }

    @Test
    fun inactiveAndBackgroundActivitiesDoNotAccumulateTime() {
        val replay = replayUsage(
            unlocked(0) + listOf(activity(0, Signal.RESUMED, "one"), activity(5, Signal.PAUSED, "one")),
            TimeRange(0, 10),
        )
        assertEquals(mapOf("one" to 5L, SYSTEM_SURFACE to 5L), summarize(TimeRange(0, 10), replay.slices).millisByPackage)
    }

    @Test
    fun lossOfInitialStateLeavesUnknownTimeUntilAnAnchor() {
        val replay = replayUsage(
            listOf(activity(1, Signal.RESUMED, "one"), UsageSignal(6, Signal.SCREEN_OFF)),
            TimeRange(0, 10),
        )
        assertEquals(listOf(UsageSlice(TimeRange(6, 10), null)), replay.slices)
        assertFalse(replay.sawKeyguard)
    }

    @Test
    fun anOpenSessionCannotBeReportedAsTheLongestCompleteSession() {
        val replay = replayUsage(
            listOf(UsageSignal(0, Signal.SCREEN_OFF)) + unlocked(4),
            TimeRange(0, 10),
        )
        assertNull(summarize(TimeRange(0, 10), replay.slices).longestSessionMillis)
    }

    @Test
    fun observedScreenSnapshotCanRestoreStateWithoutInventingUnlocks() {
        val replay = replayUsage(
            listOf(
                activity(1, Signal.RESUMED, "one"),
                UsageSignal(4, Signal.SCREEN_ON, systemEvent = false),
                UsageSignal(4, Signal.LOCKED, systemEvent = false),
                UsageSignal(5, Signal.UNLOCKED, systemEvent = false),
                UsageSignal(8, Signal.SCREEN_OFF),
            ),
            TimeRange(0, 10),
        )
        val totals = summarize(TimeRange(0, 10), replay.slices, replay.unlocks, replay.sawKeyguard)
        assertEquals(3L, totals.totalMillis)
        assertEquals(6L, totals.observedMillis)
        assertTrue(replay.unlocks.isEmpty())
        assertFalse(replay.sawKeyguard)
    }

    private fun unlocked(at: Long) = listOf(UsageSignal(at, Signal.SCREEN_ON), UsageSignal(at, Signal.UNLOCKED))
    private fun activity(at: Long, signal: Signal, name: String) = UsageSignal(at, signal, name, "Main")
}
