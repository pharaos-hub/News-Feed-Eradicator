package com.feederadicator.unlock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Friction mode chosen by the user in Settings. */
enum class FrictionMode { COUNTDOWN, TYPED_PHRASE }

/** What the unlock UI is currently doing. */
sealed interface UnlockUiState {
    /** Friction challenge not yet started. */
    data class Idle(
        val availableDurations: List<Int> = UnlockManager.ALLOWED_DURATIONS,
        val selectedDuration: Int = UnlockManager.ALLOWED_DURATIONS.first(),
        val usedMinutes: Int = 0,
        val capMinutes: Int = AppPreferences.DEFAULT_DAILY_CAP_MINUTES,
        val frictionMode: FrictionMode = FrictionMode.COUNTDOWN,
    ) : UnlockUiState

    /** Countdown friction: N seconds before Confirm activates. */
    data class Countdown(val selectedDuration: Int, val secondsRemaining: Int) : UnlockUiState

    /** Typed-phrase friction: waiting for user to type the magic phrase. */
    data class TypedPhrase(
        val selectedDuration: Int,
        val typedText: String = "",
        val isMatch: Boolean = false,
    ) : UnlockUiState

    /** Unlock was successfully granted. */
    data class Granted(val durationMinutes: Int, val expiresAtMs: Long) : UnlockUiState

    /** Daily cap reached — cannot grant unlock. */
    data class CapReached(val capMinutes: Int, val usedMinutes: Int) : UnlockUiState
}

/**
 * ViewModel for the unlock flow shown by [UnlockActivity].
 *
 * State machine: Idle → Countdown | TypedPhrase → Granted | CapReached
 */
@HiltViewModel
class UnlockViewModel @Inject constructor(
    private val unlockManager: UnlockManager,
    private val appPreferences: AppPreferencesStore,
) : ViewModel() {

    companion object {
        const val COUNTDOWN_SECONDS = 3
        const val REQUIRED_PHRASE   = "I choose to scroll"
    }

    private val _uiState = MutableStateFlow<UnlockUiState>(UnlockUiState.Idle())
    val uiState: StateFlow<UnlockUiState> = _uiState

    private var countdownJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                appPreferences.dailyUnlockMinutesUsed,
                appPreferences.dailyCapMinutes,
                appPreferences.isTypedPhraseRequired,
            ) { used, cap, typedPhrase ->
                Triple(used, cap, typedPhrase)
            }.collect { (used, cap, typedPhrase) ->
                // Only update when in Idle — don't disrupt active friction
                if (_uiState.value is UnlockUiState.Idle) {
                    _uiState.value = UnlockUiState.Idle(
                        usedMinutes  = used,
                        capMinutes   = cap,
                        frictionMode = if (typedPhrase) FrictionMode.TYPED_PHRASE else FrictionMode.COUNTDOWN,
                    )
                }
            }
        }
    }

    // ── Actions ───────────────────────────────────────────────────────────────

    fun selectDuration(minutes: Int) {
        val current = _uiState.value as? UnlockUiState.Idle ?: return
        _uiState.value = current.copy(selectedDuration = minutes)
    }

    /** Begin the friction challenge for the currently-selected duration. */
    fun startFriction() {
        val current = _uiState.value as? UnlockUiState.Idle ?: return
        when (current.frictionMode) {
            FrictionMode.COUNTDOWN    -> startCountdown(current.selectedDuration)
            FrictionMode.TYPED_PHRASE -> _uiState.value = UnlockUiState.TypedPhrase(current.selectedDuration)
        }
    }

    private fun startCountdown(duration: Int) {
        _uiState.value = UnlockUiState.Countdown(duration, COUNTDOWN_SECONDS)
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (remaining in COUNTDOWN_SECONDS - 1 downTo 0) {
                delay(1_000)
                val c = _uiState.value as? UnlockUiState.Countdown ?: return@launch
                _uiState.value = c.copy(secondsRemaining = remaining)
            }
            confirmUnlock()
        }
    }

    fun onPhraseChanged(text: String) {
        val current = _uiState.value as? UnlockUiState.TypedPhrase ?: return
        _uiState.value = current.copy(typedText = text, isMatch = text == REQUIRED_PHRASE)
    }

    /** Confirms the unlock after friction is satisfied. No-op if phrase doesn't match. */
    fun confirmUnlock() {
        val duration = when (val s = _uiState.value) {
            is UnlockUiState.Countdown   -> s.selectedDuration
            is UnlockUiState.TypedPhrase -> if (s.isMatch) s.selectedDuration else return
            else                          -> return
        }
        viewModelScope.launch {
            when (val result = unlockManager.requestUnlock(duration)) {
                is UnlockResult.Granted          -> _uiState.value = UnlockUiState.Granted(result.durationMinutes, result.expiresAtMs)
                is UnlockResult.DeniedCapReached -> _uiState.value = UnlockUiState.CapReached(result.capMinutes, result.usedMinutes)
            }
        }
    }

    /** Cancels an in-progress friction and returns to Idle. */
    fun cancelFriction() {
        countdownJob?.cancel()
        viewModelScope.launch {
            val used   = appPreferences.dailyUnlockMinutesUsed.first()
            val cap    = appPreferences.dailyCapMinutes.first()
            val phrase = appPreferences.isTypedPhraseRequired.first()
            _uiState.value = UnlockUiState.Idle(
                usedMinutes  = used,
                capMinutes   = cap,
                frictionMode = if (phrase) FrictionMode.TYPED_PHRASE else FrictionMode.COUNTDOWN,
            )
        }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }
}
