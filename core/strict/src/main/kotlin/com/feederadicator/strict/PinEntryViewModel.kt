package com.feederadicator.strict

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.StrictModeEvaluator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Drives the PIN-entry screen used to disable strict mode (or confirm change of settings).
 *
 * State machine:
 *   Idle --> Verifying (user submits PIN)
 *   Verifying --> WrongPin (bad PIN; auto-resets after 2s)
 *   Verifying --> DelayCountdown (correct PIN, delay > 0)
 *   Verifying --> Dismissed (correct PIN, delay == 0)
 *   DelayCountdown --> Dismissed (countdown expires; alarm handles DataStore)
 *   DelayCountdown --> Cancelled (user cancels the pending delay)
 */
@HiltViewModel
class PinEntryViewModel @Inject constructor(
    private val appPreferences: AppPreferencesStore,
    private val strictModeManager: StrictModeManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow<PinEntryUiState>(PinEntryUiState.Idle)
    val uiState: StateFlow<PinEntryUiState> = _uiState.asStateFlow()

    // ── User actions ──────────────────────────────────────────────────────────

    fun submitPin(pin: String) {
        if (_uiState.value is PinEntryUiState.Verifying) return
        _uiState.value = PinEntryUiState.Verifying
        viewModelScope.launch {
            when (val result = strictModeManager.requestDisable(pin)) {
                StrictModeResult.WrongPin -> {
                    _uiState.value = PinEntryUiState.WrongPin
                    delay(ERROR_DISPLAY_MS)
                    _uiState.value = PinEntryUiState.Idle
                }
                StrictModeResult.Disabled -> {
                    _uiState.value = PinEntryUiState.Dismissed
                }
                is StrictModeResult.DelayStarted -> {
                    _uiState.value = PinEntryUiState.DelayCountdown(result.remainingMs)
                    startCountdownTicker(result.remainingMs)
                }
                else -> _uiState.value = PinEntryUiState.Idle
            }
        }
    }

    fun cancelDelay() {
        viewModelScope.launch {
            strictModeManager.cancelDelayedDisable()
            _uiState.value = PinEntryUiState.Cancelled
        }
    }

    // ── Countdown ticker ──────────────────────────────────────────────────────

    private fun startCountdownTicker(remainingMs: Long) {
        viewModelScope.launch {
            var remaining = remainingMs
            while (remaining > 0) {
                delay(TICK_MS)
                remaining -= TICK_MS
                val current = _uiState.value
                if (current !is PinEntryUiState.DelayCountdown) break
                _uiState.value = PinEntryUiState.DelayCountdown(maxOf(0L, remaining))
            }
            if (_uiState.value is PinEntryUiState.DelayCountdown) {
                _uiState.value = PinEntryUiState.Dismissed
            }
        }
    }

    companion object {
        const val ERROR_DISPLAY_MS = 2_000L
        const val TICK_MS          = 1_000L
    }
}

sealed interface PinEntryUiState {
    data object Idle        : PinEntryUiState
    data object Verifying   : PinEntryUiState
    data object WrongPin    : PinEntryUiState
    data object Dismissed   : PinEntryUiState
    data object Cancelled   : PinEntryUiState
    data class  DelayCountdown(val remainingMs: Long) : PinEntryUiState
}
