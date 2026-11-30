package com.feederadicator.rules

import com.feederadicator.rules.model.ScheduleWindow
import java.time.LocalDateTime

/**
 * Pure-JVM evaluator that decides whether the current moment falls inside any of the
 * user's configured [ScheduleWindow]s.
 *
 * **Design contract:**
 * - An **empty** window list means "no schedule restriction" → blocking is **always active**.
 * - A **non-empty** list means "blocking is active only while inside a window."
 * - Overnight windows (start > end in minutes-of-day) are handled correctly.
 *
 * This object has zero Android SDK dependencies, enabling fast JVM unit tests.
 */
object ScheduleEvaluator {

    /**
     * Returns `true` if blocking should be active at [now], given [windows].
     *
     * @param windows The user's configured schedule windows (from [AppPreferencesStore]).
     * @param now     The current local date-time (injected for testability).
     */
    fun isBlockingActive(windows: List<ScheduleWindow>, now: LocalDateTime): Boolean {
        // No windows configured → no schedule restriction, always block.
        if (windows.isEmpty()) return true
        return windows.any { window -> isInWindow(window, now) }
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private fun isInWindow(window: ScheduleWindow, now: LocalDateTime): Boolean {
        // ISO DayOfWeek.getValue() returns 1=MON … 7=SUN, same convention as window.activeDays.
        if (now.dayOfWeek.value !in window.activeDays) return false

        val nowMinutes   = now.hour * 60 + now.minute
        val startMinutes = window.startHour * 60 + window.startMinute
        val endMinutes   = window.endHour * 60 + window.endMinute

        return if (startMinutes <= endMinutes) {
            // Normal window (e.g. 09:00–17:00): inclusive start, exclusive end.
            nowMinutes in startMinutes until endMinutes
        } else {
            // Overnight window (e.g. 22:00–06:00): active after start OR before end.
            nowMinutes >= startMinutes || nowMinutes < endMinutes
        }
    }
}
