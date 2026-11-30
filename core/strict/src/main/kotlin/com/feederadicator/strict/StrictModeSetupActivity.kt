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
import androidx.compose.material3.FilterChip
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
 * Strict-mode setup wizard: collects PIN (enter + confirm) then delay preference.
 *
 * Finishes with [RESULT_OK] when setup is complete, [RESULT_CANCELED] on dismiss.
 */
@AndroidEntryPoint
class StrictModeSetupActivity : ComponentActivity() {

    private val viewModel: StrictModeSetupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val selectedDelay by viewModel.selectedDelayMinutes.collectAsStateWithLifecycle()

                LaunchedEffect(state) {
                    if (state == SetupUiState.Done) { setResult(RESULT_OK); finish() }
                }

                SetupScreen(
                    state          = state,
                    delayOptions   = viewModel.delayOptions,
                    selectedDelay  = selectedDelay,
                    onFirstPin     = viewModel::submitFirstPin,
                    onConfirmPin   = viewModel::submitConfirmPin,
                    onSelectDelay  = viewModel::selectDelay,
                    onSave         = viewModel::save,
                    onCancel       = { setResult(RESULT_CANCELED); finish() },
                )
            }
        }
    }
}

@Composable
private fun SetupScreen(
    state: SetupUiState,
    delayOptions: List<Int>,
    selectedDelay: Int,
    onFirstPin: (String) -> Unit,
    onConfirmPin: (String) -> Unit,
    onSelectDelay: (Int) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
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
                SetupUiState.EnterPin, SetupUiState.WeakPin -> {
                    PinInputStep(
                        title = "Create a strict-mode PIN",
                        subtitle = "You'll need this PIN to disable blocking later.",
                        isError = state == SetupUiState.WeakPin,
                        errorText = "PIN must be at least 4 digits.",
                        onSubmit = onFirstPin,
                        onCancel = onCancel,
                    )
                }
                SetupUiState.ConfirmPin, SetupUiState.PinMismatch -> {
                    PinInputStep(
                        title = "Confirm your PIN",
                        subtitle = "Enter your PIN again to confirm.",
                        isError = state == SetupUiState.PinMismatch,
                        errorText = "PINs don't match. Try again.",
                        onSubmit = onConfirmPin,
                        onCancel = onCancel,
                    )
                }
                SetupUiState.ChooseDelay -> {
                    Text("Choose disable delay", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "After entering your PIN, blocking will stay on for this long. " +
                               "0 = turn off immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        delayOptions.forEach { min ->
                            FilterChip(
                                selected = min == selectedDelay,
                                onClick = { onSelectDelay(min) },
                                label = { Text(if (min == 0) "Off" else "${min}m") },
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                        Text("Enable Strict Mode")
                    }
                }
                SetupUiState.Done -> {
                    // LaunchedEffect above handles finish
                    Text("Setting up…")
                }
            }
        }
    }
}

@Composable
private fun PinInputStep(
    title: String,
    subtitle: String,
    isError: Boolean,
    errorText: String,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var pin by remember(isError) { mutableStateOf("") }
    Text(title, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Text(subtitle, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = pin,
        onValueChange = { if (it.length <= 8) pin = it },
        label = { Text("PIN") },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        isError = isError,
        supportingText = if (isError) { { Text(errorText) } } else null,
        singleLine = true,
    )
    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
    ) {
        TextButton(onClick = onCancel) { Text("Cancel") }
        Button(onClick = { onSubmit(pin) }, enabled = pin.length >= 4) { Text("Next") }
    }
}
