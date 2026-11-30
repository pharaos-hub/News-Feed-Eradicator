package com.feederadicator.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Home screen — the main screen of Feed Eradicator.
 *
 * Shows:
 * - Service running status chip
 * - Global on/off toggle
 * - Per-app toggle list with "coming soon" labels for M9 apps
 *
 * @param onNavigateToSettings  Navigation callback to the Settings screen.
 * @param onNavigateToStats     Navigation callback to the Stats screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToStats: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Feed Eradicator") },
                actions = {
                    IconButton(onClick = onNavigateToStats) {
                        Icon(Icons.Outlined.BarChart, contentDescription = "Stats")
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {

            // ── Status card ──────────────────────────────────────────────────
            item {
                ServiceStatusCard(
                    isServiceRunning = state.isServiceRunning,
                    isGlobalEnabled = state.isGlobalBlockingEnabled,
                    onGlobalToggle = { viewModel.setGlobalBlocking(it) },
                )
            }

            // ── Section header ───────────────────────────────────────────────
            item {
                Text(
                    text = "Blocked apps",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
            }

            // ── Per-app toggle rows ──────────────────────────────────────────
            items(
                items = state.appStates,
                key = { it.app.appPackage },
            ) { appState ->
                AppToggleRow(
                    appState = appState,
                    enabled = state.isGlobalBlockingEnabled,
                    onToggle = { viewModel.setAppEnabled(appState.app.appPackage, it) },
                )
            }
        }
    }
}

// ─── Sub-composables ──────────────────────────────────────────────────────────

@Composable
private fun ServiceStatusCard(
    isServiceRunning: Boolean,
    isGlobalEnabled: Boolean,
    onGlobalToggle: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isServiceRunning && isGlobalEnabled)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isServiceRunning) Icons.Outlined.CheckCircle
                              else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (isServiceRunning) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isServiceRunning) "Service active" else "Service disabled",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = if (!isServiceRunning)
                        "Enable in Settings → Accessibility"
                    else if (!isGlobalEnabled)
                        "Blocking paused"
                    else
                        "Feeds will be replaced",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = isGlobalEnabled,
                onCheckedChange = onGlobalToggle,
                enabled = isServiceRunning,
            )
        }
    }
}

@Composable
private fun AppToggleRow(
    appState: HomeViewModel.AppToggleState,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = appState.app.displayName,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = if (appState.hasRule) appState.app.appPackage
                       else "${appState.app.appPackage} · coming in M9",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = appState.isEnabled,
            onCheckedChange = onToggle,
            enabled = enabled && appState.hasRule,
        )
    }
}
