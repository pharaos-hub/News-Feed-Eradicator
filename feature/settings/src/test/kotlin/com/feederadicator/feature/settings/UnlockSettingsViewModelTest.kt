package com.feederadicator.feature.settings

import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.ScheduleWindow
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
 * Unit tests for [UnlockSettingsViewModel].
 *
 * Uses a full in-memory fake [AppPreferencesStore] — no Android SDK required.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnlockSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ─── Mutable backing flows ───────────────────────────────────────────────

    private val fakeTypedPhrase   = MutableStateFlow(false)
    private val fakeDailyCap      = MutableStateFlow(AppPreferences.DEFAULT_DAILY_CAP_MINUTES)
    private val fakeUsedToday     = MutableStateFlow(0)

    // ─── Full fake implementing every AppPreferencesStore member ────────────

    private val fakePrefs = object : AppPreferencesStore {
        // M1-M3
        override val isGlobalBlockingEnabled: Flow<Boolean>              = MutableStateFlow(true)
        override val enabledPackages: Flow<Set<String>>                  = MutableStateFlow(emptySet())
        override val customMessage: Flow<String?>                        = MutableStateFlow(null)
        override val isOnboardingCompleted: Flow<Boolean>                = MutableStateFlow(false)
        // M4
        override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = MutableStateFlow(emptyMap())
        // M5
        override val isScheduleEnabled: Flow<Boolean>                    = MutableStateFlow(false)
        override val scheduleWindows: Flow<List<ScheduleWindow>>         = MutableStateFlow(emptyList())
        override val isScheduleCurrentlyActive: Flow<Boolean>            = MutableStateFlow(true)
        // M6
        override val unlockExpiresAtMs: Flow<Long?>                      = MutableStateFlow(null)
        override val dailyUnlockMinutesUsed: Flow<Int>                   = fakeUsedToday
        override val dailyCapMinutes: Flow<Int>                          = fakeDailyCap
        override val lastUnlockResetDate: Flow<String>                   = MutableStateFlow("")
        override val isTypedPhraseRequired: Flow<Boolean>                = fakeTypedPhrase
        // M7
        override val isStrictModeEnabled: Flow<Boolean>                  = MutableStateFlow(false)
        override val strictPinSalt: Flow<String>                         = MutableStateFlow("")
        override val strictPinHash: Flow<String>                         = MutableStateFlow("")
        override val strictDisableDelayMinutes: Flow<Int>                = MutableStateFlow(20)
        override val strictDisableRequestedAtMs: Flow<Long>              = MutableStateFlow(0L)
        // M10
        override val isRemoteRuleUpdatesEnabled: Flow<Boolean>           = MutableStateFlow(false)
        override val rulesLastUpdatedMs: Flow<Long>                      = MutableStateFlow(0L)

        // Write ops -- M1-M5
        override suspend fun setGlobalBlockingEnabled(enabled: Boolean) {}
        override suspend fun setAppEnabled(pkg: String, enabled: Boolean) {}
        override suspend fun setCustomMessage(message: String?) {}
        override suspend fun markOnboardingCompleted() {}
        override suspend fun setTargetEnabled(appPackage: String, target: BlockTarget, enabled: Boolean) {}
        override suspend fun setScheduleEnabled(enabled: Boolean) {}
        override suspend fun addScheduleWindow(window: ScheduleWindow) {}
        override suspend fun removeScheduleWindow(id: String) {}
        override suspend fun updateScheduleWindow(window: ScheduleWindow) {}
        override suspend fun setScheduleCurrentlyActive(active: Boolean) {}
        // Write ops — M6
        override suspend fun setUnlockExpiresAt(ms: Long?) {}
        override suspend fun setDailyUnlockMinutesUsed(m: Int) { fakeUsedToday.value = m }
        override suspend fun setDailyCapMinutes(m: Int) { fakeDailyCap.value = m }
        override suspend fun setLastUnlockResetDate(d: String) {}
        override suspend fun setTypedPhraseRequired(r: Boolean) { fakeTypedPhrase.value = r }
        // Write ops -- M7
        override suspend fun setStrictModeEnabled(enabled: Boolean) {}
        override suspend fun setStrictPin(salt: String, hash: String) {}
        override suspend fun clearStrictPin() {}
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) {}
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) {}
        // Write ops -- M10
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {}
        override suspend fun setRulesLastUpdatedMs(ms: Long) {}
    }

    private lateinit var viewModel: UnlockSettingsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeTypedPhrase.value = false
        fakeDailyCap.value    = AppPreferences.DEFAULT_DAILY_CAP_MINUTES
        fakeUsedToday.value   = 0
        viewModel = UnlockSettingsViewModel(fakePrefs)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ─── InitialState ────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class InitialState {

        @Test
        fun `initial state matches defaults`() = runTest(testDispatcher) {
            advanceUntilIdle()
            val state = viewModel.uiState.value
            assertThat(state.isTypedPhraseRequired).isFalse()
            assertThat(state.dailyCapMinutes).isEqualTo(AppPreferences.DEFAULT_DAILY_CAP_MINUTES)
            assertThat(state.usedTodayMinutes).isEqualTo(0)
        }

        @Test
        fun `initial state reflects pre-set prefs`() = runTest(testDispatcher) {
            fakeTypedPhrase.value = true
            fakeDailyCap.value    = 30
            fakeUsedToday.value   = 15
            // Create fresh VM with updated backing flows
            val vm = UnlockSettingsViewModel(fakePrefs)
            advanceUntilIdle()
            val state = vm.uiState.value
            assertThat(state.isTypedPhraseRequired).isTrue()
            assertThat(state.dailyCapMinutes).isEqualTo(30)
            assertThat(state.usedTodayMinutes).isEqualTo(15)
        }
    }

    // ─── TypedPhrase toggle ──────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class TypedPhraseToggle {

        @Test
        fun `setTypedPhraseRequired(true) updates state`() = runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.setTypedPhraseRequired(true)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.isTypedPhraseRequired).isTrue()
        }

        @Test
        fun `setTypedPhraseRequired(false) after true clears flag`() = runTest(testDispatcher) {
            fakeTypedPhrase.value = true
            advanceUntilIdle()
            viewModel.setTypedPhraseRequired(false)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.isTypedPhraseRequired).isFalse()
        }
    }

    // ─── DailyCap snapping ───────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DailyCapSnapping {

        @Test
        fun `setDailyCapMinutes(30) stores 30`() = runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.setDailyCapMinutes(30)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.dailyCapMinutes).isEqualTo(30)
        }

        @Test
        fun `setDailyCapMinutes(22) snaps up to 30`() = runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.setDailyCapMinutes(22)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.dailyCapMinutes).isEqualTo(30)
        }

        @Test
        fun `setDailyCapMinutes(7) snaps up to 15`() = runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.setDailyCapMinutes(7)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.dailyCapMinutes).isEqualTo(15)
        }

        @Test
        fun `setDailyCapMinutes(0) stores 0 (unlimited)`() = runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.setDailyCapMinutes(0)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.dailyCapMinutes).isEqualTo(0)
        }

        @Test
        fun `setDailyCapMinutes(15) stores 15`() = runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.setDailyCapMinutes(15)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.dailyCapMinutes).isEqualTo(15)
        }

        @Test
        fun `setDailyCapMinutes(120) stores 120`() = runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.setDailyCapMinutes(120)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.dailyCapMinutes).isEqualTo(120)
        }
    }

    // ─── UsedToday reflects pref changes ────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class UsedTodayReflection {

        @Test
        fun `usedTodayMinutes updates when backing flow changes`() = runTest(testDispatcher) {
            advanceUntilIdle()
            fakeUsedToday.value = 25
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.usedTodayMinutes).isEqualTo(25)
        }

        @Test
        fun `usedTodayMinutes is zero when backing flow is zero`() = runTest(testDispatcher) {
            fakeUsedToday.value = 10
            advanceUntilIdle()
            fakeUsedToday.value = 0
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.usedTodayMinutes).isEqualTo(0)
        }
    }
}
