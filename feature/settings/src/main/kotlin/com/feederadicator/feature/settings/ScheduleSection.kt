package com.feederadicator.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.feederadicator.rules.model.ScheduleWindow

/**
 * Schedule section composable, embedded in [SettingsScreen].
 *
 * Shows:
 * - A master "Enable schedule" switch with a status chip (Active now / Inactive)
 * - A list of configured [ScheduleWindow]s, each with a delete button
 * - An "Add window" button that opens a simple picker dialog
 *
 * Note: For a production app the time picker would use `material3.TimePicker`. To avoid
 * adding an extra dialog dependency we use Sliders here (hour 0–23, minute 0–59). This
 * is documented as a TODO for pre-launch polish.
 */
@Composable
fun ScheduleSection(
    viewModel: ScheduleViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // ── Section header ────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Schedule", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (!state.isScheduleEnabled) "Blocking runs all the time"
                           else if (state.isCurrentlyActive) "Active now"
                           else "Inactive — outside schedule window",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.isScheduleEnabled,
                onCheckedChange = { viewModel.setScheduleEnabled(it) },
            )
        }

        // ── Window list ───────────────────────────────────────────────────────
        if (state.isScheduleEnabled) {
            if (state.windows.isEmpty()) {
                Text(
                    text = "No windows — blocking is inactive on schedule. Add a window below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            } else {
                state.windows.forEach { window ->
                    ScheduleWindowRow(
                        window = window,
                        onDelete = { viewModel.removeWindow(window.id) },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // ── Add button ────────────────────────────────────────────────────
            TextButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add window")
            }
        }
    }

    // ── Add-window dialog ─────────────────────────────────────────────────────
    if (showAddDialog) {
        AddScheduleWindowDialog(
            onConfirm = { days, sh, sm, eh, em ->
                viewModel.addWindow(days, sh, sm, eh, em)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Window row
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ScheduleWindowRow(
    window: ScheduleWindow,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${ScheduleViewModel.formatTime(window.startHour, window.startMinute)}" +
                           " – ${ScheduleViewModel.formatTime(window.endHour, window.endMinute)}",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = ScheduleViewModel.formatDays(window.activeDays),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Remove window")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Add-window dialog
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddScheduleWindowDialog(
    onConfirm: (days: Set<Int>, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val selectedDays = remember { mutableStateOf(ScheduleWindow.WEEKDAYS.toMutableSet()) }
    var startHour   by remember { mutableFloatStateOf(9f) }
    var startMinute by remember { mutableFloatStateOf(0f) }
    var endHour     by remember { mutableFloatStateOf(17f) }
    var endMinute   by remember { mutableFloatStateOf(0f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add schedule window") },
        text = {
            Column {
                // ── Day picker ────────────────────────────────────────────────
                Text("Days", style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayNames.forEachIndexed { i, name ->
                        val dow = i + 1
                        FilterChip(
                            selected = dow in selectedDays.value,
                            onClick = {
                                val current = selectedDays.value
                                if (dow in current) current.remove(dow)
                                else current.add(dow)
                                selectedDays.value = current.toMutableSet()
                            },
                            label = { Text(name) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // ── Start time ────────────────────────────────────────────────
                Text(
                    "Start: ${ScheduleViewModel.formatTime(startHour.toInt(), startMinute.toInt())}",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(value = startHour, onValueChange = { startHour = it }, valueRange = 0f..23f, steps = 22)
                Slider(value = startMinute, onValueChange = { startMinute = it }, valueRange = 0f..59f, steps = 58)

                Spacer(modifier = Modifier.height(8.dp))

                // ── End time ──────────────────────────────────────────────────
                Text(
                    "End: ${ScheduleViewModel.formatTime(endHour.toInt(), endMinute.toInt())}",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(value = endHour, onValueChange = { endHour = it }, valueRange = 0f..23f, steps = 22)
                Slider(value = endMinute, onValueChange = { endMinute = it }, valueRange = 0f..59f, steps = 58)

                // Note: overnight windows (start > end) are valid and handled by ScheduleEvaluator.
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (selectedDays.value.isNotEmpty()) {
                        onConfirm(
                            selectedDays.value.toSet(),
                            startHour.toInt(), startMinute.toInt(),
                            endHour.toInt(), endMinute.toInt(),
                        )
                    }
                },
                enabled = selectedDays.value.isNotEmpty(),
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
