package com.feederadicator.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.feederadicator.data.prefs.AppPreferences

/**
 * "Temporary unlock" settings section, embedded in [SettingsScreen].
 *
 * Lets the user configure:
 * - Daily cap (slider, 15–120 min, 0 = unlimited)
 * - Friction mode (countdown vs typed phrase)
 *
 * The actual unlock flow lives in [com.feederadicator.unlock.UnlockActivity].
 */
@Composable
fun UnlockSettingsSection(
    viewModel: UnlockSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Temporary unlock", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(vertical = 12.dp))

        // ── Friction mode ─────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Require typed phrase", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = if (state.isTypedPhraseRequired)
                        "Must type \"I choose to scroll\" to unlock"
                    else
                        "3-second countdown before unlock",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.isTypedPhraseRequired,
                onCheckedChange = { viewModel.setTypedPhraseRequired(it) },
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // ── Daily cap ─────────────────────────────────────────────────────────
        Text(
            text = if (state.dailyCapMinutes == 0) "Daily cap: Unlimited"
                   else "Daily cap: ${state.dailyCapMinutes} min/day",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = "${state.usedTodayMinutes} min used today",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = state.dailyCapMinutes.toFloat(),
            onValueChange = { viewModel.setDailyCapMinutes(it.toInt()) },
            valueRange = 0f..120f,
            steps = 7,  // 0, 15, 30, 45, 60, 75, 90, 105, 120
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "0 = unlimited  ·  Steps: 15 min",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}
