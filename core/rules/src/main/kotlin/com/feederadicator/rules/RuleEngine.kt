package com.feederadicator.rules

import com.feederadicator.rules.model.AppRule
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.Detector
import com.feederadicator.rules.model.DetectionResult
import com.feederadicator.rules.model.MatchMode
import com.feederadicator.rules.model.NodeInfo
import com.feederadicator.rules.model.SelectorScope
import com.feederadicator.rules.model.SelectorType

/**
 * Core feed-detection engine. Evaluates a list of [AppRule]s against a [NodeInfo] tree
 * produced from an Android `AccessibilityEvent`.
 *
 * This class is **pure Kotlin** with no Android SDK dependencies, enabling fast JVM unit tests
 * against saved `uiautomator dump` XML fixtures.
 *
 * Thread-safety: [classify] is read-only and safe to call from any thread.
 *
 * @param rules The list of [AppRule]s to evaluate. Typically loaded by [RuleLoader].
 * @param enabledTargets Only these [BlockTarget]s will ever produce a [DetectionResult.Match].
 *                       Defaults to all targets.
 */
class RuleEngine(
    private val rules: List<AppRule>,
    private val enabledTargets: Set<BlockTarget> = BlockTarget.entries.toSet(),
) {

    /**
     * Evaluates the current window state against all loaded rules.
     *
     * @param packageName The package name reported by the `AccessibilityEvent`.
     * @param rootNode    The root [NodeInfo] of the window's view hierarchy.
     * @return [DetectionResult.Match] if any rule fires; [DetectionResult.NoMatch] otherwise.
     */
    fun classify(packageName: String, rootNode: NodeInfo): DetectionResult {
        val rule = rules.firstOrNull { it.appPackage == packageName && it.enabled }
            ?: return DetectionResult.NoMatch

        // Flatten the tree once; shared across all detector evaluations.
        val allNodes = flattenTree(rootNode)

        for (blockTargetRule in rule.blockTargets) {
            // BlockTarget.ALL is a schema sentinel (catch-all); it always fires regardless of the
            // enabledTargets filter. Granular targets respect the user's per-app preference.
            if (blockTargetRule.target != BlockTarget.ALL && blockTargetRule.target !in enabledTargets) continue

            // Evaluate positive detectors (AND — all must match)
            val allDetectorsMatch = blockTargetRule.detectors.all { detector ->
                matchesDetector(detector, rootNode, allNodes)
            }
            if (!allDetectorsMatch) continue

            // Evaluate exclusions (OR — first match skips this rule)
            val anyExclusionMatches = blockTargetRule.exclusions.any { exclusion ->
                matchesDetector(exclusion, rootNode, allNodes)
            }
            if (anyExclusionMatches) continue

            return DetectionResult.Match(
                appPackage = packageName,
                target = blockTargetRule.target,
                matchedRule = "${rule.appId}/${blockTargetRule.target}",
            )
        }

        return DetectionResult.NoMatch
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private fun matchesDetector(
        detector: Detector,
        rootNode: NodeInfo,
        allNodes: List<NodeInfo>,
    ): Boolean {
        val candidates = when (detector.scope) {
            SelectorScope.ANY_NODE -> allNodes
            SelectorScope.ROOT_NODE -> listOf(rootNode)
            SelectorScope.FOCUSED_NODE -> allNodes.filter { it.contentDescription != null }
        }
        return candidates.any { node -> nodeMatchesDetector(node, detector) }
    }

    private fun nodeMatchesDetector(node: NodeInfo, detector: Detector): Boolean {
        val attribute = when (detector.type) {
            SelectorType.VIEW_ID -> node.viewIdResourceName
            SelectorType.CONTENT_DESC -> node.contentDescription
            SelectorType.TEXT -> node.text
            SelectorType.CLASS_NAME -> node.className
            SelectorType.PACKAGE_EVENT -> node.packageName
        } ?: return false

        return when (detector.matchMode) {
            MatchMode.EXACT -> attribute == detector.value
            MatchMode.CONTAINS -> attribute.contains(detector.value)
            MatchMode.REGEX -> Regex(detector.value).containsMatchIn(attribute)
        }
    }

    /** Depth-first traversal; includes [root] itself. */
    private fun flattenTree(root: NodeInfo): List<NodeInfo> {
        val result = mutableListOf<NodeInfo>()
        val stack = ArrayDeque<NodeInfo>()
        stack.addLast(root)
        while (stack.isNotEmpty()) {
            val node = stack.removeLast()
            result.add(node)
            node.children.forEach { stack.addLast(it) }
        }
        return result
    }
}
