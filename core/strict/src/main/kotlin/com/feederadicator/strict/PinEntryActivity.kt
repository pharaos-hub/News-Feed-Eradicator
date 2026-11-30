package com.feederadicator.strict

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint

/**
 * Full-screen activity for PIN entry when disabling strict mode.
 *
 * Launched by [com.feederadicator.feature.settings.SettingsScreen] or by
 * [com.feederadicator.core.overlay.OverlayManager] when the user taps "Disable Strict Mode".
 * Finishes with [RESULT_OK] when the disable succeeds (immediate or after delay completes),
 * or [RESULT_CANCELED] when the user dismisses / cancels.
 */
@AndroidEntryPoint
class PinEntryActivity : ComponentActivity() {

    private val viewModel: PinEntryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                // Auto-finish on terminal states
                LaunchedEffect(state) {
                    when (state) {
                        PinEntryUiState.Dismissed -> { setResult(RESULT_OK); finish() }
                        PinEntryUiState.Cancelled -> { setResult(RESULT_CANCELED); finish() }
                        else -> Unit
                    }
                }

                PinEntryScreen(
                    state       = state,
                    onSubmitPin = viewModel::submitPin,
                    onCancel    = { setResult(RESULT_CANCELED); finish() },
                    onCancelDelay = viewModel::cancelDelay,
                )
            }
        }
    }
}

@Composable
private fun PinEntryScreen(
    state: PinEntryUiState,
    onSubmitPin: (String) -> Unit,
    onCancel: () -> Unit,
    onCancelDelay: () -> Unit,
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (state) {
                is PinEntryUiState.DelayCountdown -> {
                    val minutesLeft = state.remainingMs / 60_000L
                    val secondsLeft = (state.remainingMs % 60_000L) / 1_000L
                    Text(
                        text = "Strict mode disabling in",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "%02d:%02d".format(minutesLeft, secondsLeft),
                        style = MaterialTheme.typography.displayMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Blocking will turn off automatically when the timer reaches zero.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    TextButton(onClick = onCancelDelay) {
                        Text("Cancel and keep strict mode on")
                    }
                }

                PinEntryUiState.Verifying -> {
                    CircularProgressIndicator()
                }

                else -> {
                    // Idle, WrongPin
                    var pin by remember { mutableStateOf("") }
                    Text(
                        text = "Enter your strict-mode PIN",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 8) pin = it },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = state is PinEntryUiState.WrongPin,
                        supportingText = if (state is PinEntryUiState.WrongPin) {
                            { Text("Incorrect PIN. Try again.") }
                        } else null,
                        singleLine = true,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    ) {
                        TextButton(onClick = onCancel) { Text("Cancel") }
                        Button(
                            onClick = { onSubmitPin(pin) },
                            enabled = pin.length >= 4,
                        ) { Text("Confirm") }
                    }
                }
            }
        }
    }
}
