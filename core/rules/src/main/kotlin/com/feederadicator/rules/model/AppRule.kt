package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/**
 * Top-level rule definition for a single social app.
 *
 * Rule files are stored as JSON in `app/src/main/assets/rules/<appId>.json`.
 * The schema is defined in `docs/rule-schema.json`.
 */
@Serializable
data class AppRule(
    /** Unique rule identifier, e.g. `"facebook"`. Used as a filename key. */
    val appId: String,

    /** Android package name, e.g. `"com.facebook.katana"`. */
    val appPackage: String,

    /** Incremented when selectors change. Used for remote rule update comparisons. */
    val version: Int,

    /** Whether this rule is globally enabled. Defaults to true. */
    val enabled: Boolean = true,

    /** Ordered list of block-target rules evaluated by [com.feederadicator.rules.RuleEngine]. */
    val blockTargets: List<BlockTargetRule>,
)
