package com.feederadicator.feature.settings

import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.remote.RuleUpdateScheduler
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
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Pure-JVM unit tests for [RuleUpdateSettingsViewModel].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RuleUpdateSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val fakeAutoUpdateEnabled = MutableStateFlow(false)
    private val fakeLastUpdatedMs = MutableStateFlow(0L)
    private var immediateTriggerCount = 0
    private val syncedStates = mutableListOf<Boolean>()

    private val fakePrefs = object : AppPreferencesStore {
        override val isGlobalBlockingEnabled: Flow<Boolean> = MutableStateFlow(true)
        override val enabledPackages: Flow<Set<String>> = MutableStateFlow(emptySet())
        override val customMessage: Flow<String?> = MutableStateFlow(null)
        override val isOnboardingCompleted: Flow<Boolean> = MutableStateFlow(false)
        override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = MutableStateFlow(emptyMap())
        override val isScheduleEnabled: Flow<Boolean> = MutableStateFlow(false)
        override val scheduleWindows: Flow<List<ScheduleWindow>> = MutableStateFlow(emptyList())
        override val isScheduleCurrentlyActive: Flow<Boolean> = MutableStateFlow(true)
        override val unlockExpiresAtMs: Flow<Long?> = MutableStateFlow(null)
        override val dailyUnlockMinutesUsed: Flow<Int> = MutableStateFlow(0)
        override val dailyCapMinutes: Flow<Int> = MutableStateFlow(AppPreferences.DEFAULT_DAILY_CAP_MINUTES)
        override val lastUnlockResetDate: Flow<String> = MutableStateFlow("")
        override val isTypedPhraseRequired: Flow<Boolean> = MutableStateFlow(false)
        override val isStrictModeEnabled: Flow<Boolean> = MutableStateFlow(false)
        override val strictPinSalt: Flow<String> = MutableStateFlow("")
        override val strictPinHash: Flow<String> = MutableStateFlow("")
        override val strictDisableDelayMinutes: Flow<Int> = MutableStateFlow(20)
        override val strictDisableRequestedAtMs: Flow<Long> = MutableStateFlow(0L)
        override val isRemoteRuleUpdatesEnabled: Flow<Boolean> = fakeAutoUpdateEnabled
        override val rulesLastUpdatedMs: Flow<Long> = fakeLastUpdatedMs

        override suspend fun setGlobalBlockingEnabled(enabled: Boolean) {}
        override suspend fun setAppEnabled(packageName: String, enabled: Boolean) {}
        override suspend fun setCustomMessage(message: String?) {}
        override suspend fun markOnboardingCompleted() {}
        override suspend fun setTargetEnabled(appPackage: String, target: BlockTarget, enabled: Boolean) {}
        override suspend fun setScheduleEnabled(enabled: Boolean) {}
        override suspend fun addScheduleWindow(window: ScheduleWindow) {}
        override suspend fun removeScheduleWindow(id: String) {}
        override suspend fun updateScheduleWindow(window: ScheduleWindow) {}
        override suspend fun setScheduleCurrentlyActive(active: Boolean) {}
        override suspend fun setUnlockExpiresAt(expiresAtMs: Long?) {}
        override suspend fun setDailyUnlockMinutesUsed(minutes: Int) {}
        override suspend fun setDailyCapMinutes(minutes: Int) {}
        override suspend fun setLastUnlockResetDate(date: String) {}
        override suspend fun setTypedPhraseRequired(required: Boolean) {}
        override suspend fun setStrictModeEnabled(enabled: Boolean) {}
        override suspend fun setStrictPin(salt: String, hash: String) {}
        override suspend fun clearStrictPin() {}
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) {}
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) {}
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {
            fakeAutoUpdateEnabled.value = enabled
        }
        override suspend fun setRulesLastUpdatedMs(ms: Long) {
            fakeLastUpdatedMs.value = ms
        }
    }

    private val fakeScheduler = object : RuleUpdateScheduler {
        override fun triggerImmediateUpdate() {
            immediateTriggerCount++
        }
        override fun syncPeriodicSchedule(enabled: Boolean) {
            syncedStates.add(enabled)
        }
    }

    private lateinit var viewModel: RuleUpdateSettingsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeAutoUpdateEnabled.value = false
        fakeLastUpdatedMs.value = 0L
        immediateTriggerCount = 0
        syncedStates.clear()
        viewModel = RuleUpdateSettingsViewModel(fakePrefs, fakeScheduler)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state has auto-update disabled and Never timestamp`() = runTest {
        advanceUntilIdle()
        val state = viewModel.uiState.first()
        assertThat(state.isAutoUpdateEnabled).isFalse()
        assertThat(state.lastUpdatedText).isEqualTo("Never")
    }

    @Test
    fun `setAutoUpdateEnabled persists preference and syncs periodic schedule`() = runTest {
        viewModel.setAutoUpdateEnabled(true)
        advanceUntilIdle()

        assertThat(fakeAutoUpdateEnabled.value).isTrue()
        assertThat(syncedStates).containsExactly(true)

        viewModel.setAutoUpdateEnabled(false)
        advanceUntilIdle()

        assertThat(fakeAutoUpdateEnabled.value).isFalse()
        assertThat(syncedStates).containsExactly(true, false).inOrder()
    }

    @Test
    fun `refreshNow triggers immediate update`() {
        viewModel.refreshNow()
        assertThat(immediateTriggerCount).isEqualTo(1)
    }

    @Test
    fun `formatLastUpdated returns Never for zero or negative and formatted text for positive`() {
        assertThat(RuleUpdateSettingsViewModel.formatLastUpdated(0L)).isEqualTo("Never")
        assertThat(RuleUpdateSettingsViewModel.formatLastUpdated(-1L)).isEqualTo("Never")
        val formatted = RuleUpdateSettingsViewModel.formatLastUpdated(1_700_000_000_000L)
        assertThat(formatted).isNotEqualTo("Never")
        assertThat(formatted).contains("2023")
    }
}
