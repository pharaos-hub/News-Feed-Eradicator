package com.feederadicator.feature.settings

import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.StrictModeEvaluator
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.ScheduleWindow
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
 * Unit tests for [StrictModeSettingsViewModel].
 *
 * Pure JVM — no Android SDK required.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StrictModeSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ── Backing flows ─────────────────────────────────────────────────────────

    private val fakeStrictEnabled   = MutableStateFlow(false)
    private val fakePinSalt         = MutableStateFlow("")
    private val fakePinHash         = MutableStateFlow("")
    private val fakeDelayMin        = MutableStateFlow(StrictModeEvaluator.DEFAULT_DISABLE_DELAY_MINUTES)
    private val fakeRequestedAt     = MutableStateFlow(0L)

    private val fakePrefs = object : AppPreferencesStore {
        override val isGlobalBlockingEnabled: Flow<Boolean>              = MutableStateFlow(true)
        override val enabledPackages: Flow<Set<String>>                  = MutableStateFlow(emptySet())
        override val customMessage: Flow<String?>                        = MutableStateFlow(null)
        override val isOnboardingCompleted: Flow<Boolean>                = MutableStateFlow(false)
        override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = MutableStateFlow(emptyMap())
        override val isScheduleEnabled: Flow<Boolean>                    = MutableStateFlow(false)
        override val scheduleWindows: Flow<List<ScheduleWindow>>         = MutableStateFlow(emptyList())
        override val isScheduleCurrentlyActive: Flow<Boolean>            = MutableStateFlow(true)
        override val unlockExpiresAtMs: Flow<Long?>                      = MutableStateFlow(null)
        override val dailyUnlockMinutesUsed: Flow<Int>                   = MutableStateFlow(0)
        override val dailyCapMinutes: Flow<Int>                          = MutableStateFlow(AppPreferences.DEFAULT_DAILY_CAP_MINUTES)
        override val lastUnlockResetDate: Flow<String>                   = MutableStateFlow("")
        override val isTypedPhraseRequired: Flow<Boolean>                = MutableStateFlow(false)
        override val isStrictModeEnabled: Flow<Boolean>                  = fakeStrictEnabled
        override val strictPinSalt: Flow<String>                         = fakePinSalt
        override val strictPinHash: Flow<String>                         = fakePinHash
        override val strictDisableDelayMinutes: Flow<Int>                = fakeDelayMin
        override val strictDisableRequestedAtMs: Flow<Long>              = fakeRequestedAt
        override val isRemoteRuleUpdatesEnabled: Flow<Boolean>           = MutableStateFlow(false)
        override val rulesLastUpdatedMs: Flow<Long>                      = MutableStateFlow(0L)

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
        override suspend fun setUnlockExpiresAt(ms: Long?) {}
        override suspend fun setDailyUnlockMinutesUsed(m: Int) {}
        override suspend fun setDailyCapMinutes(m: Int) {}
        override suspend fun setLastUnlockResetDate(d: String) {}
        override suspend fun setTypedPhraseRequired(r: Boolean) {}
        override suspend fun setStrictModeEnabled(enabled: Boolean) { fakeStrictEnabled.value = enabled }
        override suspend fun setStrictPin(salt: String, hash: String) {
            fakePinSalt.value = salt; fakePinHash.value = hash
        }
        override suspend fun clearStrictPin() { fakePinSalt.value = ""; fakePinHash.value = "" }
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) { fakeDelayMin.value = minutes }
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) { fakeRequestedAt.value = requestedAtMs }
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {}
        override suspend fun setRulesLastUpdatedMs(ms: Long) {}
    }

    private lateinit var viewModel: StrictModeSettingsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeStrictEnabled.value = false
        fakePinSalt.value       = ""
        fakePinHash.value       = ""
        fakeDelayMin.value      = StrictModeEvaluator.DEFAULT_DISABLE_DELAY_MINUTES
        fakeRequestedAt.value   = 0L
        viewModel = StrictModeSettingsViewModel(fakePrefs)
    }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    // ── InitialState ──────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class InitialState {

        @Test
        fun `default state: strict OFF, no PIN, default delay`() = runTest(testDispatcher) {
            advanceUntilIdle()
            val state = viewModel.uiState.value
            assertThat(state.isEnabled).isFalse()
            assertThat(state.hasPin).isFalse()
            assertThat(state.delayMinutes).isEqualTo(StrictModeEvaluator.DEFAULT_DISABLE_DELAY_MINUTES)
            assertThat(state.disableRequestedAtMs).isEqualTo(0L)
            assertThat(state.remainingDelayMs).isEqualTo(0L)
        }
    }

    // ── StrictModeOn ──────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class StrictModeOn {

        @Test
        fun `state reflects strict enabled when prefs change`() = runTest(testDispatcher) {
            fakeStrictEnabled.value = true
            fakePinHash.value = "somehash"
            advanceUntilIdle()
            val state = viewModel.uiState.value
            assertThat(state.isEnabled).isTrue()
            assertThat(state.hasPin).isTrue()
        }
    }

    // ── DelayRemaining ────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DelayRemaining {

        @Test
        fun `remainingDelayMs is 0 when no request pending`() = runTest(testDispatcher) {
            fakeRequestedAt.value = 0L
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.remainingDelayMs).isEqualTo(0L)
        }

        @Test
        fun `remainingDelayMs > 0 when request pending and not expired`() = runTest(testDispatcher) {
            // Set requestedAt to now so the delay hasn't expired
            fakeRequestedAt.value = System.currentTimeMillis()
            fakeDelayMin.value = 10
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.remainingDelayMs).isGreaterThan(0L)
        }
    }

    // ── DelayMinutes ──────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DelayMinutes {

        @Test
        fun `delayMinutes reflects pref flow`() = runTest(testDispatcher) {
            fakeDelayMin.value = 30
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.delayMinutes).isEqualTo(30)
        }

        @Test
        fun `delayMinutes 0 is reflected`() = runTest(testDispatcher) {
            fakeDelayMin.value = 0
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.delayMinutes).isEqualTo(0)
        }
    }
}
