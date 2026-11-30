package com.feederadicator.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.feederadicator.data.repository.RuleRepository
import com.feederadicator.rules.RuleEngine
import com.feederadicator.rules.model.DetectionResult
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Core Android [AccessibilityService] that detects social media feed screens and
 * drives the overlay lifecycle via [OverlayCoordinator].
 *
 * ## Rule updates
 * Collects [RuleRepository.enabledRules] as a [kotlinx.coroutines.flow.Flow] so the engine
 * is rebuilt automatically whenever the user toggles a per-app switch or the global switch.
 *
 * ## Event debouncing
 * Events for the same package are debounced at [DEBOUNCE_MS] to reduce CPU load on
 * scroll-heavy screens.
 *
 * ## Thread safety
 * [currentEngine] is written from the main-thread collector and read from the Default
 * dispatcher worker — marked [@Volatile] for safe cross-thread visibility.
 */
@AndroidEntryPoint
class FeedEradicatorService : AccessibilityService() {

    @Inject lateinit var ruleRepository: RuleRepository
    @Inject lateinit var overlayCoordinator: OverlayCoordinator

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Volatile private var currentEngine: RuleEngine = RuleEngine(emptyList())

    /** Debounce tracker — last processed event timestamp per package. */
    private val lastEventTime = mutableMapOf<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "FeedEradicatorService connected")

        serviceInfo = serviceInfo.apply {
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = DEBOUNCE_MS
        }

        // Rebuild RuleEngine whenever preferences change (app toggles, global switch)
        serviceScope.launch {
            ruleRepository.enabledRules.collect { rules ->
                currentEngine = RuleEngine(rules)
                Log.d(TAG, "RuleEngine rebuilt — ${rules.size} active rule(s): " +
                    rules.joinToString { it.appId })
            }
        }

        overlayCoordinator.onServiceConnected(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val packageName = event.packageName?.toString() ?: return

        // Debounce
        val now = System.currentTimeMillis()
        if (now - (lastEventTime[packageName] ?: 0L) < DEBOUNCE_MS) return
        lastEventTime[packageName] = now

        val rootNode = rootInActiveWindow ?: return
        val engine = currentEngine

        serviceScope.launch(Dispatchers.Default) {
            val nodeTree = NodeInfoConverter.convert(rootNode)
            val result = engine.classify(packageName, nodeTree)

            withContext(Dispatchers.Main) {
                when (result) {
                    is DetectionResult.Match -> {
                        Log.d(TAG, "Feed detected: ${result.matchedRule}")
                        overlayCoordinator.showOverlay(result)
                    }
                    DetectionResult.NoMatch -> {
                        overlayCoordinator.hideOverlay(packageName)
                    }
                }
            }
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "FeedEradicatorService interrupted")
        overlayCoordinator.hideAllOverlays()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.i(TAG, "FeedEradicatorService unbound")
        overlayCoordinator.onServiceDisconnected()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "FeedEradicatorService"
        const val DEBOUNCE_MS = 150L
    }
}
