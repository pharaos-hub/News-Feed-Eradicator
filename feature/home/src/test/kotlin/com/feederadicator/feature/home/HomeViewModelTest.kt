package com.feederadicator.feature.home

import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.util.PermissionChecker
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
 * Unit tests for [HomeViewModel].
 *
 * Uses fake implementations of [AppPreferencesStore] and [PermissionChecker] so no
 * Android SDK or device is required.
 *
 * Updated for M4: fake now implements [AppPreferencesStore.enabledTargetsPerApp] and
 * [AppPreferencesStore.setTargetEnabled(appPackage, target, enabled)].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ─── Fakes ───────────────────────────────────────────────────────────────

    private val fakeGlobal    = MutableStateFlow(true)
    private val fakeEnabled   = MutableStateFlow(SupportedApps.DEFAULT_ENABLED_PACKAGES)
    private val fakeCustomMsg = MutableStateFlow<String?>(null)
    private val fakeOnboarded = MutableStateFlow(false)
    private val fakeTargetsPerApp = MutableStateFlow(
        SupportedApps.ALL.associate { it.appPackage to AppPreferences.GRANULAR_TARGETS.toSet() }
    )
    private val fakeService   = MutableStateFlow(false)

    private val fakePrefs = object : AppPreferencesStore {
        override val isGlobalBlockingEnabled: Flow<Boolean>              = fakeGlobal
        override val enabledPackages: Flow<Set<String>>                  = fakeEnabled
        override val customMessage: Flow<String?>                        = fakeCustomMsg
        override val isOnboardingCompleted: Flow<Boolean>                = fakeOnboarded
        override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = fakeTargetsPerApp
        override val isScheduleEnabled: Flow<Boolean>                    = MutableStateFlow(false)
        override val scheduleWindows: Flow<List<ScheduleWindow>>         = MutableStateFlow(emptyList())
        override val isScheduleCurrentlyActive: Flow<Boolean>            = MutableStateFlow(true)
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
        override suspend fun setAppEnabled(pkg: String, enabled: Boolean) {
            val s = fakeEnabled.value.toMutableSet()
            if (enabled) s.add(pkg) else s.remove(pkg)
            fakeEnabled.value = s
        }
        override suspend fun setCustomMessage(msg: String?) { fakeCustomMsg.value = msg }
        override suspend fun markOnboardingCompleted()      { fakeOnboarded.value = true }
        override suspend fun setTargetEnabled(appPackage: String, target: BlockTarget, enabled: Boolean) {
            val current = fakeTargetsPerApp.value.toMutableMap()
            val appTargets = (current[appPackage] ?: AppPreferences.GRANULAR_TARGETS.toSet()).toMutableSet()
            if (enabled) appTargets.add(target) else appTargets.remove(target)
            current[appPackage] = appTargets
            fakeTargetsPerApp.value = current
        }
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
        override suspend fun setStrictModeEnabled(enabled: Boolean) {}
        override suspend fun setStrictPin(salt: String, hash: String) {}
        override suspend fun clearStrictPin() {}
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) {}
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) {}
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {}
        override suspend fun setRulesLastUpdatedMs(ms: Long) {}
    }

    private val fakePermissionChecker = object : PermissionChecker(
        context = FakeContext()
    ) {
        override fun isAccessibilityServiceEnabled() = fakeService.value
        override fun canDrawOverlays() = true
        override fun accessibilityEnabledFlow(): Flow<Boolean> = fakeService
    }

    private lateinit var viewModel: HomeViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = HomeViewModel(fakePrefs, fakePermissionChecker)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ─── Tests ───────────────────────────────────────────────────────────────

    @Nested
    inner class InitialState {

        @Test
        fun `initial uiState has 8 app entries`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first()
            assertThat(state.appStates).hasSize(8)
        }

        @Test
        fun `facebook and instagram are enabled by default`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first()
            val fb = state.appStates.first { it.app.appId == "facebook" }
            val ig = state.appStates.first { it.app.appId == "instagram" }
            assertThat(fb.isEnabled).isTrue()
            assertThat(ig.isEnabled).isTrue()
        }

        @Test
        fun `youtube is disabled by default`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first()
            val yt = state.appStates.first { it.app.appId == "youtube" }
            assertThat(yt.isEnabled).isFalse()
        }

        @Test
        fun `service is not running initially`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isServiceRunning).isFalse()
        }
    }

    @Nested
    inner class ToggleActions {

        @Test
        fun `setGlobalBlocking(false) updates uiState`() = runTest {
            viewModel.setGlobalBlocking(false)
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isGlobalBlockingEnabled).isFalse()
        }

        @Test
        fun `setAppEnabled enables youtube`() = runTest {
            viewModel.setAppEnabled("com.google.android.youtube", true)
            testDispatcher.scheduler.advanceUntilIdle()
            val yt = viewModel.uiState.first().appStates.first { it.app.appId == "youtube" }
            assertThat(yt.isEnabled).isTrue()
        }

        @Test
        fun `setAppEnabled disables facebook`() = runTest {
            viewModel.setAppEnabled("com.facebook.katana", false)
            testDispatcher.scheduler.advanceUntilIdle()
            val fb = viewModel.uiState.first().appStates.first { it.app.appId == "facebook" }
            assertThat(fb.isEnabled).isFalse()
        }

        @Test
        fun `setCustomMessage is reflected in uiState`() = runTest {
            viewModel.setCustomMessage("Stay present.")
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().customMessage).isEqualTo("Stay present.")
        }
    }

    @Nested
    inner class ServiceStatus {

        @Test
        fun `service running state updates when fake flow emits`() = runTest {
            fakeService.value = true
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.uiState.first().isServiceRunning).isTrue()
        }
    }

    // ─── Fake Android context ────────────────────────────────────────────────

    private class FakeContext : android.content.ContextWrapper(null)
}
