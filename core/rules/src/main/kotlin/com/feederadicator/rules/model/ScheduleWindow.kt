package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/**
 * A single time-window during which feed blocking is active.
 *
 * Example: "Block every weekday from 09:00 to 17:00."
 *
 * @param id           Stable UUID string — used as the primary key for editing/deleting windows.
 * @param activeDays   Set of ISO day-of-week ordinals (1 = Monday … 7 = Sunday, matching
 *                     [java.time.DayOfWeek.getValue]). Stored as ints so the class stays
 *                     pure JVM without Android deps.
 * @param startHour    Hour component of the window start time (0–23, inclusive).
 * @param startMinute  Minute component of the window start time (0–59, inclusive).
 * @param endHour      Hour component of the window end time (0–23, inclusive).
 * @param endMinute    Minute component of the window end time (0–59, inclusive).
 *
 * When [startHour]*60+[startMinute] > [endHour]*60+[endMinute] the window wraps midnight
 * (e.g. 22:00–06:00). [ScheduleEvaluator] handles this case explicitly.
 */
@Serializable
data class ScheduleWindow(
    val id: String,
    val activeDays: Set<Int>,   // java.time.DayOfWeek ordinals (1–7)
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
) {
    init {
        require(id.isNotBlank())              { "id must not be blank" }
        require(activeDays.isNotEmpty())       { "activeDays must not be empty" }
        require(activeDays.all { it in 1..7 }) { "activeDays must be ISO DayOfWeek ordinals 1–7" }
        require(startHour in 0..23)            { "startHour must be 0–23" }
        require(startMinute in 0..59)          { "startMinute must be 0–59" }
        require(endHour in 0..23)              { "endHour must be 0–23" }
        require(endMinute in 0..59)            { "endMinute must be 0–59" }
    }

    companion object {
        /** Convenience set for all weekdays (Mon–Fri). */
        val WEEKDAYS: Set<Int> = setOf(1, 2, 3, 4, 5)

        /** Convenience set for all days (Mon–Sun). */
        val EVERY_DAY: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
    }
}
