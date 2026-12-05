package dev.vizyovoice.adapters.android

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Accessibility service: [GLOBAL_ACTION_LOCK_SCREEN], the one way for a non-system app to put the projector to
 * sleep, and the voice remote ([AccessibilityNavigation]: keys and clicks in the app in front). It ignores every
 * event. Enabled once by the user (or through `adb shell settings`).
 */
class SleepAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        connected = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        connected = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        private var connected: SleepAccessibilityService? = null

        val isConnected: Boolean get() = connected != null

        /** The connected service, for [AccessibilityNavigation]; null when it is not enabled. */
        internal val current: AccessibilityService? get() = connected

        /** Locks the screen; false when the service is not enabled. */
        fun lockScreen(): Boolean = connected?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false
    }
}
