package com.feederadicator.strict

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
 * Unit tests for [PinEntryViewModel].
 *
 * Uses a fake [AppPreferencesStore] and a fake [StrictModeManager] subclass.
 * No Android SDK required.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PinEntryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // ── Backing fake state ───────────────────────────────────────────────────

    private val fakeSalt        = MutableStateFlow("test-salt")
    private val fakeHash        = MutableStateFlow(StrictModeEvaluator.hashPin("1234", "test-salt"))
    private val fakeDelayMin    = MutableStateFlow(10)
    private val fakeRequestedAt = MutableStateFlow(0L)
    private val fakeStrictOn    = MutableStateFlow(true)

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
        override val isStrictModeEnabled: Flow<Boolean>                  = fakeStrictOn
        override val strictPinSalt: Flow<String>                         = fakeSalt
        override val strictPinHash: Flow<String>                         = fakeHash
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
        override suspend fun setStrictModeEnabled(enabled: Boolean) { fakeStrictOn.value = enabled }
        override suspend fun setStrictPin(salt: String, hash: String) {
            fakeSalt.value = salt; fakeHash.value = hash
        }
        override suspend fun clearStrictPin() { fakeSalt.value = ""; fakeHash.value = "" }
        override suspend fun setStrictDisableDelayMinutes(minutes: Int) { fakeDelayMin.value = minutes }
        override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) { fakeRequestedAt.value = requestedAtMs }
        override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {}
        override suspend fun setRulesLastUpdatedMs(ms: Long) {}
    }

    /** Minimal fake StrictModeManager that uses the backing flows directly. */
    private val fakeManager = object : StrictModeManager(
        context = FakeStrictContext(),
        appPreferences = fakePrefs,
    ) {
        // Override requestDisable to skip AlarmManager; just update DataStore state
        override suspend fun requestDisable(pin: String): StrictModeResult {
            val salt = fakePrefs.strictPinSalt.first()
            val hash = fakePrefs.strictPinHash.first()
            if (!StrictModeEvaluator.checkPin(pin, salt, hash)) return StrictModeResult.WrongPin
            val delayMin = fakePrefs.strictDisableDelayMinutes.first()
            return if (delayMin == 0) {
                fakePrefs.setStrictModeEnabled(false)
                fakePrefs.clearStrictPin()
                fakePrefs.setStrictDisableRequestedAt(0L)
                StrictModeResult.Disabled
            } else {
                val nowMs = 1_000_000L  // fixed "now" for determinism
                fakePrefs.setStrictDisableRequestedAt(nowMs)
                StrictModeResult.DelayStarted(remainingMs = delayMin * 60_000L)
            }
        }

        override suspend fun cancelDelayedDisable() {
            fakePrefs.setStrictDisableRequestedAt(0L)
        }
    }

    private lateinit var viewModel: PinEntryViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeSalt.value        = "test-salt"
        fakeHash.value        = StrictModeEvaluator.hashPin("1234", "test-salt")
        fakeDelayMin.value    = 10
        fakeRequestedAt.value = 0L
        fakeStrictOn.value    = true
        viewModel = PinEntryViewModel(fakePrefs, fakeManager)
    }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    // ── InitialState ──────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class InitialState {

        @Test
        fun `initial state is Idle`() = runTest(testDispatcher) {
            assertThat(viewModel.uiState.value).isEqualTo(PinEntryUiState.Idle)
        }
    }

    // ── WrongPin ──────────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class WrongPinFlow {

        @Test
        fun `wrong PIN transitions to WrongPin then resets to Idle`() = runTest(testDispatcher) {
            viewModel.submitPin("0000")
            advanceUntilIdle()
            // After error display delay completes, state resets to Idle
            assertThat(viewModel.uiState.value).isEqualTo(PinEntryUiState.Idle)
        }
    }

    // ── Instant disable ───────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class InstantDisable {

        @BeforeEach
        fun setDelayZero() { fakeDelayMin.value = 0 }

        @Test
        fun `correct PIN with delay=0 transitions to Dismissed`() = runTest(testDispatcher) {
            viewModel.submitPin("1234")
            advanceUntilIdle()
            assertThat(viewModel.uiState.value).isEqualTo(PinEntryUiState.Dismissed)
        }

        @Test
        fun `strict mode is disabled in prefs after instant disable`() = runTest(testDispatcher) {
            viewModel.submitPin("1234")
            advanceUntilIdle()
            assertThat(fakeStrictOn.value).isFalse()
        }
    }

    // ── Delayed disable ───────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DelayedDisable {

        @Test
        fun `correct PIN with delay>0 transitions to DelayCountdown`() = runTest(testDispatcher) {
            viewModel.submitPin("1234")
            advanceUntilIdle()
            assertThat(viewModel.uiState.value).isInstanceOf(PinEntryUiState.DelayCountdown::class.java)
        }

        @Test
        fun `DelayCountdown has positive remainingMs`() = runTest(testDispatcher) {
            viewModel.submitPin("1234")
            advanceUntilIdle()
            val state = viewModel.uiState.value as PinEntryUiState.DelayCountdown
            assertThat(state.remainingMs).isGreaterThan(0L)
        }

        @Test
        fun `cancelDelay transitions to Cancelled and clears requestedAt`() = runTest(testDispatcher) {
            viewModel.submitPin("1234")
            advanceUntilIdle()
            viewModel.cancelDelay()
            advanceUntilIdle()
            assertThat(viewModel.uiState.value).isEqualTo(PinEntryUiState.Cancelled)
            assertThat(fakeRequestedAt.value).isEqualTo(0L)
        }
    }
}

/** Minimal fake Context for StrictModeManager constructor (AlarmManager not invoked in tests). */
private class FakeStrictContext : android.content.Context() {
    override fun getSystemService(name: String): Any? = null
    override fun getSystemService(serviceClass: Class<*>): Any? = null
    // Minimal stubs — the manager won't schedule alarms in tests
    override fun getPackageName(): String = "com.feederadicator.test"
    // All other abstract methods throw; they're not called in unit tests
    override fun getAssets() = throw UnsupportedOperationException()
    override fun getResources() = throw UnsupportedOperationException()
    override fun getPackageManager() = throw UnsupportedOperationException()
    override fun getContentResolver() = throw UnsupportedOperationException()
    override fun getMainLooper() = throw UnsupportedOperationException()
    override fun getApplicationContext() = this
    override fun getText(resId: Int) = throw UnsupportedOperationException()
    override fun getString(resId: Int) = throw UnsupportedOperationException()
    override fun getString(resId: Int, vararg formatArgs: Any?) = throw UnsupportedOperationException()
    override fun getColor(id: Int) = throw UnsupportedOperationException()
    override fun getDrawable(id: Int) = throw UnsupportedOperationException()
    override fun setTheme(resid: Int) {}
    override fun getTheme() = throw UnsupportedOperationException()
    override fun getClassLoader() = javaClass.classLoader
    override fun getDatabasePath(name: String?) = throw UnsupportedOperationException()
    override fun getDir(name: String?, mode: Int) = throw UnsupportedOperationException()
    override fun getFilesDir() = throw UnsupportedOperationException()
    override fun getNoBackupFilesDir() = throw UnsupportedOperationException()
    override fun getExternalFilesDir(type: String?) = throw UnsupportedOperationException()
    override fun getExternalFilesDirs(type: String?) = throw UnsupportedOperationException()
    override fun getObbDirs() = throw UnsupportedOperationException()
    override fun getExternalCacheDirs() = throw UnsupportedOperationException()
    override fun getExternalMediaDirs() = throw UnsupportedOperationException()
    override fun getCacheDir() = throw UnsupportedOperationException()
    override fun getExternalCacheDir() = throw UnsupportedOperationException()
    override fun getCodeCacheDir() = throw UnsupportedOperationException()
    override fun openFileInput(name: String?) = throw UnsupportedOperationException()
    override fun openFileOutput(name: String?, mode: Int) = throw UnsupportedOperationException()
    override fun deleteFile(name: String?) = throw UnsupportedOperationException()
    override fun getFileStreamPath(name: String?) = throw UnsupportedOperationException()
    override fun fileList() = throw UnsupportedOperationException()
    override fun openOrCreateDatabase(name: String?, mode: Int, factory: android.database.sqlite.SQLiteDatabase.CursorFactory?) = throw UnsupportedOperationException()
    override fun openOrCreateDatabase(name: String?, mode: Int, factory: android.database.sqlite.SQLiteDatabase.CursorFactory?, errorHandler: android.database.DatabaseErrorHandler?) = throw UnsupportedOperationException()
    override fun moveDatabaseFrom(sourceContext: android.content.Context?, name: String?) = throw UnsupportedOperationException()
    override fun deleteDatabase(name: String?) = throw UnsupportedOperationException()
    override fun databaseList() = throw UnsupportedOperationException()
    override fun startActivity(intent: android.content.Intent?) {}
    override fun startActivity(intent: android.content.Intent?, options: android.os.Bundle?) {}
    override fun startActivities(intents: Array<out android.content.Intent>?) {}
    override fun startActivities(intents: Array<out android.content.Intent>?, options: android.os.Bundle?) {}
    override fun startIntentSender(intent: android.content.IntentSender?, fillInIntent: android.content.Intent?, flagsMask: Int, flagsValues: Int, extraFlags: Int) {}
    override fun startIntentSender(intent: android.content.IntentSender?, fillInIntent: android.content.Intent?, flagsMask: Int, flagsValues: Int, extraFlags: Int, options: android.os.Bundle?) {}
    override fun sendBroadcast(intent: android.content.Intent?) {}
    override fun sendBroadcast(intent: android.content.Intent?, receiverPermission: String?) {}
    override fun sendOrderedBroadcast(intent: android.content.Intent?, receiverPermission: String?) {}
    override fun sendOrderedBroadcast(intent: android.content.Intent, receiverPermission: String?, resultReceiver: android.content.BroadcastReceiver?, scheduler: android.os.Handler?, initialCode: Int, initialData: String?, initialExtras: android.os.Bundle?) {}
    override fun sendBroadcastAsUser(intent: android.content.Intent?, user: android.os.UserHandle?) {}
    override fun sendOrderedBroadcastAsUser(intent: android.content.Intent?, user: android.os.UserHandle?, receiverPermission: String?, resultReceiver: android.content.BroadcastReceiver?, scheduler: android.os.Handler?, initialCode: Int, initialData: String?, initialExtras: android.os.Bundle?) {}
    override fun sendStickyBroadcast(intent: android.content.Intent?) {}
    override fun sendStickyOrderedBroadcast(intent: android.content.Intent?, resultReceiver: android.content.BroadcastReceiver?, scheduler: android.os.Handler?, initialCode: Int, initialData: String?, initialExtras: android.os.Bundle?) {}
    override fun removeStickyBroadcast(intent: android.content.Intent?) {}
    override fun sendStickyBroadcastAsUser(intent: android.content.Intent?, user: android.os.UserHandle?) {}
    override fun sendStickyOrderedBroadcastAsUser(intent: android.content.Intent?, user: android.os.UserHandle?, resultReceiver: android.content.BroadcastReceiver?, scheduler: android.os.Handler?, initialCode: Int, initialData: String?, initialExtras: android.os.Bundle?) {}
    override fun removeStickyBroadcastAsUser(intent: android.content.Intent?, user: android.os.UserHandle?) {}
    override fun registerReceiver(receiver: android.content.BroadcastReceiver?, filter: android.content.IntentFilter?) = null
    override fun registerReceiver(receiver: android.content.BroadcastReceiver?, filter: android.content.IntentFilter?, flags: Int) = null
    override fun registerReceiver(receiver: android.content.BroadcastReceiver?, filter: android.content.IntentFilter?, broadcastPermission: String?, scheduler: android.os.Handler?) = null
    override fun registerReceiver(receiver: android.content.BroadcastReceiver?, filter: android.content.IntentFilter?, broadcastPermission: String?, scheduler: android.os.Handler?, flags: Int) = null
    override fun unregisterReceiver(receiver: android.content.BroadcastReceiver?) {}
    override fun startService(service: android.content.Intent?) = null
    override fun startForegroundService(service: android.content.Intent?) = null
    override fun stopService(service: android.content.Intent?) = false
    override fun bindService(service: android.content.Intent, conn: android.content.ServiceConnection, flags: Int) = false
    override fun unbindService(conn: android.content.ServiceConnection) {}
    override fun startInstrumentation(className: android.content.ComponentName, profileFile: String?, arguments: android.os.Bundle?) = false
    override fun enforceCallingPermission(permission: String, message: String?) {}
    override fun enforceCallingOrSelfPermission(permission: String, message: String?) {}
    override fun enforcePermission(permission: String, pid: Int, uid: Int, message: String?) {}
    override fun checkCallingPermission(permission: String) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun checkCallingOrSelfPermission(permission: String) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun checkPermission(permission: String, pid: Int, uid: Int) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun checkSelfPermission(permission: String) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun grantUriPermission(toPackage: String?, uri: android.net.Uri?, modeFlags: Int) {}
    override fun revokeUriPermission(uri: android.net.Uri?, modeFlags: Int) {}
    override fun revokeUriPermission(toPackage: String?, uri: android.net.Uri?, modeFlags: Int) {}
    override fun checkUriPermission(uri: android.net.Uri?, readPermission: String?, writePermission: String?, pid: Int, uid: Int, modeFlags: Int) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun checkCallingUriPermission(uri: android.net.Uri?, modeFlags: Int) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun checkCallingOrSelfUriPermission(uri: android.net.Uri?, modeFlags: Int) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun checkUriPermission(uri: android.net.Uri?, pid: Int, uid: Int, modeFlags: Int) = android.content.pm.PackageManager.PERMISSION_GRANTED
    override fun enforceUriPermission(uri: android.net.Uri?, readPermission: String?, writePermission: String?, pid: Int, uid: Int, modeFlags: Int, message: String?) {}
    override fun enforceCallingUriPermission(uri: android.net.Uri?, modeFlags: Int, message: String?) {}
    override fun enforceCallingOrSelfUriPermission(uri: android.net.Uri?, modeFlags: Int, message: String?) {}
    override fun createPackageContext(packageName: String?, flags: Int) = this
    override fun createContextForSplit(splitName: String?) = this
    override fun createConfigurationContext(overrideConfiguration: android.content.res.Configuration) = this
    override fun createDisplayContext(display: android.view.Display) = this
    override fun createDeviceProtectedStorageContext() = this
    override fun isDeviceProtectedStorage() = false
    override fun moveSharedPreferencesFrom(sourceContext: android.content.Context?, name: String?) = false
    override fun getSharedPreferences(name: String?, mode: Int) = throw UnsupportedOperationException()
    override fun moveFilesFrom(sourceContext: android.content.Context?, name: String?) = false
}
