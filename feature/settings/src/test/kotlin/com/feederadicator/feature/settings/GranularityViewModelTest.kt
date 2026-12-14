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
 * Unit tests for [GranularityViewModel].
 *
 * Uses an in-memory fake [AppPreferencesStore] — no Android SDK required.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GranularityViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ─── Fake prefs ──────────────────────────────────────────────────────────

    private val fakeGlobal = MutableStateFlow(true)
    private val fakeEnabledPackages = MutableStateFlow(SupportedApps.DEFAULT_ENABLED_PACKAGES)
    private val fakeTargetsPerApp = MutableStateFlow(
        SupportedApps.ALL.associate { it.appPackage to AppPreferences.GRANULAR_TARGETS.toSet() }
    )

    private val fakePrefs = object : AppPreferencesStore {
        override val isGlobalBlockingEnabled: Flow<Boolean>              = fakeGlobal
        override val enabledPackages: Flow<Set<String>>                  = fakeEnabledPackages
        override val customMessage: Flow<String?>                        = MutableStateFlow(null)
        override val isOnboardingCompleted: Flow<Boolean>                = MutableStateFlow(false)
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
            val s = fakeEnabledPackages.value.toMutableSet()
            if (enabled) s.add(pkg) else s.remove(pkg)
            fakeEnabledPackages.value = s
        }
        override suspend fun setCustomMessage(message: String?) {}
        override suspend fun markOnboardingCompleted() {}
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

    private lateinit var viewModel: GranularityViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        // Reset fake state
        fakeEnabledPackages.value = SupportedApps.DEFAULT_ENABLED_PACKAGES
        fakeTargetsPerApp.value =
            SupportedApps.ALL.associate { it.appPackage to AppPreferences.GRANULAR_TARGETS.toSet() }
        viewModel = GranularityViewModel(fakePrefs)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ─── Initial state ───────────────────────────────────────────────────────

    @Nested
    inner class InitialState {

        @Test
        fun `uiState has 8 app granularity entries`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val state = viewModel.uiState.first()
            assertThat(state.appGranularities).hasSize(8)
        }

        @Test
        fun `all GRANULAR_TARGETS enabled by default for facebook`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val fb = viewModel.uiState.first().appGranularities
                .first { it.app.appPackage == "com.facebook.katana" }
            assertThat(fb.enabledTargets)
                .containsExactlyElementsIn(AppPreferences.GRANULAR_TARGETS)
        }

        @Test
        fun `facebook and instagram are marked as having rule files`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val granularities = viewModel.uiState.first().appGranularities
            val fb = granularities.first { it.app.appPackage == "com.facebook.katana" }
            val ig = granularities.first { it.app.appPackage == "com.instagram.android" }
            assertThat(fb.hasRuleFile).isTrue()
            assertThat(ig.hasRuleFile).isTrue()
        }

        @Test
        fun `youtube is marked as not having a rule file`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            val yt = viewModel.uiState.first().appGranularities
                .first { it.app.appPackage == "com.google.android.youtube" }
            assertThat(yt.hasRuleFile).isFalse()
        }

        @Test
        fun `expanded pkg is null by default`() = runTest {
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.expandedPkg.first()).isNull()
        }
    }

    // ─── Granularity toggles ─────────────────────────────────────────────────

    @Nested
    inner class GranularityToggles {

        @Test
        fun `toggleTarget disabling SHORT_VIDEO removes it from instagram targets`() = runTest {
            viewModel.toggleTarget("com.instagram.android", BlockTarget.SHORT_VIDEO, false)
            testDispatcher.scheduler.advanceUntilIdle()
            val ig = viewModel.uiState.first().appGranularities
                .first { it.app.appPackage == "com.instagram.android" }
            assertThat(ig.enabledTargets).doesNotContain(BlockTarget.SHORT_VIDEO)
        }

        @Test
        fun `re-enabling SHORT_VIDEO after disabling restores it`() = runTest {
            viewModel.toggleTarget("com.instagram.android", BlockTarget.SHORT_VIDEO, false)
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.toggleTarget("com.instagram.android", BlockTarget.SHORT_VIDEO, true)
            testDispatcher.scheduler.advanceUntilIdle()
            val ig = viewModel.uiState.first().appGranularities
                .first { it.app.appPackage == "com.instagram.android" }
            assertThat(ig.enabledTargets).contains(BlockTarget.SHORT_VIDEO)
        }

        @Test
        fun `toggleTarget with BlockTarget ALL is a no-op`() = runTest {
            val before = fakeTargetsPerApp.value.toMap()
            viewModel.toggleTarget("com.facebook.katana", BlockTarget.ALL, false)
            testDispatcher.scheduler.advanceUntilIdle()
            // Map should be unchanged
            assertThat(fakeTargetsPerApp.value).isEqualTo(before)
        }

        @Test
        fun `toggling target for one app does not affect another`() = runTest {
            viewModel.toggleTarget("com.facebook.katana", BlockTarget.EXPLORE, false)
            testDispatcher.scheduler.advanceUntilIdle()
            val ig = viewModel.uiState.first().appGranularities
                .first { it.app.appPackage == "com.instagram.android" }
            assertThat(ig.enabledTargets).contains(BlockTarget.EXPLORE)
        }
    }

    // ─── Expand / collapse ───────────────────────────────────────────────────

    @Nested
    inner class ExpandCollapse {

        @Test
        fun `setExpandedApp expands a card`() = runTest {
            viewModel.setExpandedApp("com.facebook.katana")
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.expandedPkg.first()).isEqualTo("com.facebook.katana")
        }

        @Test
        fun `setExpandedApp collapses when same pkg called twice`() = runTest {
            viewModel.setExpandedApp("com.facebook.katana")
            viewModel.setExpandedApp("com.facebook.katana")
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.expandedPkg.first()).isNull()
        }

        @Test
        fun `setExpandedApp switches to a different card`() = runTest {
            viewModel.setExpandedApp("com.facebook.katana")
            viewModel.setExpandedApp("com.instagram.android")
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.expandedPkg.first()).isEqualTo("com.instagram.android")
        }

        @Test
        fun `setExpandedApp(null) collapses any open card`() = runTest {
            viewModel.setExpandedApp("com.facebook.katana")
            viewModel.setExpandedApp(null)
            testDispatcher.scheduler.advanceUntilIdle()
            assertThat(viewModel.expandedPkg.first()).isNull()
        }
    }

    // ─── Label helper ────────────────────────────────────────────────────────

    @Nested
    inner class LabelHelper {

        @Test
        fun `labelFor HOME_FEED returns Home feed`() {
            assertThat(GranularityViewModel.labelFor(BlockTarget.HOME_FEED)).isEqualTo("Home feed")
        }

        @Test
        fun `labelFor SHORT_VIDEO returns Short videos`() {
            assertThat(GranularityViewModel.labelFor(BlockTarget.SHORT_VIDEO)).isEqualTo("Short videos")
        }

        @Test
        fun `labelFor EXPLORE returns Explore`() {
            assertThat(GranularityViewModel.labelFor(BlockTarget.EXPLORE)).isEqualTo("Explore")
        }
    }
}
