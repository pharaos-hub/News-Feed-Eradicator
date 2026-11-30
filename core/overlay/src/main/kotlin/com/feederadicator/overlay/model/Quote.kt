package com.feederadicator.overlay.model

/**
 * A motivational quote shown on the feed-replacement overlay screen.
 *
 * @param text   The body of the quote. Must be non-blank.
 * @param author Attribution string (name or source). Must be non-blank.
 */
data class Quote(
    val text: String,
    val author: String,
)
