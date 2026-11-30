package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/**
 * Restricts which nodes in the accessibility tree a [com.feederadicator.rules.model.Detector]
 * examines.
 */
@Serializable
enum class SelectorScope {
    /** Walk the entire tree and match against any node. */
    ANY_NODE,

    /** Only match against the root node of the window. */
    ROOT_NODE,

    /** Only match against the currently-focused node (if any). */
    FOCUSED_NODE,
}
