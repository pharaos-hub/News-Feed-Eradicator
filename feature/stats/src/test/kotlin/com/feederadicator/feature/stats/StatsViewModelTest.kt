package com.feederadicator.feature.stats

import com.feederadicator.data.db.BlockEventEntity
import com.feederadicator.data.db.BlockEventRepository
import com.feederadicator.rules.StatsCalculator
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [StatsViewModel].
 *
 * Uses a fake [BlockEventRepository] backed by [MutableStateFlow]s — no Room or Android
 * SDK required.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StatsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ── Fake repository backing flows ─────────────────────────────────────────

    private val fakeTotalMs  = MutableStateFlow<Long?>(null)
    private val fakeActiveDays = MutableStateFlow<List<Long>>(emptyList())
    private val fakeEvents   = MutableStateFlow<List<BlockEventEntity>>(emptyList())

    private val fakeRepo = object : BlockEventRepository(
        dao = throw UnsupportedOperationException("DAO not used in fake"),
    ) {
        override fun getTotalBlockedMs(fromMs: Long): Flow<Long?> = fakeTotalMs
        override fun getActiveDaysSince(fromMs: Long): Flow<List<Long>> = fakeActiveDays
        override fun getEventsSince(fromMs: Long): Flow<List<BlockEventEntity>> = fakeEvents
    }

    private lateinit var viewModel: StatsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeTotalMs.value    = null
        fakeActiveDays.value = emptyList()
        fakeEvents.value     = emptyList()
        viewModel = StatsViewModel(fakeRepo)
    }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    // ── InitialState ──────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class InitialState {

        @Test
        fun `initial state isLoading = true`() {
            assertThat(viewModel.uiState.value.isLoading).isTrue()
        }
    }

    // ── TimeSaved ─────────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class TimeSaved {

        @Test
        fun `null totalMs shows "0 min"`() = runTest(testDispatcher) {
            fakeTotalMs.value = null
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.totalTimeSaved).isEqualTo("0 min")
        }

        @Test
        fun `45 minutes shows "45m"`() = runTest(testDispatcher) {
            fakeTotalMs.value = 45 * 60_000L
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.totalTimeSaved).isEqualTo("45m")
        }

        @Test
        fun `90 minutes shows "1h 30m"`() = runTest(testDispatcher) {
            fakeTotalMs.value = 90 * 60_000L
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.totalTimeSaved).isEqualTo("1h 30m")
        }
    }

    // ── Streak ────────────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class Streak {

        @Test
        fun `empty active days gives streak 0`() = runTest(testDispatcher) {
            fakeActiveDays.value = emptyList()
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.streakDays).isEqualTo(0)
        }

        @Test
        fun `two consecutive days ending today gives streak 2`() = runTest(testDispatcher) {
            val todayMs = (System.currentTimeMillis() / StatsCalculator.MS_PER_DAY) *
                           StatsCalculator.MS_PER_DAY
            fakeActiveDays.value = listOf(todayMs - StatsCalculator.MS_PER_DAY, todayMs)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.streakDays).isEqualTo(2)
        }
    }

    // ── WeeklyBars ────────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class WeeklyBars {

        @Test
        fun `empty events gives 7 bars all zero`() = runTest(testDispatcher) {
            fakeEvents.value = emptyList()
            advanceUntilIdle()
            val bars = viewModel.uiState.value.weeklyBars
            assertThat(bars).hasSize(7)
            assertThat(bars.all { it.minutes == 0 }).isTrue()
        }

        @Test
        fun `completed event today appears in last bar`() = runTest(testDispatcher) {
            val todayMs = (System.currentTimeMillis() / StatsCalculator.MS_PER_DAY) *
                           StatsCalculator.MS_PER_DAY
            fakeEvents.value = listOf(
                BlockEventEntity(
                    id = 1,
                    appPackage = "com.instagram.android",
                    targetType = "HOME_FEED",
                    startMs = todayMs + 3600_000L,
                    endMs   = todayMs + 5400_000L,  // 30 min
                )
            )
            advanceUntilIdle()
            val bars = viewModel.uiState.value.weeklyBars
            assertThat(bars.last().minutes).isEqualTo(30)
        }

        @Test
        fun `open event (endMs=0) is excluded from bars`() = runTest(testDispatcher) {
            val todayMs = (System.currentTimeMillis() / StatsCalculator.MS_PER_DAY) *
                           StatsCalculator.MS_PER_DAY
            fakeEvents.value = listOf(
                BlockEventEntity(
                    id = 2,
                    appPackage = "com.facebook.katana",
                    targetType = "HOME_FEED",
                    startMs = todayMs + 1000L,
                    endMs   = 0L,  // open
                )
            )
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.weeklyBars.all { it.minutes == 0 }).isTrue()
        }
    }

    // ── IsLoading cleared ─────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class LoadingCleared {

        @Test
        fun `isLoading is false after first emission`() = runTest(testDispatcher) {
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.isLoading).isFalse()
        }
    }
}
