package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/**
 * A single selector criterion evaluated against one or more nodes in the accessibility tree.
 *
 * All [Detector]s within a [BlockTargetRule.detectors] list must match simultaneously
 * (AND semantics). Use multiple [BlockTargetRule] entries for OR semantics.
 */
@Serializable
data class Detector(
    /** Which attribute to inspect. */
    val type: SelectorType,

    /** The value to compare/match. For [MatchMode.REGEX] this is a Kotlin regex pattern. */
    val value: String,

    /** How to compare [value] against the node attribute. Defaults to [MatchMode.EXACT]. */
    val matchMode: MatchMode = MatchMode.EXACT,

    /** Which nodes in the tree to search. Defaults to [SelectorScope.ANY_NODE]. */
    val scope: SelectorScope = SelectorScope.ANY_NODE,
)
