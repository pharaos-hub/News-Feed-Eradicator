package com.feederadicator.feature.settings

import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.SupportedApps
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.ScheduleWindow
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [ScheduleViewModel] using an in-memory fake [AppPreferencesStore].
 * No Android SDK or device required.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ScheduleViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ─── Fake prefs ──────────────────────────────────────────────────────────

    private val fakeGlobal = MutableStateFlow(true)
    private val fakeEnabledPackages = MutableStateFlow(SupportedApps.DEFAULT_ENABLED_PACKAGES)
    private val fakeTargetsPerApp = MutableStateFlow(
        SupportedApps.ALL.associate { it.appPackage to AppPreferences.GRANULAR_TARGETS.toSet() }
    )
    private val fakeScheduleEnabled = MutableStateFlow(false)
    private val fakeScheduleWindows = MutableStateFlow<List<ScheduleWindow>>(emptyList())
    private val fakeScheduleActive = MutableStateFlow(true)

    private val fakePrefs = object : AppPreferencesStore {
        override val isGlobalBlockingEnabled: Flow<Boolean>              = fakeGlobal
        override val enabledPackages: Flow<Set<String>>                  = fakeEnabledPackages
        override val customMessage: Flow<String?>                        = MutableStateFlow(null)
        override val isOnboardingCompleted: Flow<Boolean>                = MutableStateFlow(false)
        override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = fakeTargetsPerApp
        override val isScheduleEnabled: Flow<Boolean>                    = fakeScheduleEnabled
        override val scheduleWindows: Flow<List<ScheduleWindow>>         = fakeScheduleWindows
        override val isScheduleCurrentlyActive: Flow<Boolean>            = fakeScheduleActive
        override val unlockExpiresAtMs: Flow<Long?>                      = MutableStateFlow(null)
        override val dailyUnlockMinutesUsed: Flow<Int>                   = MutableStateFlow(0)
        override val dailyCapMinutes: Flow<Int>                          = MutableStateFlow(AppPreferences.DEFAULT_DAILY_CAP_MINUTES)
        override val lastUnlockResetDate: Flow<String>                   = MutableStateFlow("")
        override val isTypedPhraseRequired: Flow<Boolean>                = MutableStateFlow(false)
        override val isStrictModeEnabled: Flow<Boolean>                  = MutableStateFlow(false)
        override val strictPinSalt: Flow<String>                         = MutableStateFlow("")
        override val strictPinHash: Flow<String>                         = MutableStateFlow("")
        override val strictDisableDelayMinutes: Flow<Int>                = MutableStateFlow(20)
        override val strictDisableRequestedAtMs: Flow<Long>              = MutableStateFlow(0L)
        override val isRemoteRuleUpdatesEnabled: Flow<Boolean>           = MutableStateFlow(false)
        override val rulesLastUpdatedMs: Flow<Long>                      = MutableStateFlow(0L)

        override suspend fun setGlobalBlockingEnabled(enabled: Boolean) { fakeGlobal.value = enabled }
        override suspend fun setAppEnabled(pkg: String, enabled: Boolean) {}
        override suspend fun setCustomMessage(message: String?) {}
        override suspend fun markOnboardingCompleted() {}
        override suspend fun setTargetEnabled(appPackage: String, target: BlockTarget, enabled: Boolean) {}
        override suspend fun setScheduleEnabled(enabled: Boolean) { fakeScheduleEnabled.value = enabled }
        override suspend fun addScheduleWindow(window: ScheduleWindow) {
            fakeScheduleWindows.value = fakeScheduleWindows.value + window
        }
        override suspend fun removeScheduleWindow(id: String) {
            fakeScheduleWindows.value = fakeScheduleWindows.value.filter { it.id != id }
        }
        override suspend fun updateScheduleWindow(window: ScheduleWindow) {
            fakeScheduleWindows.value = fakeScheduleWindows.value.map { if (it.id == window.id) window else it }
        }
        override suspend fun setScheduleCurrentlyActive(active: Boolean) { fakeScheduleActive.value = active }
        override suspend fun setUnlockExpiresAt(ms: Long?) {}
        override suspend fun setDailyUnlockMinutesUsed(m: Int) {}
        override suspend fun setDailyCapMinutes(m: Int) {}
        override suspend fun setLastUnlockResetDate(d: String) {}
        override suspend fun setTypedPhraseRequired(r: Boolean) {}
        override suspend fun setStrictModeEnabled(enabled: Boolean) {}
        override suspend fun setStrictPin(salt: String, hash: String) {}
        override suspend fun clearStrictPin() {}
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) {}
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) {}
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {}
        override suspend fun setRulesLastUpdatedMs(ms: Long) {}
    }

    private lateinit var viewModel: ScheduleViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeScheduleEnabled.value = false
        fakeScheduleWindows.value = emptyList()
        fakeScheduleActive.value = true
        viewModel = ScheduleViewModel(fakePrefs)
    }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    // ─── Initial state ───────────────────────────────────────────────────────

    @Nested
    inner class InitialState {

        @Test
        fun `schedule is disabled by default`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isScheduleEnabled).isFalse()
        }

        @Test
        fun `window list is empty by default`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().windows).isEmpty()
        }

        @Test
        fun `isCurrentlyActive is true by default`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isCurrentlyActive).isTrue()
        }
    }

    // ─── Enable / disable ────────────────────────────────────────────────────

    @Nested
    inner class EnableDisable {

        @Test
        fun `setScheduleEnabled(true) updates uiState`() = runTest {
            viewModel.setScheduleEnabled(true)
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isScheduleEnabled).isTrue()
        }

        @Test
        fun `setScheduleEnabled(false) after enable returns to disabled`() = runTest {
            viewModel.setScheduleEnabled(true)
            viewModel.setScheduleEnabled(false)
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isScheduleEnabled).isFalse()
        }
    }

    // ─── Window management ────────────────────────────────────────────────────

    @Nested
    inner class WindowManagement {

        @Test
        fun `addWindow adds a window to the list`() = runTest {
            viewModel.addWindow(ScheduleWindow.WEEKDAYS, 9, 0, 17, 0)
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().windows).hasSize(1)
        }

        @Test
        fun `addWindow returns a non-blank id`() {
            val id = viewModel.addWindow(ScheduleWindow.WEEKDAYS, 9, 0, 17, 0)
            assertThat(id).isNotEmpty()
        }

        @Test
        fun `addWindow stores correct time fields`() = runTest {
            viewModel.addWindow(setOf(1, 2, 3), 8, 30, 12, 0)
            testDispatcher.scheduler.advanceUntilIdle()
            val window = viewModel.uiState.first().windows.first()
            assertThat(window.startHour).isEqualTo(8)
            assertThat(window.startMinute).isEqualTo(30)
            assertThat(window.endHour).isEqualTo(12)
            assertThat(window.endMinute).isEqualTo(0)
            assertThat(window.activeDays).containsExactly(1, 2, 3)
        }

        @Test
        fun `removeWindow removes the matching window`() = runTest {
            val id = viewModel.addWindow(ScheduleWindow.WEEKDAYS, 9, 0, 17, 0)
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.removeWindow(id)
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().windows).isEmpty()
        }

        @Test
        fun `removeWindow with unknown id leaves list unchanged`() = runTest {
            viewModel.addWindow(ScheduleWindow.WEEKDAYS, 9, 0, 17, 0)
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.removeWindow("non-existent-id")
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().windows).hasSize(1)
        }

        @Test
        fun `windows are sorted by start time in uiState`() = runTest {
            viewModel.addWindow(ScheduleWindow.WEEKDAYS, 14, 0, 16, 0)
            viewModel.addWindow(ScheduleWindow.WEEKDAYS, 9, 0, 11, 0)
            testDispatcher.scheduler.advanceUntilIdle()
            val windows = viewModel.uiState.first().windows
            assertThat(windows[0].startHour).isEqualTo(9)
            assertThat(windows[1].startHour).isEqualTo(14)
        }
    }

    // ─── Active state ─────────────────────────────────────────────────────────

    @Nested
    inner class ActiveState {

        @Test
        fun `isCurrentlyActive reflects fake flow`() = runTest {
            fakeScheduleActive.value = false
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isCurrentlyActive).isFalse()
        }
    }

    // ─── Formatting helpers ──────────────────────────────────────────────────

    @Nested
    inner class FormattingHelpers {

        @Test
        fun `formatTime pads single-digit hour and minute`() {
            assertThat(ScheduleViewModel.formatTime(9, 5)).isEqualTo("09:05")
        }

        @Test
        fun `formatTime handles midnight`() {
            assertThat(ScheduleViewModel.formatTime(0, 0)).isEqualTo("00:00")
        }

        @Test
        fun `formatDays returns Every day for all 7 days`() {
            assertThat(ScheduleViewModel.formatDays(ScheduleWindow.EVERY_DAY)).isEqualTo("Every day")
        }

        @Test
        fun `formatDays returns Weekdays for Mon-Fri`() {
            assertThat(ScheduleViewModel.formatDays(ScheduleWindow.WEEKDAYS)).isEqualTo("Weekdays")
        }

        @Test
        fun `formatDays returns Weekends for Sat-Sun`() {
            assertThat(ScheduleViewModel.formatDays(setOf(6, 7))).isEqualTo("Weekends")
        }

        @Test
        fun `formatDays lists day abbreviations for custom sets`() {
            assertThat(ScheduleViewModel.formatDays(setOf(1, 3, 5))).isEqualTo("Mon, Wed, Fri")
        }
    }
}
