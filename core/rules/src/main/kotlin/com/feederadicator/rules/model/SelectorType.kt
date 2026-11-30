package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/**
 * Specifies which attribute of an [com.feederadicator.rules.model.NodeInfo] node a
 * [com.feederadicator.rules.model.Detector] matches against.
 */
@Serializable
enum class SelectorType {
    /** The fully-qualified Android resource ID, e.g. `com.example.app:id/news_feed`. */
    VIEW_ID,

    /** The node's `contentDescription` field (typically set for accessibility). */
    CONTENT_DESC,

    /** The visible text rendered inside the node. */
    TEXT,

    /** The Java/Kotlin class name of the View, e.g. `androidx.recyclerview.widget.RecyclerView`. */
    CLASS_NAME,

    /**
     * Matches the Android package name reported in the accessibility event itself.
     * Use this as a coarse first-pass filter before checking node attributes.
     */
    PACKAGE_EVENT,
}
