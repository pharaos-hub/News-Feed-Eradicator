package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/**
 * Describes when a particular [BlockTarget] is active for an app.
 *
 * **Matching logic:**
 * - The target fires when ALL [detectors] match (AND).
 * - The target does NOT fire if ANY [exclusions] detector matches (OR — first exclusion wins).
 * - Multiple [BlockTargetRule] entries for the same [target] are evaluated with OR semantics
 *   (any matching rule triggers a block).
 */
@Serializable
data class BlockTargetRule(
    /** The category of content to block. */
    val target: BlockTarget,

    /**
     * All detectors must match for this rule to trigger.
     * An empty list always matches — use with caution (pair with exclusions).
     */
    val detectors: List<Detector>,

    /**
     * If any exclusion matches, this rule does NOT fire.
     * Exclusions always override positive detectors.
     */
    val exclusions: List<Detector> = emptyList(),
)
