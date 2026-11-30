package com.feederadicator.rules

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [StatsCalculator].
 *
 * Pure JVM — no Android SDK required.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StatsCalculatorTest {

    // "today" anchor for deterministic tests: Jan 8 2024 UTC = day 19730
    private val TODAY_MS  = 19_730L * StatsCalculator.MS_PER_DAY
    private val DAY       = StatsCalculator.MS_PER_DAY

    // ── computeStreak ─────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class ComputeStreak {

        @Test
        fun `returns 0 when no active days`() {
            assertThat(StatsCalculator.computeStreak(emptyList(), TODAY_MS)).isEqualTo(0)
        }

        @Test
        fun `returns 0 when today has no events`() {
            val yesterday = TODAY_MS - DAY
            assertThat(StatsCalculator.computeStreak(listOf(yesterday), TODAY_MS)).isEqualTo(0)
        }

        @Test
        fun `returns 1 when only today has events`() {
            assertThat(StatsCalculator.computeStreak(listOf(TODAY_MS), TODAY_MS)).isEqualTo(1)
        }

        @Test
        fun `returns 3 for three consecutive days ending today`() {
            val days = listOf(TODAY_MS - 2 * DAY, TODAY_MS - DAY, TODAY_MS)
            assertThat(StatsCalculator.computeStreak(days, TODAY_MS)).isEqualTo(3)
        }

        @Test
        fun `breaks streak on gap`() {
            // Today + yesterday, but not 2 days ago — gap breaks to 2
            val days = listOf(TODAY_MS - 3 * DAY, TODAY_MS - DAY, TODAY_MS)
            assertThat(StatsCalculator.computeStreak(days, TODAY_MS)).isEqualTo(2)
        }

        @Test
        fun `counts only consecutive tail ending today`() {
            // 7 days, gap in middle
            val days = (0..6).map { TODAY_MS - it * DAY }.reversed()
                .filterIndexed { idx, _ -> idx != 3 }  // remove 3-days-ago
            assertThat(StatsCalculator.computeStreak(days, TODAY_MS)).isEqualTo(3)
        }
    }

    // ── formatTimeSaved ───────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class FormatTimeSaved {

        @Test
        fun `0 ms returns "0 min"`() {
            assertThat(StatsCalculator.formatTimeSaved(0L)).isEqualTo("0 min")
        }

        @Test
        fun `negative ms returns "0 min"`() {
            assertThat(StatsCalculator.formatTimeSaved(-1000L)).isEqualTo("0 min")
        }

        @Test
        fun `under 1 minute returns "less than 1 min"`() {
            assertThat(StatsCalculator.formatTimeSaved(30_000L)).isEqualTo("< 1 min")
        }

        @Test
        fun `exactly 1 minute returns "1m"`() {
            assertThat(StatsCalculator.formatTimeSaved(60_000L)).isEqualTo("1m")
        }

        @Test
        fun `45 minutes returns "45m"`() {
            assertThat(StatsCalculator.formatTimeSaved(45 * 60_000L)).isEqualTo("45m")
        }

        @Test
        fun `exactly 1 hour returns "1h"`() {
            assertThat(StatsCalculator.formatTimeSaved(60 * 60_000L)).isEqualTo("1h")
        }

        @Test
        fun `1h 30m returns "1h 30m"`() {
            assertThat(StatsCalculator.formatTimeSaved(90 * 60_000L)).isEqualTo("1h 30m")
        }

        @Test
        fun `2h 0m returns "2h" (no trailing 0m)`() {
            assertThat(StatsCalculator.formatTimeSaved(120 * 60_000L)).isEqualTo("2h")
        }
    }

    // ── computeWeeklyBars ─────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class ComputeWeeklyBars {

        @Test
        fun `returns exactly 7 bars`() {
            val bars = StatsCalculator.computeWeeklyBars(emptyList(), TODAY_MS)
            assertThat(bars).hasSize(7)
        }

        @Test
        fun `all bars are 0 when no events`() {
            val bars = StatsCalculator.computeWeeklyBars(emptyList(), TODAY_MS)
            assertThat(bars.all { it.minutes == 0 }).isTrue()
        }

        @Test
        fun `event today appears in last bar`() {
            val event = Pair(TODAY_MS + 3600_000L, TODAY_MS + 5400_000L)  // 30 min today
            val bars = StatsCalculator.computeWeeklyBars(listOf(event), TODAY_MS)
            assertThat(bars.last().minutes).isEqualTo(30)
        }

        @Test
        fun `open events (endMs=0) are skipped`() {
            val event = Pair(TODAY_MS + 1000L, 0L)
            val bars = StatsCalculator.computeWeeklyBars(listOf(event), TODAY_MS)
            assertThat(bars.all { it.minutes == 0 }).isTrue()
        }

        @Test
        fun `events older than 7 days are excluded`() {
            val event = Pair(TODAY_MS - 8 * DAY, TODAY_MS - 8 * DAY + 60_000L)
            val bars = StatsCalculator.computeWeeklyBars(listOf(event), TODAY_MS)
            assertThat(bars.all { it.minutes == 0 }).isTrue()
        }
    }
}
