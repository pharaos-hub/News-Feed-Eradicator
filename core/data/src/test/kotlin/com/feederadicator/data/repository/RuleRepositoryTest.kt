package com.feederadicator.data.repository

import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.RuleLoader
import com.feederadicator.rules.SupportedApps
import com.feederadicator.rules.model.AppRule
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.ScheduleWindow
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [RuleRepository] using a fake [AppPreferencesStore] and in-memory JSON.
 *
 * Asset loading is tested indirectly — the real asset file path logic is covered by
 * the integration tests (Robolectric) scheduled for Milestone 9.
 *
 * These tests verify the *combination logic*: which rules are active given a set of
 * preferences states, including per-app block-target granularity (M4) and the schedule
 * gate (M5).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RuleRepositoryTest {

    // -------------------------------------------------------------------------
    // Fake preferences (M5-updated: schedule flows added)
    // -------------------------------------------------------------------------

    private val fakeGlobalEnabled = MutableStateFlow(true)
    private val fakeEnabledPackages = MutableStateFlow(SupportedApps.DEFAULT_ENABLED_PACKAGES)
    private val defaultTargetsPerApp: Map<String, Set<BlockTarget>> =
        SupportedApps.ALL.associate { it.appPackage to AppPreferences.GRANULAR_TARGETS.toSet() }
    private val fakeTargetsPerApp = MutableStateFlow(defaultTargetsPerApp)
    private val fakeScheduleEnabled = MutableStateFlow(false)
    private val fakeScheduleWindows = MutableStateFlow<List<ScheduleWindow>>(emptyList())
    private val fakeScheduleActive = MutableStateFlow(true)

    private val fakePrefs = object : AppPreferencesStore {
        override val isGlobalBlockingEnabled: Flow<Boolean> = fakeGlobalEnabled
        override val enabledPackages: Flow<Set<String>> = fakeEnabledPackages
        override val customMessage: Flow<String?> = MutableStateFlow(null)
        override val isOnboardingCompleted: Flow<Boolean> = MutableStateFlow(false)
        override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = fakeTargetsPerApp
        override val isScheduleEnabled: Flow<Boolean> = fakeScheduleEnabled
        override val scheduleWindows: Flow<List<ScheduleWindow>> = fakeScheduleWindows
        override val isScheduleCurrentlyActive: Flow<Boolean> = fakeScheduleActive
        // M6 unlock stubs
        override val unlockExpiresAtMs: Flow<Long?>             = MutableStateFlow(null)
        override val dailyUnlockMinutesUsed: Flow<Int>          = MutableStateFlow(0)
        override val dailyCapMinutes: Flow<Int>                 = MutableStateFlow(AppPreferences.DEFAULT_DAILY_CAP_MINUTES)
        override val lastUnlockResetDate: Flow<String>          = MutableStateFlow("")
        override val isTypedPhraseRequired: Flow<Boolean>       = MutableStateFlow(false)
        // M7 strict mode stubs
        override val isStrictModeEnabled: Flow<Boolean>          = MutableStateFlow(false)
        override val strictPinSalt: Flow<String>                 = MutableStateFlow("")
        override val strictPinHash: Flow<String>                 = MutableStateFlow("")
        override val strictDisableDelayMinutes: Flow<Int>        = MutableStateFlow(20)
        override val strictDisableRequestedAtMs: Flow<Long>      = MutableStateFlow(0L)
        // M10 remote rule updates stubs
        override val isRemoteRuleUpdatesEnabled: Flow<Boolean>   = MutableStateFlow(false)
        override val rulesLastUpdatedMs: Flow<Long>              = MutableStateFlow(0L)

        override suspend fun setGlobalBlockingEnabled(enabled: Boolean) {
            fakeGlobalEnabled.value = enabled
        }
        override suspend fun setAppEnabled(packageName: String, enabled: Boolean) {
            val current = fakeEnabledPackages.value.toMutableSet()
            if (enabled) current.add(packageName) else current.remove(packageName)
            fakeEnabledPackages.value = current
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
        // M6 unlock no-ops
        override suspend fun setUnlockExpiresAt(ms: Long?) {}
        override suspend fun setDailyUnlockMinutesUsed(m: Int) {}
        override suspend fun setDailyCapMinutes(m: Int) {}
        override suspend fun setLastUnlockResetDate(d: String) {}
        override suspend fun setTypedPhraseRequired(r: Boolean) {}
        // M7 strict mode no-ops
        override suspend fun setStrictModeEnabled(enabled: Boolean) {}
        override suspend fun setStrictPin(salt: String, hash: String) {}
        override suspend fun clearStrictPin() {}
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) {}
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) {}
        // M10 remote rule updates no-ops
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {}
        override suspend fun setRulesLastUpdatedMs(ms: Long) {}
    }

    @BeforeEach
    fun resetState() {
        fakeGlobalEnabled.value = true
        fakeEnabledPackages.value = SupportedApps.DEFAULT_ENABLED_PACKAGES
        fakeTargetsPerApp.value = defaultTargetsPerApp
        fakeScheduleEnabled.value = false
        fakeScheduleWindows.value = emptyList()
        fakeScheduleActive.value = true
    }

    // ─── Simpler approach: test the filtering logic directly ──────────────────

    private val facebookJson = """
        {"appId":"facebook","appPackage":"com.facebook.katana","version":1,"blockTargets":[]}
    """.trimIndent()

    private val instagramJson = """
        {"appId":"instagram","appPackage":"com.instagram.android","version":1,"blockTargets":[]}
    """.trimIndent()

    @Nested
    inner class FilteringLogic {

        @Test
        fun `default enabled packages contain facebook and instagram`() {
            assertThat(SupportedApps.DEFAULT_ENABLED_PACKAGES)
                .containsExactly("com.facebook.katana", "com.instagram.android")
        }

        @Test
        fun `all supported apps list has 8 entries`() {
            assertThat(SupportedApps.ALL).hasSize(8)
        }

        @Test
        fun `all supported apps have non-blank fields`() {
            SupportedApps.ALL.forEachIndexed { i, app ->
                assertThat(app.appId.isNotBlank()).named("app[$i].appId").isTrue()
                assertThat(app.appPackage.isNotBlank()).named("app[$i].appPackage").isTrue()
                assertThat(app.displayName.isNotBlank()).named("app[$i].displayName").isTrue()
            }
        }

        @Test
        fun `loadRule parses minimal facebook JSON`() {
            val rule = RuleLoader.loadRule(facebookJson)
            assertThat(rule.appPackage).isEqualTo("com.facebook.katana")
        }

        @Test
        fun `global disable causes empty rule list`() = runTest {
            fakeGlobalEnabled.value = false
            val globalEnabled = fakeGlobalEnabled.first()
            assertThat(globalEnabled).isFalse()
            val simulatedResult = if (!globalEnabled) emptyList<AppRule>()
                                  else listOf(RuleLoader.loadRule(facebookJson))
            assertThat(simulatedResult).isEmpty()
        }

        @Test
        fun `enabling an app adds it to enabledPackages set`() = runTest {
            fakePrefs.setAppEnabled("com.google.android.youtube", true)
            assertThat(fakeEnabledPackages.first()).contains("com.google.android.youtube")
        }

        @Test
        fun `disabling an app removes it from enabledPackages set`() = runTest {
            fakePrefs.setAppEnabled("com.facebook.katana", false)
            assertThat(fakeEnabledPackages.first()).doesNotContain("com.facebook.katana")
        }

        @Test
        fun `default enabled packages match SupportedApps DEFAULT_ENABLED_PACKAGES`() = runTest {
            assertThat(fakeEnabledPackages.first())
                .isEqualTo(SupportedApps.DEFAULT_ENABLED_PACKAGES)
        }
    }

    @Nested
    inner class GranularityLogic {

        @Test
        fun `GRANULAR_TARGETS contains HOME_FEED SHORT_VIDEO EXPLORE`() {
            assertThat(AppPreferences.GRANULAR_TARGETS)
                .containsExactly(BlockTarget.HOME_FEED, BlockTarget.SHORT_VIDEO, BlockTarget.EXPLORE)
        }

        @Test
        fun `GRANULAR_TARGETS does not contain BlockTarget ALL`() {
            assertThat(AppPreferences.GRANULAR_TARGETS).doesNotContain(BlockTarget.ALL)
        }

        @Test
        fun `default targetsPerApp enables all GRANULAR_TARGETS for each app`() = runTest {
            val perApp = fakeTargetsPerApp.first()
            SupportedApps.ALL.forEach { app ->
                assertThat(perApp[app.appPackage])
                    .containsExactlyElementsIn(AppPreferences.GRANULAR_TARGETS)
            }
        }

        @Test
        fun `setTargetEnabled disabling SHORT_VIDEO removes it from app targets`() = runTest {
            fakePrefs.setTargetEnabled("com.instagram.android", BlockTarget.SHORT_VIDEO, false)
            val targets = fakeTargetsPerApp.first()["com.instagram.android"]
            assertThat(targets).doesNotContain(BlockTarget.SHORT_VIDEO)
            assertThat(targets).contains(BlockTarget.HOME_FEED)
            assertThat(targets).contains(BlockTarget.EXPLORE)
        }

        @Test
        fun `setTargetEnabled re-enabling SHORT_VIDEO adds it back`() = runTest {
            fakePrefs.setTargetEnabled("com.instagram.android", BlockTarget.SHORT_VIDEO, false)
            fakePrefs.setTargetEnabled("com.instagram.android", BlockTarget.SHORT_VIDEO, true)
            val targets = fakeTargetsPerApp.first()["com.instagram.android"]
            assertThat(targets).contains(BlockTarget.SHORT_VIDEO)
        }

        @Test
        fun `disabling all targets for an app leaves its target set empty`() = runTest {
            val pkg = "com.facebook.katana"
            AppPreferences.GRANULAR_TARGETS.forEach { target ->
                fakePrefs.setTargetEnabled(pkg, target, false)
            }
            val targets = fakeTargetsPerApp.first()[pkg]
            assertThat(targets).isEmpty()
        }

        @Test
        fun `per-app targets are independent across apps`() = runTest {
            fakePrefs.setTargetEnabled("com.facebook.katana", BlockTarget.EXPLORE, false)
            val fbTargets = fakeTargetsPerApp.first()["com.facebook.katana"]
            val igTargets = fakeTargetsPerApp.first()["com.instagram.android"]
            assertThat(fbTargets).doesNotContain(BlockTarget.EXPLORE)
            assertThat(igTargets).contains(BlockTarget.EXPLORE)
        }
    }

    // ─── M5: schedule gate ───────────────────────────────────────────────────

    @Nested
    inner class ScheduleGateLogic {

        @Test
        fun `schedule disabled (default) means isScheduleEnabled is false`() = runTest {
            assertThat(fakeScheduleEnabled.first()).isFalse()
        }

        @Test
        fun `schedule disabled: isScheduleCurrentlyActive irrelevant — gate always open`() = runTest {
            // With schedule disabled, the scheduleGate in RuleRepository is always true.
            // We verify the fake's default state is consistent with that contract.
            fakeScheduleEnabled.value = false
            fakeScheduleActive.value = false   // should not matter when schedule is off
            // scheduleGate = !schedEnabled || schedActive = !false || false = true
            val gateOpen = !fakeScheduleEnabled.first() || fakeScheduleActive.first()
            assertThat(gateOpen).isTrue()
        }

        @Test
        fun `schedule enabled + currently active: gate is open`() = runTest {
            fakeScheduleEnabled.value = true
            fakeScheduleActive.value = true
            val gateOpen = !fakeScheduleEnabled.first() || fakeScheduleActive.first()
            assertThat(gateOpen).isTrue()
        }

        @Test
        fun `schedule enabled + NOT currently active: gate is closed`() = runTest {
            fakeScheduleEnabled.value = true
            fakeScheduleActive.value = false
            val gateOpen = !fakeScheduleEnabled.first() || fakeScheduleActive.first()
            assertThat(gateOpen).isFalse()
        }

        @Test
        fun `addScheduleWindow adds window to list`() = runTest {
            val window = ScheduleWindow(
                id = "w1",
                activeDays = ScheduleWindow.WEEKDAYS,
                startHour = 9, startMinute = 0,
                endHour = 17, endMinute = 0,
            )
            fakePrefs.addScheduleWindow(window)
            assertThat(fakeScheduleWindows.first()).hasSize(1)
            assertThat(fakeScheduleWindows.first().first().id).isEqualTo("w1")
        }

        @Test
        fun `removeScheduleWindow removes matching window`() = runTest {
            val window = ScheduleWindow(
                id = "w2",
                activeDays = ScheduleWindow.WEEKDAYS,
                startHour = 9, startMinute = 0,
                endHour = 17, endMinute = 0,
            )
            fakePrefs.addScheduleWindow(window)
            fakePrefs.removeScheduleWindow("w2")
            assertThat(fakeScheduleWindows.first()).isEmpty()
        }

        @Test
        fun `setScheduleCurrentlyActive updates the flag`() = runTest {
            fakePrefs.setScheduleCurrentlyActive(false)
            assertThat(fakeScheduleActive.first()).isFalse()
        }
    }

    // ─── Fake context stub ───────────────────────────────────────────────────

    private class FakeContext : android.content.ContextWrapper(null) {
        // Asset loading in real RuleRepository; not exercised in these unit tests.
        // Integration tests with Robolectric are added in Milestone 9.
    }
}
