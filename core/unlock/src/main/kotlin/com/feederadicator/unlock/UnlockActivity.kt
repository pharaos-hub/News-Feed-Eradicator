package com.feederadicator.unlock

import android.app.Activity
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint

/**
 * Transparent-ish Activity shown over the lock screen / foreground app when the user taps
 * "Take a break →" on the overlay.
 *
 * Shows:
 * 1. Duration selector (5 / 10 / 15 min chips).
 * 2. Friction gate (countdown or typed phrase).
 * 3. Grant or cap-reached feedback.
 *
 * The Activity finishes itself after a successful grant or on Cancel. The overlay reacts
 * automatically via [com.feederadicator.data.repository.RuleRepository.unlockGate].
 */
@AndroidEntryPoint
class UnlockActivity : ComponentActivity() {

    private val viewModel: UnlockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val state by viewModel.uiState.collectAsState()

                    // Auto-finish when granted
                    LaunchedEffect(state) {
                        if (state is UnlockUiState.Granted) {
                            setResult(Activity.RESULT_OK)
                            finish()
                        }
                    }

                    UnlockScreen(
                        state          = state,
                        onSelectDuration  = viewModel::selectDuration,
                        onStartFriction   = viewModel::startFriction,
                        onPhraseChanged   = viewModel::onPhraseChanged,
                        onConfirm         = viewModel::confirmUnlock,
                        onCancel          = {
                            viewModel.cancelFriction()
                            if (state is UnlockUiState.Idle || state is UnlockUiState.CapReached) finish()
                        },
                    )
                }
            }
        }
    }

    companion object {
        /** Creates a launch [Intent] for [UnlockActivity]. */
        fun createIntent(context: Context): Intent =
            Intent(context, UnlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// UI
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun UnlockScreen(
    state: UnlockUiState,
    onSelectDuration: (Int) -> Unit,
    onStartFriction: () -> Unit,
    onPhraseChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (state) {
            is UnlockUiState.Idle       -> IdleContent(state, onSelectDuration, onStartFriction, onCancel)
            is UnlockUiState.Countdown  -> CountdownContent(state, onCancel)
            is UnlockUiState.TypedPhrase -> TypedPhraseContent(state, onPhraseChanged, onConfirm, onCancel)
            is UnlockUiState.CapReached  -> CapReachedContent(state, onCancel)
            is UnlockUiState.Granted     -> Text("Unlocked! Closing…")
        }
    }
}

@Composable
private fun IdleContent(
    state: UnlockUiState.Idle,
    onSelectDuration: (Int) -> Unit,
    onStartFriction: () -> Unit,
    onCancel: () -> Unit,
) {
    Text("Take a break", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))

    if (state.capMinutes > 0) {
        Text(
            text = "${state.usedMinutes} / ${state.capMinutes} min used today",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
            progress = { (state.usedMinutes.toFloat() / state.capMinutes).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
    }

    Spacer(Modifier.height(16.dp))
    Text("How long?", style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.availableDurations.forEach { dur ->
            FilterChip(
                selected  = dur == state.selectedDuration,
                onClick   = { onSelectDuration(dur) },
                label     = { Text("${dur}m") },
            )
        }
    }

    Spacer(Modifier.height(24.dp))
    Button(onClick = onStartFriction, modifier = Modifier.fillMaxWidth()) {
        Text("Continue →")
    }
    TextButton(onClick = onCancel) { Text("Cancel") }
}

@Composable
private fun CountdownContent(state: UnlockUiState.Countdown, onCancel: () -> Unit) {
    Text("Are you sure?", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(16.dp))
    Text(
        text = if (state.secondsRemaining > 0) "${state.secondsRemaining}" else "Unlocking…",
        style = MaterialTheme.typography.displayLarge,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Unlocking in ${state.secondsRemaining}s…",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(24.dp))
    TextButton(onClick = onCancel) { Text("Cancel") }
}

@Composable
private fun TypedPhraseContent(
    state: UnlockUiState.TypedPhrase,
    onPhraseChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Text("Type to confirm", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))
    Text(
        text = "\"${UnlockViewModel.REQUIRED_PHRASE}\"",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = state.typedText,
        onValueChange = onPhraseChanged,
        singleLine = true,
        placeholder = { Text("Type the phrase above") },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(16.dp))
    Button(
        onClick = onConfirm,
        enabled = state.isMatch,
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Unlock") }
    TextButton(onClick = onCancel) { Text("Cancel") }
}

@Composable
private fun CapReachedContent(state: UnlockUiState.CapReached, onCancel: () -> Unit) {
    Text("Daily limit reached", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))
    Text(
        text = "You've used all ${state.capMinutes} minutes of your daily unlock allowance.",
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(24.dp))
    Button(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Back") }
}
