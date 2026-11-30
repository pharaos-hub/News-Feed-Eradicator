package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/** Controls how a [com.feederadicator.rules.model.Detector] compares its [Detector.value]
 * against a node attribute string. */
@Serializable
enum class MatchMode {
    /** The full attribute value must equal [Detector.value] (case-sensitive). */
    EXACT,

    /** The attribute value must contain [Detector.value] as a substring (case-sensitive). */
    CONTAINS,

    /** [Detector.value] is treated as a regular expression; `Regex.containsMatchIn` is used. */
    REGEX,
}
