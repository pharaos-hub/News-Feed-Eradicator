package com.feederadicator.accessibility

import android.view.accessibility.AccessibilityNodeInfo
import com.feederadicator.rules.model.NodeInfo

/**
 * Converts Android's [AccessibilityNodeInfo] tree (which is an opaque system object) into
 * the platform-agnostic [NodeInfo] tree consumed by [com.feederadicator.rules.RuleEngine].
 *
 * **Important**: [AccessibilityNodeInfo] objects must be recycled after use on API < 33.
 * This converter performs a full deep copy so the caller can safely recycle the source tree
 * immediately after calling [convert].
 *
 * Nodes with `isVisibleToUser == false` are excluded to avoid matching hidden/offscreen views
 * that would cause false positives.
 */
object NodeInfoConverter {

    /**
     * Converts [source] and its entire subtree into a [NodeInfo] tree.
     *
     * @param source The root [AccessibilityNodeInfo] to convert. Must not be null.
     * @return The converted [NodeInfo] root.
     */
    fun convert(source: AccessibilityNodeInfo): NodeInfo {
        val children = (0 until source.childCount).mapNotNull { i ->
            source.getChild(i)?.let { child ->
                if (child.isVisibleToUser) convert(child) else null
            }
        }

        return NodeInfo(
            viewIdResourceName = source.viewIdResourceName?.takeIf { it.isNotBlank() },
            contentDescription = source.contentDescription?.toString()?.takeIf { it.isNotBlank() },
            text = source.text?.toString()?.takeIf { it.isNotBlank() },
            className = source.className?.toString()?.takeIf { it.isNotBlank() },
            packageName = source.packageName?.toString()?.takeIf { it.isNotBlank() },
            children = children,
        )
    }
}
