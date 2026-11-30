package com.feederadicator.rules.model

/**
 * The result produced by [com.feederadicator.rules.RuleEngine.classify].
 */
sealed class DetectionResult {
    /** No rule matched — do not show the overlay. */
    data object NoMatch : DetectionResult()

    /**
     * A rule matched for the given [appPackage] and [target].
     *
     * @param appPackage  The Android package of the matched app.
     * @param target      Which [BlockTarget] was detected.
     * @param matchedRule Human-readable description for logging/debugging.
     */
    data class Match(
        val appPackage: String,
        val target: BlockTarget,
        val matchedRule: String,
    ) : DetectionResult()
}
