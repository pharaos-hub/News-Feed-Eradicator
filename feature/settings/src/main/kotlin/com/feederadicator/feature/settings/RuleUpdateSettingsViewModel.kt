package com.feederadicator.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.remote.RuleUpdateScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * UI state for the remote rule updates section in [SettingsScreen] (M10).
 */
data class RuleUpdateUiState(
    /** Whether daily automatic background rule updates are enabled (opt-in). */
    val isAutoUpdateEnabled: Boolean = false,
    /** Human-readable timestamp of the last update, e.g. "Dec 14, 2026 at 22:15" or "Never". */
    val lastUpdatedText: String = "Never",
)

/**
 * ViewModel for configuring and triggering remote rule updates in [SettingsScreen].
 */
@HiltViewModel
class RuleUpdateSettingsViewModel @Inject constructor(
    private val prefs: AppPreferencesStore,
    private val scheduler: RuleUpdateScheduler,
) : ViewModel() {

    val uiState: StateFlow<RuleUpdateUiState> = combine(
        prefs.isRemoteRuleUpdatesEnabled,
        prefs.rulesLastUpdatedMs,
    ) { autoEnabled, lastUpdatedMs ->
        RuleUpdateUiState(
            isAutoUpdateEnabled = autoEnabled,
            lastUpdatedText = formatLastUpdated(lastUpdatedMs),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RuleUpdateUiState(),
    )

    /** Opts into or out of daily background remote rule updates. */
    fun setAutoUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setRemoteRuleUpdatesEnabled(enabled)
            scheduler.syncPeriodicSchedule(enabled)
        }
    }

    /** Enqueues an immediate one-time remote rule update check. */
    fun refreshNow() {
        scheduler.triggerImmediateUpdate()
    }

    companion object {
        /** Formats epoch milliseconds into a readable timestamp, or `"Never"` when `0L`. */
        fun formatLastUpdated(ms: Long): String {
            if (ms <= 0L) return "Never"
            val formatter = SimpleDateFormat("MMM d, yyyy 'at' HH:mm", Locale.US)
            return formatter.format(Date(ms))
        }
    }
}
