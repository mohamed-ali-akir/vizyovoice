package dev.vizyovoice.adapters.android

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Accessibility service used only for [GLOBAL_ACTION_LOCK_SCREEN]: the one way for a non-system app to put
 * the projector to sleep. It listens to no event. Enabled once by the user (or through `adb shell settings`).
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

        /** Locks the screen; false when the service is not enabled. */
        fun lockScreen(): Boolean = connected?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false
    }
}
