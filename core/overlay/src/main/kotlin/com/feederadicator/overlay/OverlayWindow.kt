package com.feederadicator.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.util.Log
import android.view.WindowManager
import androidx.compose.runtime.Composable

/**
 * Low-level wrapper around [WindowManager] that shows and hides a single
 * [LifecycleServiceComposeView] overlay window.
 *
 * Each active app-package gets its own [OverlayWindow] instance, managed by [OverlayManager].
 *
 * ## Window type
 * Uses [WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY] — the only overlay type that
 * works within an [android.accessibilityservice.AccessibilityService] without
 * `SYSTEM_ALERT_WINDOW` permission. Granted implicitly when the service is enabled with
 * `canRetrieveWindowContent="true"`.
 *
 * ## Touch handling
 * [WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE] is set so:
 * - Key events (back, volume) pass through to the underlying app.
 * - System gesture navigation regions remain active.
 * The overlay still receives touch events within its own bounds (so quote-screen buttons work).
 *
 * ## Must be called on main thread.
 *
 * @param context  Service context (e.g. the [android.accessibilityservice.AccessibilityService]).
 */
class OverlayWindow(private val context: Context) {

    private val windowManager: WindowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var view: LifecycleServiceComposeView? = null

    /** True while the window is currently added to the [WindowManager]. */
    var isShowing: Boolean = false
        private set

    /**
     * Adds the overlay window and renders [content] inside it.
     * No-op if already showing.
     *
     * @param content The root Composable for the overlay UI.
     */
    fun show(content: @Composable () -> Unit) {
        if (isShowing) return
        try {
            val composeView = LifecycleServiceComposeView(context, content)
            windowManager.addView(composeView, buildLayoutParams())
            view = composeView
            isShowing = true
            Log.d(TAG, "Overlay window shown")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show overlay window: ${e.message}", e)
        }
    }

    /**
     * Removes the overlay window and destroys the Compose composition.
     * No-op if not currently showing.
     */
    fun hide() {
        val v = view ?: return
        try {
            windowManager.removeView(v)
            Log.d(TAG, "Overlay window hidden")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to hide overlay window: ${e.message}", e)
        } finally {
            view = null
            isShowing = false
        }
    }

    // -------------------------------------------------------------------------
    // Internal
    // -------------------------------------------------------------------------

    private fun buildLayoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    )

    companion object {
        private const val TAG = "OverlayWindow"
    }
}
