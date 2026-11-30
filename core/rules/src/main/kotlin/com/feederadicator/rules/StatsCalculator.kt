package com.feederadicator.rules

/**
 * Pure-JVM (no Android SDK) helper for computing stats shown on the dashboard (M8).
 *
 * All inputs use epoch milliseconds (UTC) so there is no dependency on `java.time.*`
 * Android API level gating.
 */
object StatsCalculator {

    // ── Streak ────────────────────────────────────────────────────────────────

    /**
     * Counts consecutive calendar days (UTC) ending on or including [todayEpochMs] that
     * have at least one block event.
     *
     * [activeDayEpochMs] is the list of **day-start** epoch ms (UTC midnight) returned
     * by the DAO — each value is `(eventStartMs / 86_400_000) * 86_400_000`.
     *
     * - If today has no events the streak is 0 (not broken; the day isn't over yet, but
     *   we conservatively show 0 until the first block fires).
     * - If today has events the streak is the length of the consecutive run ending today.
     */
    fun computeStreak(activeDayEpochMs: List<Long>, todayEpochMs: Long): Int {
        val todayDay = todayEpochMs / MS_PER_DAY
        val activeDays = activeDayEpochMs.map { it / MS_PER_DAY }.toSortedSet()
        if (todayDay !in activeDays) return 0

        var streak = 0
        var cursor = todayDay
        while (cursor in activeDays) {
            streak++
            cursor--
        }
        return streak
    }

    // ── Time formatting ───────────────────────────────────────────────────────

    /**
     * Formats [totalMs] as a human-readable string:
     * - `< 1 min` for durations under a minute
     * - `Xm` for durations under an hour
     * - `Xh Ym` for durations over an hour (Y=0 omitted: `Xh`)
     */
    fun formatTimeSaved(totalMs: Long): String {
        if (totalMs <= 0L) return "0 min"
        val totalMinutes = totalMs / 60_000L
        if (totalMinutes == 0L) return "< 1 min"
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours == 0L -> "${minutes}m"
            minutes == 0L -> "${hours}h"
            else -> "${hours}h ${minutes}m"
        }
    }

    // ── 7-day bar chart ───────────────────────────────────────────────────────

    /**
     * Returns a 7-element list of [DayBarData] for the chart, ordered oldest → newest,
     * representing the last 7 calendar days (UTC) ending on [todayEpochMs].
     *
     * [events] is a list of `(startMs, endMs)` pairs; events with `endMs == 0` (open /
     * still in progress) are skipped.
     *
     * [tzOffsetMs] is the user's UTC offset in ms (e.g. +6h = `6 * 3_600_000`). Used only
     * for day labels; all bucketing is done in UTC for simplicity.
     */
    fun computeWeeklyBars(
        events: List<Pair<Long, Long>>,
        todayEpochMs: Long,
        tzOffsetMs: Long = 0L,
    ): List<DayBarData> {
        val todayDay = todayEpochMs / MS_PER_DAY
        // Build a map: day index → total minutes blocked
        val minutesByDay = mutableMapOf<Long, Int>()
        for ((start, end) in events) {
            if (end == 0L || end <= start) continue
            val day = start / MS_PER_DAY
            val durationMin = ((end - start) / 60_000L).toInt().coerceAtLeast(0)
            minutesByDay[day] = (minutesByDay[day] ?: 0) + durationMin
        }

        return (6 downTo 0).reversed().map { daysBack ->
            val day = todayDay - daysBack
            val label = dayLabel(day, tzOffsetMs)
            DayBarData(label = label, minutes = minutesByDay[day] ?: 0)
        }
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private fun dayLabel(dayIndex: Long, tzOffsetMs: Long): String {
        // Simple day-of-week abbreviation using modular arithmetic
        // Day index 0 = Thursday Jan 1 1970 UTC
        val dayOfWeek = ((dayIndex % 7) + 7) % 7  // 0=Thu,1=Fri,2=Sat,3=Sun,4=Mon,5=Tue,6=Wed
        return DAY_LABELS[dayOfWeek.toInt()]
    }

    private val DAY_LABELS = arrayOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed")

    const val MS_PER_DAY = 86_400_000L
}

/** One bar in the weekly chart. */
data class DayBarData(
    val label: String,
    val minutes: Int,
)
