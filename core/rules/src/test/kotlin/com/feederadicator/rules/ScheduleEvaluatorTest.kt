package com.feederadicator.rules

import com.feederadicator.rules.model.ScheduleWindow
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.time.LocalDateTime

/**
 * Unit tests for [ScheduleEvaluator].
 *
 * No Android SDK or device required — all tests run on the JVM.
 *
 * Helpers:
 * - [dt] builds a [LocalDateTime] from day-of-week (1=Mon…7=Sun), hour, and minute.
 * - [window] builds a [ScheduleWindow] with a stable test UUID.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ScheduleEvaluatorTest {

    // ─── Helpers ─────────────────────────────────────────────────────────────

    /** Creates a LocalDateTime at ISO day-of-week [dow] (1=Mon…7=Sun), [hour], [minute]. */
    private fun dt(dow: Int, hour: Int, minute: Int = 0): LocalDateTime {
        // 2024-01-01 is a Monday (DayOfWeek 1).
        val monday = LocalDateTime.of(2024, 1, 1, 0, 0)
        return monday.plusDays((dow - 1).toLong()).withHour(hour).withMinute(minute)
    }

    /** Creates a [ScheduleWindow] active on [days] from [sh]:[sm] to [eh]:[em]. */
    private fun window(
        days: Set<Int>,
        sh: Int, sm: Int = 0,
        eh: Int, em: Int = 0,
        id: String = "test-id",
    ) = ScheduleWindow(
        id = id,
        activeDays = days,
        startHour = sh, startMinute = sm,
        endHour = eh, endMinute = em,
    )

    private val WEEKDAYS = ScheduleWindow.WEEKDAYS
    private val EVERY_DAY = ScheduleWindow.EVERY_DAY

    // =========================================================================
    // Empty windows list
    // =========================================================================

    @Nested
    inner class EmptyWindowList {

        @Test
        fun `empty list returns true (no schedule restriction)`() {
            assertThat(ScheduleEvaluator.isBlockingActive(emptyList(), dt(1, 9))).isTrue()
        }

        @Test
        fun `empty list returns true on weekend`() {
            assertThat(ScheduleEvaluator.isBlockingActive(emptyList(), dt(6, 14))).isTrue()
        }
    }

    // =========================================================================
    // Single normal window (start < end)
    // =========================================================================

    @Nested
    inner class NormalWindow {

        private val workHours = window(WEEKDAYS, sh = 9, eh = 17)  // 09:00–17:00 Mon–Fri

        @Test
        fun `inside window on weekday returns true`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(workHours), dt(1, 12))).isTrue()
        }

        @Test
        fun `at exact start minute is inside window`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(workHours), dt(2, 9, 0))).isTrue()
        }

        @Test
        fun `at exact end minute is outside window (exclusive end)`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(workHours), dt(3, 17, 0))).isFalse()
        }

        @Test
        fun `one minute before start is outside window`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(workHours), dt(4, 8, 59))).isFalse()
        }

        @Test
        fun `on wrong day returns false even if time matches`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(workHours), dt(6, 12))).isFalse()
        }

        @Test
        fun `on Saturday (day 6) returns false for weekday window`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(workHours), dt(6, 10))).isFalse()
        }
    }

    // =========================================================================
    // Overnight window (start > end in minutes-of-day)
    // =========================================================================

    @Nested
    inner class OvernightWindow {

        // 22:00–06:00 every night
        private val nightWindow = window(EVERY_DAY, sh = 22, eh = 6)

        @Test
        fun `after start of overnight window returns true`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(nightWindow), dt(1, 23))).isTrue()
        }

        @Test
        fun `before end of overnight window (early morning) returns true`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(nightWindow), dt(2, 3))).isTrue()
        }

        @Test
        fun `at end minute of overnight window is outside (exclusive)`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(nightWindow), dt(1, 6, 0))).isFalse()
        }

        @Test
        fun `midday is outside overnight window`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(nightWindow), dt(1, 14))).isFalse()
        }
    }

    // =========================================================================
    // Multiple windows
    // =========================================================================

    @Nested
    inner class MultipleWindows {

        private val morning   = window(WEEKDAYS, sh = 7, eh = 9,  id = "morning")   // 07–09
        private val afternoon = window(WEEKDAYS, sh = 12, eh = 14, id = "afternoon") // 12–14

        @Test
        fun `inside first window returns true`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(morning, afternoon), dt(1, 8))).isTrue()
        }

        @Test
        fun `inside second window returns true`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(morning, afternoon), dt(1, 13))).isTrue()
        }

        @Test
        fun `between windows returns false`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(morning, afternoon), dt(1, 10))).isFalse()
        }

        @Test
        fun `after both windows returns false`() {
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(morning, afternoon), dt(1, 20))).isFalse()
        }
    }

    // =========================================================================
    // Edge cases
    // =========================================================================

    @Nested
    inner class EdgeCases {

        @Test
        fun `single-minute window (09_00 to 09_01) includes 09_00 but not 09_01`() {
            val w = window(EVERY_DAY, sh = 9, sm = 0, eh = 9, em = 1)
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(1, 9, 0))).isTrue()
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(1, 9, 1))).isFalse()
        }

        @Test
        fun `window covering full day (00_00 to 23_59) includes midnight and late evening`() {
            val w = window(EVERY_DAY, sh = 0, sm = 0, eh = 23, em = 59)
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(1, 0, 0))).isTrue()
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(1, 23, 58))).isTrue()
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(1, 23, 59))).isFalse()
        }

        @Test
        fun `window on single day does not apply to adjacent days`() {
            val w = window(setOf(3), sh = 10, eh = 12) // Wednesday only
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(3, 11))).isTrue()
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(2, 11))).isFalse() // Tuesday
            assertThat(ScheduleEvaluator.isBlockingActive(listOf(w), dt(4, 11))).isFalse() // Thursday
        }
    }
}
