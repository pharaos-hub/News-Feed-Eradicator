package com.feederadicator.feature.settings

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Settings card for Strict Mode (M7).
 *
 * When strict mode is OFF: shows an "Enable Strict Mode" button that launches
 * [com.feederadicator.strict.StrictModeSetupActivity].
 *
 * When strict mode is ON: shows the current delay and a "Disable Strict Mode" button that
 * launches [com.feederadicator.strict.PinEntryActivity].
 *
 * If a delayed-disable countdown is in progress the remaining time is shown.
 */
@Composable
fun StrictModeSection(
    state: StrictModeUiState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (state.isEnabled)
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f)
            else
                MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (state.isEnabled) "🔒 Strict Mode ON" else "Strict Mode",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (state.isEnabled)
                    "A PIN is required to disable blocking. " +
                    "Disable delay: ${state.delayMinutes} min."
                else
                    "Require a PIN and an optional time delay before blocking can be turned off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Countdown banner
            AnimatedVisibility(visible = state.disableRequestedAtMs > 0L && state.remainingDelayMs > 0L) {
                val minutesLeft = state.remainingDelayMs / 60_000L
                val secondsLeft = (state.remainingDelayMs % 60_000L) / 1_000L
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Disabling in %02d:%02d…".format(minutesLeft, secondsLeft),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(12.dp))

            if (state.isEnabled) {
                Button(
                    onClick = {
                        context.startActivity(
                            Intent("com.feederadicator.strict.PinEntryActivity")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Disable Strict Mode")
                }
            } else {
                Button(
                    onClick = {
                        context.startActivity(
                            Intent("com.feederadicator.strict.StrictModeSetupActivity")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Enable Strict Mode")
                }
            }
        }
    }
}
