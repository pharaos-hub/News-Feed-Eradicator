package com.feederadicator.accessibility

import android.accessibilityservice.AccessibilityService
import com.feederadicator.data.db.BlockEventRecorder
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.overlay.OverlayManager
import com.feederadicator.rules.model.DetectionResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridges [FeedEradicatorService] (detection) with [OverlayManager] (display) and
 * [BlockEventRecorder] (stats recording, M8).
 *
 * Also observes [AppPreferencesStore.customMessage] and pushes it into
 * [OverlayManager.customMessage] whenever it changes, so overlays immediately reflect
 * a user-edited message without restarting the service.
 */
@Singleton
class OverlayCoordinator @Inject constructor(
    private val overlayManager: OverlayManager,
    private val appPreferences: AppPreferencesStore,
    private val blockEventRecorder: BlockEventRecorder,
) {

    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var prefJob: Job? = null

    fun onServiceConnected(service: AccessibilityService) {
        overlayManager.onServiceConnected(service)
        // Start observing the custom message preference
        prefJob?.cancel()
        prefJob = coordinatorScope.launch {
            appPreferences.customMessage.collect { msg ->
                overlayManager.customMessage = msg
            }
        }
    }

    fun onServiceDisconnected() {
        prefJob?.cancel()
        prefJob = null
        overlayManager.onServiceDisconnected()
        // End any open block session when the accessibility service stops
        coordinatorScope.launch { blockEventRecorder.endBlock() }
    }

    /**
     * Called when a feed match is detected. Shows the overlay and records the block start.
     */
    fun showOverlay(match: DetectionResult.Match) {
        overlayManager.showFeedOverlay(match.appPackage, match.target)
        coordinatorScope.launch {
            blockEventRecorder.startBlock(match.appPackage, match.target.name)
        }
    }

    /**
     * Called when the user navigates away from a blocked app. Hides the overlay and
     * closes the open block session.
     */
    fun hideOverlay(packageName: String) {
        overlayManager.hideOverlay(packageName)
        coordinatorScope.launch { blockEventRecorder.endBlock() }
    }

    fun hideAllOverlays() {
        overlayManager.hideAll()
        coordinatorScope.launch { blockEventRecorder.endBlock() }
    }
}
