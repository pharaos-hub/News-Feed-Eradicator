package com.feederadicator.overlay

import android.content.Context
import android.util.Log
import androidx.annotation.MainThread
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.overlay.ui.OverlayScreen
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-level manager for the feed-replacement overlay windows.
 *
 * Maintains a map of [OverlayWindow] instances keyed by Android package name, so that each
 * monitored app has its own overlay lifecycle.
 *
 * ## Service context requirement
 * [TYPE_ACCESSIBILITY_OVERLAY][android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY]
 * windows must be created within the context of the running
 * [android.accessibilityservice.AccessibilityService]. Call [onServiceConnected] when the
 * service connects and [onServiceDisconnected] when it unbinds to keep the context reference
 * valid. All active overlays are automatically hidden on disconnect.
 *
 * ## Thread safety
 * All public methods must be called on the **main thread**. The caller ([OverlayCoordinator])
 * ensures this via a `withContext(Dispatchers.Main)` switch in [FeedEradicatorService].
 *
 * @param quoteRepository  Source of bundled quotes to display.
 */
@Singleton
class OverlayManager @Inject constructor(
    private val quoteRepository: QuoteRepository,
) {

    /** The AccessibilityService context — valid only while the service is running. */
    private var serviceContext: Context? = null

    /** Active overlay windows, keyed by the monitored app's package name. */
    private val activeWindows = mutableMapOf<String, OverlayWindow>()

    /** Optional user-supplied custom message (replaces quote rotation when non-null). */
    var customMessage: String? = null  // TODO(Milestone 3): wire to DataStore preference

    // -------------------------------------------------------------------------
    // Service lifecycle callbacks
    // -------------------------------------------------------------------------

    /**
     * Called by [com.feederadicator.accessibility.OverlayCoordinator] when
     * [com.feederadicator.accessibility.FeedEradicatorService] connects.
     */
    @MainThread
    fun onServiceConnected(context: Context) {
        serviceContext = context
        Log.d(TAG, "Service connected — overlay manager ready")
    }

    /**
     * Called by [com.feederadicator.accessibility.OverlayCoordinator] when the service unbinds.
     * Hides all active overlays to avoid orphaned windows.
     */
    @MainThread
    fun onServiceDisconnected() {
        Log.d(TAG, "Service disconnected — hiding all overlays")
        hideAll()
        serviceContext = null
    }

    // -------------------------------------------------------------------------
    // Show / hide
    // -------------------------------------------------------------------------

    /**
     * Shows the feed-replacement overlay for [appPackage] if it is not already visible.
     *
     * @param appPackage  The Android package name of the app whose feed was detected.
     * @param target      The [BlockTarget] category that matched (for future per-target theming).
     */
    @MainThread
    fun showFeedOverlay(appPackage: String, target: BlockTarget) {
        if (activeWindows.containsKey(appPackage)) {
            Log.v(TAG, "Overlay already showing for $appPackage — skipping")
            return
        }
        val ctx = serviceContext ?: run {
            Log.w(TAG, "No service context — cannot show overlay for $appPackage")
            return
        }

        val quotes = quoteRepository.quotes
        val message = customMessage

        val window = OverlayWindow(ctx)
        window.show {
            OverlayScreen(
                quotes = quotes,
                customMessage = message,
                blockTarget = target,
                onUnlockRequested = {
                    // M6: start UnlockActivity from the accessibility service context.
                    // FLAG_ACTIVITY_NEW_TASK is required because there is no Activity back-stack.
                    val intent = android.content.Intent()
                        .setClassName(ctx.packageName, "com.feederadicator.unlock.UnlockActivity")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                    Log.d(TAG, "UnlockActivity started for $appPackage/$target")
                },
            )
        }
        activeWindows[appPackage] = window
        Log.i(TAG, "Overlay shown for $appPackage ($target)")
    }

    /**
     * Hides the overlay for [appPackage] (e.g. user navigated away from the feed).
     * No-op if no overlay is showing for that package.
     */
    @MainThread
    fun hideOverlay(appPackage: String) {
        val window = activeWindows.remove(appPackage) ?: return
        window.hide()
        Log.d(TAG, "Overlay hidden for $appPackage")
    }

    /**
     * Hides all active overlays (called on service interrupt or disconnect).
     */
    @MainThread
    fun hideAll() {
        activeWindows.values.forEach { it.hide() }
        activeWindows.clear()
        Log.d(TAG, "All overlays hidden")
    }

    /** Returns true if an overlay is currently showing for [appPackage]. */
    fun isShowingFor(appPackage: String): Boolean = activeWindows.containsKey(appPackage)

    companion object {
        private const val TAG = "OverlayManager"
    }
}
