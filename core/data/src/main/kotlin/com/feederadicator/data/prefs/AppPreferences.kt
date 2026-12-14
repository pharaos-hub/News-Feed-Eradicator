package com.feederadicator.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.feederadicator.rules.StrictModeEvaluator
import com.feederadicator.rules.SupportedApps
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.ScheduleWindow
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.feedEradicatorDataStore: DataStore<Preferences>
        by preferencesDataStore(name = "feed_eradicator_prefs")

/**
 * DataStore-backed implementation of [AppPreferencesStore].
 *
 * All reads are cold [Flow]s; all writes are atomic `edit` transactions.
 * Keys are stable strings — changing them constitutes a breaking preferences migration.
 */
@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppPreferencesStore {

    private val dataStore = context.feedEradicatorDataStore

    // ── Global / per-app flows (M1–M4) ──────────────────────────────────────

    override val isGlobalBlockingEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.GLOBAL_BLOCKING] ?: true
    }

    override val enabledPackages: Flow<Set<String>> = dataStore.data.map { prefs ->
        SupportedApps.ALL
            .filter { app ->
                prefs[Keys.appEnabled(app.appPackage)]
                    ?: (app.appPackage in SupportedApps.DEFAULT_ENABLED_PACKAGES)
            }
            .map { it.appPackage }
            .toSet()
    }

    override val customMessage: Flow<String?> = dataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_MESSAGE]?.takeIf { it.isNotBlank() }
    }

    override val isOnboardingCompleted: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    override val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>> = dataStore.data.map { prefs ->
        SupportedApps.ALL.associate { app ->
            app.appPackage to GRANULAR_TARGETS.filter { target ->
                prefs[Keys.targetEnabled(app.appPackage, target)] ?: true
            }.toSet()
        }
    }

    // ── Schedule flows (M5) ──────────────────────────────────────────────────

    override val isScheduleEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.SCHEDULE_ENABLED] ?: false
    }

    override val scheduleWindows: Flow<List<ScheduleWindow>> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.SCHEDULE_WINDOWS] ?: return@map emptyList()
        runCatching {
            scheduleJson.decodeFromString(ListSerializer(ScheduleWindow.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    override val isScheduleCurrentlyActive: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.SCHEDULE_CURRENTLY_ACTIVE] ?: true
    }

    // ── Unlock flows (M6) ────────────────────────────────────────────────────

    override val unlockExpiresAtMs: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[Keys.UNLOCK_EXPIRES_AT].takeIf { it != 0L }
    }

    override val dailyUnlockMinutesUsed: Flow<Int> = dataStore.data.map { prefs ->
        prefs[Keys.DAILY_UNLOCK_MINUTES_USED] ?: 0
    }

    override val dailyCapMinutes: Flow<Int> = dataStore.data.map { prefs ->
        prefs[Keys.DAILY_CAP_MINUTES] ?: DEFAULT_DAILY_CAP_MINUTES
    }

    override val lastUnlockResetDate: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.LAST_UNLOCK_RESET_DATE] ?: ""
    }

    override val isTypedPhraseRequired: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.TYPED_PHRASE_REQUIRED] ?: false
    }

    // ── Global / per-app writes ──────────────────────────────────────────────

    override suspend fun setGlobalBlockingEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GLOBAL_BLOCKING] = enabled }
    }

    override suspend fun setAppEnabled(packageName: String, enabled: Boolean) {
        dataStore.edit { it[Keys.appEnabled(packageName)] = enabled }
    }

    override suspend fun setCustomMessage(message: String?) {
        dataStore.edit {
            if (message.isNullOrBlank()) it.remove(Keys.CUSTOM_MESSAGE)
            else it[Keys.CUSTOM_MESSAGE] = message
        }
    }

    override suspend fun markOnboardingCompleted() {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = true }
    }

    override suspend fun setTargetEnabled(appPackage: String, target: BlockTarget, enabled: Boolean) {
        dataStore.edit { it[Keys.targetEnabled(appPackage, target)] = enabled }
    }

    // ── Schedule writes (M5) ─────────────────────────────────────────────────

    override suspend fun setScheduleEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SCHEDULE_ENABLED] = enabled }
    }

    override suspend fun addScheduleWindow(window: ScheduleWindow) {
        dataStore.edit { prefs ->
            val updated = readWindows(prefs) + window
            prefs[Keys.SCHEDULE_WINDOWS] = encodeWindows(updated)
        }
    }

    override suspend fun removeScheduleWindow(id: String) {
        dataStore.edit { prefs ->
            val updated = readWindows(prefs).filter { it.id != id }
            prefs[Keys.SCHEDULE_WINDOWS] = encodeWindows(updated)
        }
    }

    override suspend fun updateScheduleWindow(window: ScheduleWindow) {
        dataStore.edit { prefs ->
            val updated = readWindows(prefs).map { if (it.id == window.id) window else it }
            prefs[Keys.SCHEDULE_WINDOWS] = encodeWindows(updated)
        }
    }

    override suspend fun setScheduleCurrentlyActive(active: Boolean) {
        dataStore.edit { it[Keys.SCHEDULE_CURRENTLY_ACTIVE] = active }
    }

    // ── Unlock writes (M6) ───────────────────────────────────────────────────

    override suspend fun setUnlockExpiresAt(expiresAtMs: Long?) {
        dataStore.edit { it[Keys.UNLOCK_EXPIRES_AT] = expiresAtMs ?: 0L }
    }

    override suspend fun setDailyUnlockMinutesUsed(minutes: Int) {
        dataStore.edit { it[Keys.DAILY_UNLOCK_MINUTES_USED] = minutes }
    }

    override suspend fun setDailyCapMinutes(minutes: Int) {
        dataStore.edit { it[Keys.DAILY_CAP_MINUTES] = minutes }
    }

    override suspend fun setLastUnlockResetDate(date: String) {
        dataStore.edit { it[Keys.LAST_UNLOCK_RESET_DATE] = date }
    }

    override suspend fun setTypedPhraseRequired(required: Boolean) {
        dataStore.edit { it[Keys.TYPED_PHRASE_REQUIRED] = required }
    }

    // ── Strict mode flows (M7) ────────────────────────────────────────────────

    override val isStrictModeEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.STRICT_MODE_ENABLED] ?: false
    }

    override val strictPinSalt: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.STRICT_PIN_SALT] ?: ""
    }

    override val strictPinHash: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.STRICT_PIN_HASH] ?: ""
    }

    override val strictDisableDelayMinutes: Flow<Int> = dataStore.data.map { prefs ->
        prefs[Keys.STRICT_DISABLE_DELAY_MINUTES] ?: StrictModeEvaluator.DEFAULT_DISABLE_DELAY_MINUTES
    }

    override val strictDisableRequestedAtMs: Flow<Long> = dataStore.data.map { prefs ->
        prefs[Keys.STRICT_DISABLE_REQUESTED_AT_MS] ?: 0L
    }

    // ── Strict mode writes (M7) ───────────────────────────────────────────────

    override suspend fun setStrictModeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.STRICT_MODE_ENABLED] = enabled }
    }

    override suspend fun setStrictPin(salt: String, hash: String) {
        dataStore.edit { prefs ->
            prefs[Keys.STRICT_PIN_SALT] = salt
            prefs[Keys.STRICT_PIN_HASH] = hash
        }
    }

    override suspend fun clearStrictPin() {
        dataStore.edit { prefs ->
            prefs[Keys.STRICT_PIN_SALT] = ""
            prefs[Keys.STRICT_PIN_HASH] = ""
        }
    }

    override suspend fun setStrictDisableDelayMinutes(minutes: Int) {
        dataStore.edit { it[Keys.STRICT_DISABLE_DELAY_MINUTES] = minutes }
    }

    override suspend fun setStrictDisableRequestedAt(requestedAtMs: Long) {
        dataStore.edit { it[Keys.STRICT_DISABLE_REQUESTED_AT_MS] = requestedAtMs }
    }

    // ── Remote rule updates (M10) ─────────────────────────────────────────────

    override val isRemoteRuleUpdatesEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.REMOTE_RULE_UPDATES_ENABLED] ?: false
    }

    override val rulesLastUpdatedMs: Flow<Long> = dataStore.data.map { prefs ->
        prefs[Keys.RULES_LAST_UPDATED_MS] ?: 0L
    }

    override suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.REMOTE_RULE_UPDATES_ENABLED] = enabled }
    }

    override suspend fun setRulesLastUpdatedMs(ms: Long) {
        dataStore.edit { it[Keys.RULES_LAST_UPDATED_MS] = ms }
    }

    // ── Keys ─────────────────────────────────────────────────────────────────

    private object Keys {
        val GLOBAL_BLOCKING           = booleanPreferencesKey("global_blocking_enabled")
        val ONBOARDING_COMPLETED      = booleanPreferencesKey("onboarding_completed")
        val CUSTOM_MESSAGE            = stringPreferencesKey("custom_message")
        val SCHEDULE_ENABLED          = booleanPreferencesKey("schedule_enabled")
        val SCHEDULE_WINDOWS          = stringPreferencesKey("schedule_windows_json")
        val SCHEDULE_CURRENTLY_ACTIVE = booleanPreferencesKey("schedule_currently_active")
        // M6 unlock
        val UNLOCK_EXPIRES_AT         = longPreferencesKey("unlock_expires_at_ms")
        val DAILY_UNLOCK_MINUTES_USED = intPreferencesKey("daily_unlock_minutes_used")
        val DAILY_CAP_MINUTES         = intPreferencesKey("daily_cap_minutes")
        val LAST_UNLOCK_RESET_DATE    = stringPreferencesKey("last_unlock_reset_date")
        val TYPED_PHRASE_REQUIRED     = booleanPreferencesKey("typed_phrase_required")
        // M7 strict mode
        val STRICT_MODE_ENABLED              = booleanPreferencesKey("strict_mode_enabled")
        val STRICT_PIN_SALT                  = stringPreferencesKey("strict_pin_salt")
        val STRICT_PIN_HASH                  = stringPreferencesKey("strict_pin_hash")
        val STRICT_DISABLE_DELAY_MINUTES     = intPreferencesKey("strict_disable_delay_minutes")
        val STRICT_DISABLE_REQUESTED_AT_MS   = longPreferencesKey("strict_disable_requested_at_ms")
        // M10 remote rule updates
        val REMOTE_RULE_UPDATES_ENABLED      = booleanPreferencesKey("remote_rule_updates_enabled")
        val RULES_LAST_UPDATED_MS            = longPreferencesKey("rules_last_updated_ms")

        fun appEnabled(pkg: String)                    = booleanPreferencesKey("app_enabled_$pkg")
        fun targetEnabled(pkg: String, t: BlockTarget) = booleanPreferencesKey("target_enabled_${pkg}_${t.name}")
    }

    // ── Internal helpers ─────────────────────────────────────────────────────

    private fun readWindows(prefs: Preferences): List<ScheduleWindow> {
        val raw = prefs[Keys.SCHEDULE_WINDOWS] ?: return emptyList()
        return runCatching {
            scheduleJson.decodeFromString(ListSerializer(ScheduleWindow.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private fun encodeWindows(windows: List<ScheduleWindow>): String =
        scheduleJson.encodeToString(ListSerializer(ScheduleWindow.serializer()), windows)

    companion object {
        /** Block targets shown in UI; ALL is a schema sentinel. */
        val GRANULAR_TARGETS = listOf(BlockTarget.HOME_FEED, BlockTarget.SHORT_VIDEO, BlockTarget.EXPLORE)

        /** Default daily unlock cap (minutes). */
        const val DEFAULT_DAILY_CAP_MINUTES = 60

        private val scheduleJson = Json { ignoreUnknownKeys = true }
    }
}
