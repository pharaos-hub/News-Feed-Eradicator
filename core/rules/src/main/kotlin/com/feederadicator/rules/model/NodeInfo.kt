package com.feederadicator.rules.model

/**
 * Platform-agnostic representation of a single node in an accessibility view tree.
 *
 * This abstraction keeps [com.feederadicator.rules.RuleEngine] free of Android SDK dependencies,
 * enabling pure-JVM unit testing.
 *
 * The [com.feederadicator.accessibility.NodeInfoConverter] in `:core:accessibility` converts
 * `AccessibilityNodeInfo` instances into this model at runtime.
 *
 * For tests, [com.feederadicator.rules.fixtures.FixtureParser] converts `uiautomator dump` XML
 * into this tree.
 */
data class NodeInfo(
    /** Fully-qualified Android resource ID, e.g. `"com.example.app:id/feed"`. Null if absent. */
    val viewIdResourceName: String?,

    /** Content description text (used by screen readers). Null if absent. */
    val contentDescription: String?,

    /** Visible text rendered inside this view. Null or empty if absent. */
    val text: String?,

    /** Java class name of the underlying View, e.g. `"android.widget.TextView"`. */
    val className: String?,

    /** The Android package name this node belongs to. */
    val packageName: String?,

    /** Child nodes in the view hierarchy. Empty for leaf nodes. */
    val children: List<NodeInfo> = emptyList(),
)
