package com.feederadicator.data.util

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Checks Android system permission states required by Feed Eradicator.
 *
 * Wraps Android's [AccessibilityManager] and [Settings] APIs with a testability-friendly
 * interface that can be overridden in unit tests.
 */
@Singleton
class PermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Returns `true` if [com.feederadicator.accessibility.FeedEradicatorService] is currently
     * listed as an enabled accessibility service.
     */
    fun isAccessibilityServiceEnabled(): Boolean {
        val am = context.getSystemService(AccessibilityManager::class.java)
        return am.getEnabledAccessibilityServiceList(
            android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        ).any { it.id.contains("FeedEradicatorService", ignoreCase = true) }
    }

    /**
     * Returns `true` if the app has been granted the "display over other apps" permission.
     *
     * Note: this permission is NOT required for [android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY]
     * windows, but is shown in onboarding to inform users and satisfy Play Store reviewers.
     */
    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    /**
     * A [Flow] that emits `true`/`false` whenever the accessibility service enabled state
     * changes. Uses a [android.database.ContentObserver] on the relevant Settings key so
     * the UI updates immediately after the user returns from System Settings.
     */
    fun accessibilityEnabledFlow(): Flow<Boolean> = callbackFlow {
        val observer = object : android.database.ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(isAccessibilityServiceEnabled())
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            /* notifyForDescendants = */ false,
            observer,
        )
        // Emit the current state immediately
        trySend(isAccessibilityServiceEnabled())
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()
}
