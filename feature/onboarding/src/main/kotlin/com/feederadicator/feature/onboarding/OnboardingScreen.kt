package com.feederadicator.feature.onboarding

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Onboarding screen displayed on first launch (or when permissions are revoked).
 *
 * ## Google Play Accessibility API policy compliance
 * This screen satisfies the mandatory "prominent disclosure" requirement by:
 * 1. Explicitly naming every data type accessed (on-screen view hierarchy of listed apps).
 * 2. Stating that data is never transmitted or stored outside the device.
 * 3. Being presented **before** the user is directed to enable the Accessibility Service.
 *
 * @param onCompleted  Called when both permissions are granted and the user taps "Get started".
 */
@Composable
fun OnboardingScreen(
    onCompleted: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            // ── Hero ──────────────────────────────────────────────────────────
            Text(text = "🚫📱", style = MaterialTheme.typography.displayMedium)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Feed Eradicator",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Reclaim your attention",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(32.dp))

            // ── Prominent Accessibility Disclosure (Play policy required) ──────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    .padding(16.dp),
            ) {
                Text(
                    text = "⚠️  Before you continue",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Feed Eradicator uses Android's Accessibility Service to detect " +
                        "when you are viewing a social media feed inside a supported app " +
                        "(Facebook, Instagram, and others you choose to enable).\n\n" +
                        "Specifically, the service reads the on-screen view hierarchy of " +
                        "those apps — only to identify whether the feed area is visible.\n\n" +
                        "The service does NOT read post content, messages, passwords, or " +
                        "any personal information. No data is transmitted outside your device " +
                        "or shared with any third party.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(Modifier.height(28.dp))

            // ── Permission steps ──────────────────────────────────────────────
            Text(
                text = "Two quick steps",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))

            // Step 1 — Accessibility Service
            PermissionRow(
                stepNumber = "1",
                title = "Enable Accessibility Service",
                description = "Lets Feed Eradicator detect when a feed is visible.",
                isGranted = state.isAccessibilityGranted,
                buttonLabel = if (state.isAccessibilityGranted) "Granted ✓" else "Open Settings",
                onButtonClick = {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                },
            )

            Spacer(Modifier.height(12.dp))

            // Step 2 — Draw over apps
            PermissionRow(
                stepNumber = "2",
                title = "Allow display over other apps",
                description = "Required to show the calm replacement screen.",
                isGranted = state.isOverlayGranted,
                buttonLabel = if (state.isOverlayGranted) "Granted ✓" else "Open Settings",
                onButtonClick = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(intent)
                },
            )

            Spacer(Modifier.height(32.dp))

            // ── Get Started ───────────────────────────────────────────────────
            AnimatedVisibility(
                visible = state.isAccessibilityGranted,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Button(
                    onClick = {
                        viewModel.markOnboardingCompleted()
                        onCompleted()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = "Get started →",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }

            AnimatedVisibility(visible = !state.isAccessibilityGranted) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = "Grant Accessibility Service to continue",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "You can review Feed Eradicator's full privacy policy in Settings → About.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ─── Internal composable ──────────────────────────────────────────────────────

@Composable
private fun PermissionRow(
    stepNumber: String,
    title: String,
    description: String,
    isGranted: Boolean,
    buttonLabel: String,
    onButtonClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (isGranted) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
            contentDescription = if (isGranted) "Granted" else "Not yet granted",
            tint = if (isGranted) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Step $stepNumber — $title",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilledTonalButton(
            onClick = onButtonClick,
            enabled = !isGranted,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelSmall)
        }
    }
}
