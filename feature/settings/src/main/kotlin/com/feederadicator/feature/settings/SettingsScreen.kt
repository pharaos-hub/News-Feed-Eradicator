package com.feederadicator.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.rules.model.BlockTarget

/**
 * Settings screen: block-granularity controls per supported app.
 *
 * Shows an expandable card per app. When expanded, each [AppPreferences.GRANULAR_TARGETS]
 * entry is shown as a labelled switch. Apps without a rule file yet show a "Rule coming soon"
 * note instead of target switches.
 *
 * Milestones 5–7 will add Schedule, Temporary Unlock, and Strict Mode sections below.
 */
@Composable
fun SettingsScreen(
    viewModel: GranularityViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val expandedPkg by viewModel.expandedPkg.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        item {
            Text(
                text = "Block granularity",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }

        items(
            items = uiState.appGranularities,
            key = { it.app.appPackage },
        ) { granularity ->
            GranularityCard(
                granularity = granularity,
                isExpanded = expandedPkg == granularity.app.appPackage,
                onHeaderClick = { viewModel.setExpandedApp(granularity.app.appPackage) },
                onTargetToggle = { target, enabled ->
                    viewModel.toggleTarget(granularity.app.appPackage, target, enabled)
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        // TODO(M6): Temporary unlock section
        // TODO(M7): Strict mode section

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            ScheduleSection()
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            UnlockSettingsSection()
        }

        item {
            val strictVm: StrictModeSettingsViewModel = hiltViewModel()
            val strictState by strictVm.uiState.collectAsState()
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            StrictModeSection(state = strictState)
            Spacer(modifier = Modifier.height(16.dp))
        }        // TODO(M7): Strict mode section
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun GranularityCard(
    granularity: AppGranularity,
    isExpanded: Boolean,
    onHeaderClick: () -> Unit,
    onTargetToggle: (BlockTarget, Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        // ── Header row ───────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = granularity.isAppEnabled,
                    onClick = onHeaderClick,
                )
                .semantics { role = Role.Button }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = granularity.app.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (!granularity.isAppEnabled) {
                    Text(
                        text = "App blocking is off",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (granularity.isAppEnabled) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                )
            }
        }

        // ── Expandable target list ────────────────────────────────────────────
        AnimatedVisibility(
            visible = isExpanded && granularity.isAppEnabled,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column {
                HorizontalDivider()
                if (granularity.hasRuleFile) {
                    AppPreferences.GRANULAR_TARGETS.forEach { target ->
                        TargetToggleRow(
                            label = GranularityViewModel.labelFor(target),
                            checked = target in granularity.enabledTargets,
                            onCheckedChange = { enabled -> onTargetToggle(target, enabled) },
                        )
                    }
                } else {
                    Text(
                        text = "Full rule support coming in M9",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Toggle row
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TargetToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
