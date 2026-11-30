package com.feederadicator.overlay.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feederadicator.overlay.model.Quote
import com.feederadicator.rules.model.BlockTarget
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------
// Design tokens
// ---------------------------------------------------------------------------

private val OverlayBackground = Color(0xFF0D1B2A)   // deep navy — calm, non-stimulating
private val QuoteTextColor = Color(0xFFF0EDE8)        // warm off-white
private val AuthorTextColor = Color(0xFF8FA3B1)       // muted blue-grey
private val UnlockTextColor = Color(0xFF4DB6AC)        // soft teal accent
private val CustomMessageColor = Color(0xFFFFD180)    // warm amber for user-set messages

/** How long each quote is displayed before fading to the next. */
internal const val QUOTE_ROTATION_MS = 30_000L

/** Cross-fade duration when transitioning between quotes (ms). */
private const val FADE_IN_MS = 700
private const val FADE_OUT_MS = 500

// ---------------------------------------------------------------------------
// Public composable
// ---------------------------------------------------------------------------

/**
 * Full-screen feed-replacement overlay UI.
 *
 * Shows either a [customMessage] (when non-null) or a rotating [quotes] list, with a subtle
 * cross-fade animation between quotes. A "Take a break" button is stubbed for Milestone 6.
 *
 * ## Touch behaviour
 * The overlay covers the feed area. The parent [com.feederadicator.overlay.OverlayWindow] sets
 * `FLAG_NOT_FOCUSABLE` so back-button and system-gesture navigation work through the window.
 *
 * @param quotes         Ordered list of [Quote]s to rotate through. Must be non-empty.
 * @param customMessage  If non-null, this message replaces quote rotation entirely.
 * @param blockTarget    The [BlockTarget] that triggered this overlay (shown in a debug chip in
 *                       debug builds; hidden in release).
 * @param onUnlockRequested  Called when the user taps "Take a break". Wired in Milestone 6.
 */
@Composable
fun OverlayScreen(
    quotes: List<Quote>,
    customMessage: String? = null,
    blockTarget: BlockTarget = BlockTarget.HOME_FEED,
    onUnlockRequested: () -> Unit = {},
) {
    require(quotes.isNotEmpty()) { "OverlayScreen requires at least one quote" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OverlayBackground)
            .systemBarsPadding(),
    ) {
        // ─── Center: Quote or custom message ───────────────────────────────
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (customMessage != null) {
                CustomMessageContent(message = customMessage)
            } else {
                RotatingQuoteContent(quotes = quotes)
            }
        }

        // ─── Bottom: Unlock affordance ─────────────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TextButton(onClick = onUnlockRequested) {
                Text(
                    text = "Take a break →",
                    color = UnlockTextColor,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                text = "Tap ← Back to navigate elsewhere",
                color = AuthorTextColor.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Internal composables
// ---------------------------------------------------------------------------

@Composable
private fun RotatingQuoteContent(quotes: List<Quote>) {
    var index by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(QUOTE_ROTATION_MS)
            index = (index + 1) % quotes.size
        }
    }

    AnimatedContent(
        targetState = index,
        transitionSpec = {
            fadeIn(animationSpec = tween(FADE_IN_MS)) togetherWith
                fadeOut(animationSpec = tween(FADE_OUT_MS))
        },
        label = "QuoteFade",
    ) { idx ->
        QuoteContent(quote = quotes[idx])
    }
}

@Composable
private fun QuoteContent(quote: Quote) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(max = 480.dp),
    ) {
        // Opening decorative mark
        Text(
            text = "\u201C",  // "
            color = UnlockTextColor.copy(alpha = 0.5f),
            fontSize = 64.sp,
            lineHeight = 48.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = quote.text,
            style = MaterialTheme.typography.headlineSmall.copy(
                color = QuoteTextColor,
                lineHeight = 36.sp,
            ),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "— ${quote.author}",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = AuthorTextColor,
                fontStyle = FontStyle.Italic,
            ),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CustomMessageContent(message: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(max = 480.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.headlineMedium.copy(
                color = CustomMessageColor,
                lineHeight = 40.sp,
            ),
            textAlign = TextAlign.Center,
        )
    }
}
