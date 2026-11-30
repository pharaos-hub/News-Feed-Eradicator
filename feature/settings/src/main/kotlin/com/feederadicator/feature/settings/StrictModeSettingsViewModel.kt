package com.feederadicator.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.StrictModeEvaluator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class StrictModeUiState(
    val isEnabled: Boolean = false,
    val hasPin: Boolean = false,
    val delayMinutes: Int = StrictModeEvaluator.DEFAULT_DISABLE_DELAY_MINUTES,
    val disableRequestedAtMs: Long = 0L,
    val remainingDelayMs: Long = 0L,
)

@HiltViewModel
class StrictModeSettingsViewModel @Inject constructor(
    private val appPreferences: AppPreferencesStore,
) : ViewModel() {

    val uiState: StateFlow<StrictModeUiState> = combine(
        appPreferences.isStrictModeEnabled,
        appPreferences.strictPinHash,
        appPreferences.strictDisableDelayMinutes,
        appPreferences.strictDisableRequestedAtMs,
    ) { isEnabled, pinHash, delayMin, requestedAt ->
        val nowMs = System.currentTimeMillis()
        val remaining = StrictModeEvaluator.remainingDelayMs(requestedAt, delayMin, nowMs)
        StrictModeUiState(
            isEnabled              = isEnabled,
            hasPin                 = pinHash.isNotBlank(),
            delayMinutes           = delayMin,
            disableRequestedAtMs   = requestedAt,
            remainingDelayMs       = remaining,
        )
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000),
        initialValue = StrictModeUiState(),
    )
}
