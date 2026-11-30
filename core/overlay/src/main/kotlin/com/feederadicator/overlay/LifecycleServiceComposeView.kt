package com.feederadicator.overlay

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.AbstractComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * An [AbstractComposeView] that owns its own [Lifecycle], [ViewModelStore], and
 * [SavedStateRegistry] so it can host Compose content inside a non-Activity context
 * (specifically, Android's [android.accessibilityservice.AccessibilityService]).
 *
 * ## Why this is necessary
 * Compose requires each View tree to have [ViewTreeLifecycleOwner],
 * [ViewTreeViewModelStoreOwner], and [ViewTreeSavedStateRegistryOwner] set, which are
 * normally provided by an [androidx.activity.ComponentActivity]. In a Service, there is
 * no Activity, so we fulfil all three contracts here.
 *
 * ## Lifecycle events
 * - `ON_CREATE` / `ON_START` / `ON_RESUME`: fired when this view is attached to the window.
 * - `ON_PAUSE` / `ON_STOP` / `ON_DESTROY`: fired when detached. The [ViewModelStore] is also
 *   cleared to prevent memory leaks.
 *
 * ## Usage
 * ```kotlin
 * val view = LifecycleServiceComposeView(serviceContext) { OverlayScreen(...) }
 * windowManager.addView(view, layoutParams)
 * // Later, to remove:
 * windowManager.removeView(view)  // triggers onDetachedFromWindow → lifecycle DESTROYED
 * ```
 *
 * @param context  The [android.accessibilityservice.AccessibilityService] context.
 * @param content  The top-level Composable to render inside this view.
 */
class LifecycleServiceComposeView(
    context: Context,
    private val content: @Composable () -> Unit,
) : AbstractComposeView(context),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    // ------- LifecycleOwner -------
    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    // ------- ViewModelStoreOwner -------
    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore get() = store

    // ------- SavedStateRegistryOwner -------
    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    init {
        // Restore saved state (null = fresh start, no Bundle to restore from)
        savedStateController.performRestore(null)

        // Wire ViewTree owners so Compose can discover them via CompositionLocal
        setViewTreeLifecycleOwner(this)
        setViewTreeViewModelStoreOwner(this)
        setViewTreeSavedStateRegistryOwner(this)
    }

    /** Provides the Compose content for [AbstractComposeView]. */
    @Composable
    override fun Content() = content()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDetachedFromWindow() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDetachedFromWindow()
    }
}
