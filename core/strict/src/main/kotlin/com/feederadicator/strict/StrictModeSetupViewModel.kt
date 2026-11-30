package com.feederadicator.strict

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.StrictModeEvaluator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Drives the strict-mode setup wizard (enable flow).
 *
 * State machine:
 *   EnterPin --> ConfirmPin (first PIN accepted)
 *   ConfirmPin --> PinMismatch (PINs don't match; resets to EnterPin after delay)
 *   ConfirmPin --> ChooseDelay (PINs match)
 *   ChooseDelay --> Done (user saves delay selection)
 */
@HiltViewModel
class StrictModeSetupViewModel @Inject constructor(
    private val appPreferences: AppPreferencesStore,
    private val strictModeManager: StrictModeManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow<SetupUiState>(SetupUiState.EnterPin)
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    private var pendingPin: String = ""

    // Current delay selection (shown on ChooseDelay screen)
    val delayOptions = StrictModeEvaluator.ALLOWED_DELAYS
    private val _selectedDelayMinutes =
        MutableStateFlow(StrictModeEvaluator.DEFAULT_DISABLE_DELAY_MINUTES)
    val selectedDelayMinutes: StateFlow<Int> = _selectedDelayMinutes.asStateFlow()

    fun submitFirstPin(pin: String) {
        if (pin.length < 4) {
            _uiState.value = SetupUiState.WeakPin
            return
        }
        pendingPin = pin
        _uiState.value = SetupUiState.ConfirmPin
    }

    fun submitConfirmPin(pin: String) {
        if (pin != pendingPin) {
            _uiState.value = SetupUiState.PinMismatch
            viewModelScope.launch {
                kotlinx.coroutines.delay(ERROR_DISPLAY_MS)
                pendingPin = ""
                _uiState.value = SetupUiState.EnterPin
            }
            return
        }
        _uiState.value = SetupUiState.ChooseDelay
    }

    fun selectDelay(minutes: Int) {
        require(minutes in delayOptions) { "Invalid delay: $minutes" }
        _selectedDelayMinutes.value = minutes
    }

    fun save() {
        viewModelScope.launch {
            // Store delay preference first so it's ready when manager uses it
            appPreferences.setStrictDisableDelayMinutes(_selectedDelayMinutes.value)
            strictModeManager.enableStrictMode(pendingPin)
            _uiState.value = SetupUiState.Done
        }
    }

    companion object {
        const val ERROR_DISPLAY_MS = 1_500L
    }
}

sealed interface SetupUiState {
    data object EnterPin   : SetupUiState
    data object ConfirmPin : SetupUiState
    data object PinMismatch: SetupUiState
    data object WeakPin    : SetupUiState
    data object ChooseDelay: SetupUiState
    data object Done       : SetupUiState
}
