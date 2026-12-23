package com.chetan.gesturebridge.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Foundation AccessibilityService for GestureBridge.
 *
 * Milestone 2 scope:
 * - Declares `canPerformGestures=true` and `canRetrieveWindowContent=false`.
 * - Tracks live service connection lifecycle via [AccessibilityServiceStatus]
 *   without storing any static reference to this service instance.
 *
 * Global navigation actions, gesture dispatch, and BLE integration are
 * intentionally deferred to later milestones.
 */
class GestureBridgeAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityServiceStatus.onServiceConnected()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Window content retrieval and event handling are intentionally disabled in Milestone 2.
    }

    override fun onInterrupt() {
        // No active feedback or queued actions to interrupt in Milestone 2.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        AccessibilityServiceStatus.onServiceDisconnected()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AccessibilityServiceStatus.onServiceDisconnected()
        super.onDestroy()
    }
}
