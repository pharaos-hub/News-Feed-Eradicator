package com.feederadicator.feature.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.feederadicator.rules.DayBarData

/**
 * Stats dashboard (M8).
 *
 * Layout (top → bottom):
 *  1. Time-saved card (30-day total)
 *  2. Streak badge
 *  3. 7-day bar chart (Compose Canvas — no external chart lib)
 */
@Composable
fun StatsScreen(
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Your Stats",
            style = MaterialTheme.typography.headlineSmall,
        )

        // ── Time saved card ───────────────────────────────────────────────────
        StatCard(
            label = "Time saved (30 days)",
            value = state.totalTimeSaved,
            emoji = "⏱️",
        )

        // ── Streak badge ──────────────────────────────────────────────────────
        StreakCard(streakDays = state.streakDays)

        // ── 7-day bar chart ───────────────────────────────────────────────────
        WeeklyBarChart(bars = state.weeklyBars)
    }
}

// ── Composable sub-components ─────────────────────────────────────────────────

@Composable
private fun StatCard(
    label: String,
    value: String,
    emoji: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = emoji, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun StreakCard(streakDays: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (streakDays > 0)
                MaterialTheme.colorScheme.tertiaryContainer
            else
                MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Circular badge
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        if (streakDays > 0)
                            MaterialTheme.colorScheme.tertiary
                        else
                            MaterialTheme.colorScheme.outlineVariant
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$streakDays",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (streakDays > 0)
                        MaterialTheme.colorScheme.onTertiary
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    text = if (streakDays == 1) "day streak 🔥" else "day streak",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (streakDays == 0)
                        "Block a feed today to start your streak"
                    else
                        "Consecutive days with at least one blocked feed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeeklyBarChart(
    bars: List<DayBarData>,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Last 7 days (minutes blocked)",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(12.dp))

            if (bars.isEmpty() || bars.all { it.minutes == 0 }) {
                Text(
                    text = "No blocking sessions yet this week",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            } else {
                val maxMinutes = bars.maxOf { it.minutes }.coerceAtLeast(1)
                val barColor = MaterialTheme.colorScheme.primary
                val barColorLight = MaterialTheme.colorScheme.primaryContainer

                // Animate bars on composition
                var triggered by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { triggered = true }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    bars.forEach { bar ->
                        val fraction = bar.minutes.toFloat() / maxMinutes
                        val animatedFraction by animateFloatAsState(
                            targetValue = if (triggered) fraction else 0f,
                            animationSpec = tween(durationMillis = 600),
                            label = "bar_${bar.label}",
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f),
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth(0.6f)
                                    .height(100.dp),
                            ) {
                                val barHeight = size.height * animatedFraction
                                drawRect(
                                    color = barColorLight,
                                    topLeft = Offset(0f, 0f),
                                    size = Size(size.width, size.height),
                                )
                                if (barHeight > 0f) {
                                    drawRect(
                                        color = barColor,
                                        topLeft = Offset(0f, size.height - barHeight),
                                        size = Size(size.width, barHeight),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = bar.label,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Max: ${bars.maxOf { it.minutes }} min",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
