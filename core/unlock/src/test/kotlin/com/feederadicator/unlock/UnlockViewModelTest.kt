package com.feederadicator.unlock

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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [UnlockViewModel] using fake [AppPreferencesStore] and [UnlockManager].
 * No Android SDK or device required.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnlockViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ─── Fake unlock manager ─────────────────────────────────────────────────

    private var lastGrantedDuration: Int? = null
    private var unlockCancelled = false
    private var unlockGrantResult: UnlockResult = UnlockResult.Granted(5, System.currentTimeMillis() + 300_000)

    private val fakeUnlockManager = object : UnlockManager(
        context = FakeContext(),
        appPreferences = buildFakePrefs(),
    ) {
        override suspend fun requestUnlock(durationMinutes: Int): UnlockResult {
            lastGrantedDuration = durationMinutes
            return unlockGrantResult
        }
        override suspend fun cancelUnlock() { unlockCancelled = true }
        override suspend fun onUnlockExpired() {}
    }

    // ─── Fake prefs ──────────────────────────────────────────────────────────

    private val fakeUsedMinutes = MutableStateFlow(0)
    private val fakeCapMinutes = MutableStateFlow(AppPreferences.DEFAULT_DAILY_CAP_MINUTES)
    private val fakeTypedPhrase = MutableStateFlow(false)

    private fun buildFakePrefs(): AppPreferencesStore = object : AppPreferencesStore {
        override val isGlobalBlockingEnabled: Flow<Boolean>              = MutableStateFlow(true)
        override val enabledPackages: Flow<Set<String>>                  = MutableStateFlow(SupportedApps.DEFAULT_ENABLED_PACKAGES)
        override val customMessage: Flow<String?>                        = MutableStateFlow(null)
        override val isOnboardingCompleted: Flow<Boolean>                = MutableStateFlow(false)
        override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = MutableStateFlow(emptyMap())
        override val isScheduleEnabled: Flow<Boolean>                    = MutableStateFlow(false)
        override val scheduleWindows: Flow<List<ScheduleWindow>>         = MutableStateFlow(emptyList())
        override val isScheduleCurrentlyActive: Flow<Boolean>            = MutableStateFlow(true)
        override val unlockExpiresAtMs: Flow<Long?>                      = MutableStateFlow(null)
        override val dailyUnlockMinutesUsed: Flow<Int>                   = fakeUsedMinutes
        override val dailyCapMinutes: Flow<Int>                          = fakeCapMinutes
        override val lastUnlockResetDate: Flow<String>                   = MutableStateFlow("")
        override val isTypedPhraseRequired: Flow<Boolean>                = fakeTypedPhrase
        override val isStrictModeEnabled: Flow<Boolean>                  = MutableStateFlow(false)
        override val strictPinSalt: Flow<String>                         = MutableStateFlow("")
        override val strictPinHash: Flow<String>                         = MutableStateFlow("")
        override val strictDisableDelayMinutes: Flow<Int>                = MutableStateFlow(20)
        override val strictDisableRequestedAtMs: Flow<Long>              = MutableStateFlow(0L)
        override val isRemoteRuleUpdatesEnabled: Flow<Boolean>           = MutableStateFlow(false)
        override val rulesLastUpdatedMs: Flow<Long>                      = MutableStateFlow(0L)

        override suspend fun setGlobalBlockingEnabled(e: Boolean) {}
        override suspend fun setAppEnabled(p: String, e: Boolean) {}
        override suspend fun setCustomMessage(m: String?) {}
        override suspend fun markOnboardingCompleted() {}
        override suspend fun setTargetEnabled(p: String, t: BlockTarget, e: Boolean) {}
        override suspend fun setScheduleEnabled(e: Boolean) {}
        override suspend fun addScheduleWindow(w: ScheduleWindow) {}
        override suspend fun removeScheduleWindow(id: String) {}
        override suspend fun updateScheduleWindow(w: ScheduleWindow) {}
        override suspend fun setScheduleCurrentlyActive(a: Boolean) {}
        override suspend fun setUnlockExpiresAt(ms: Long?) {}
        override suspend fun setDailyUnlockMinutesUsed(m: Int) { fakeUsedMinutes.value = m }
        override suspend fun setDailyCapMinutes(m: Int) { fakeCapMinutes.value = m }
        override suspend fun setLastUnlockResetDate(d: String) {}
        override suspend fun setTypedPhraseRequired(r: Boolean) { fakeTypedPhrase.value = r }
        override suspend fun setStrictModeEnabled(enabled: Boolean) {}
        override suspend fun setStrictPin(salt: String, hash: String) {}
        override suspend fun clearStrictPin() {}
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) {}
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) {}
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {}
        override suspend fun setRulesLastUpdatedMs(ms: Long) {}
    }

    private lateinit var viewModel: UnlockViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        lastGrantedDuration = null
        unlockCancelled = false
        fakeUsedMinutes.value = 0
        fakeCapMinutes.value = AppPreferences.DEFAULT_DAILY_CAP_MINUTES
        fakeTypedPhrase.value = false
        unlockGrantResult = UnlockResult.Granted(5, System.currentTimeMillis() + 300_000)
        viewModel = UnlockViewModel(fakeUnlockManager, buildFakePrefs())
    }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    // ─── Initial state ───────────────────────────────────────────────────────

    @Nested
    inner class InitialState {

        @Test
        fun `starts in Idle with default duration`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first() as UnlockUiState.Idle
            assertThat(state.selectedDuration).isEqualTo(5)
        }

        @Test
        fun `Idle has all 3 available durations`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first() as UnlockUiState.Idle
            assertThat(state.availableDurations).containsExactly(5, 10, 15).inOrder()
        }

        @Test
        fun `Idle reflects countdown friction mode by default`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first() as UnlockUiState.Idle
            assertThat(state.frictionMode).isEqualTo(FrictionMode.COUNTDOWN)
        }
    }

    // ─── Duration selection ───────────────────────────────────────────────────

    @Nested
    inner class DurationSelection {

        @Test
        fun `selectDuration updates selectedDuration`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.selectDuration(15)
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first() as UnlockUiState.Idle
            assertThat(state.selectedDuration).isEqualTo(15)
        }

        @Test
        fun `selectDuration is no-op when not in Idle`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()  // → Countdown
            viewModel.selectDuration(15)
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first()).isInstanceOf(UnlockUiState.Countdown::class.java)
        }
    }

    // ─── Countdown friction ───────────────────────────────────────────────────

    @Nested
    inner class CountdownFriction {

        @Test
        fun `startFriction with COUNTDOWN mode transitions to Countdown`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first()).isInstanceOf(UnlockUiState.Countdown::class.java)
        }

        @Test
        fun `Countdown starts at COUNTDOWN_SECONDS`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first() as UnlockUiState.Countdown
            assertThat(state.secondsRemaining).isEqualTo(UnlockViewModel.COUNTDOWN_SECONDS)
        }

        @Test
        fun `cancelFriction from Countdown returns to Idle`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            viewModel.cancelFriction()
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first()).isInstanceOf(UnlockUiState.Idle::class.java)
        }
    }

    // ─── Typed-phrase friction ────────────────────────────────────────────────

    @Nested
    inner class TypedPhraseFriction {

        @BeforeEach
        fun enableTypedPhrase() {
            fakeTypedPhrase.value = true
            viewModel = UnlockViewModel(fakeUnlockManager, buildFakePrefs())
        }

        @Test
        fun `startFriction with TYPED_PHRASE mode transitions to TypedPhrase`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first()).isInstanceOf(UnlockUiState.TypedPhrase::class.java)
        }

        @Test
        fun `typing correct phrase sets isMatch = true`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onPhraseChanged(UnlockViewModel.REQUIRED_PHRASE)
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first() as UnlockUiState.TypedPhrase
            assertThat(state.isMatch).isTrue()
        }

        @Test
        fun `typing wrong phrase keeps isMatch = false`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            viewModel.onPhraseChanged("wrong phrase")
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first() as UnlockUiState.TypedPhrase
            assertThat(state.isMatch).isFalse()
        }

        @Test
        fun `confirmUnlock with matching phrase calls requestUnlock`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            viewModel.onPhraseChanged(UnlockViewModel.REQUIRED_PHRASE)
            viewModel.confirmUnlock()
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(lastGrantedDuration).isEqualTo(5)
        }

        @Test
        fun `confirmUnlock with wrong phrase is no-op`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            viewModel.onPhraseChanged("wrong")
            viewModel.confirmUnlock()
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(lastGrantedDuration).isNull()
        }
    }

    // ─── Grant / cap-reached ─────────────────────────────────────────────────

    @Nested
    inner class GrantAndCapReached {

        @Test
        fun `successful unlock transitions to Granted`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.confirmUnlock()
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first()).isInstanceOf(UnlockUiState.Granted::class.java)
        }

        @Test
        fun `cap-reached result transitions to CapReached state`() = runTest {
            unlockGrantResult = UnlockResult.DeniedCapReached(60, 60)
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.startFriction()
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.confirmUnlock()
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first()).isInstanceOf(UnlockUiState.CapReached::class.java)
        }
    }

    // ─── Fake context stub ────────────────────────────────────────────────────

    private class FakeContext : android.content.ContextWrapper(null)
}
