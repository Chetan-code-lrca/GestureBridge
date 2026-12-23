package com.chetan.gesturebridge.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.chetan.gesturebridge.navigation.GlobalActionExecutor
import com.chetan.gesturebridge.navigation.NavigationAction

/**
 * AccessibilityService for GestureBridge.
 *
 * Milestone 3 scope:
 * - Declares `canPerformGestures=true` and `canRetrieveWindowContent=false`.
 * - Implements [GlobalActionExecutor] and registers itself via a [java.lang.ref.WeakReference]
 *   and monotonic connection token in [AccessibilityServiceStatus].
 * - Clears its own connection token on unbind or destroy so stale instances cannot
 *   execute actions or overwrite newer connections.
 *
 * Gesture recognition and BLE integration are intentionally deferred to later milestones.
 */
class GestureBridgeAccessibilityService : AccessibilityService(), GlobalActionExecutor {

    private var connectionToken: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        connectionToken = AccessibilityServiceStatus.onServiceConnected(this)
    }

    override fun perform(action: NavigationAction): Boolean {
        return performGlobalAction(action.globalActionId)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Window content retrieval and event handling are intentionally disabled.
    }

    override fun onInterrupt() {
        // No active feedback or queued actions to interrupt.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        val token = connectionToken
        connectionToken = 0L
        AccessibilityServiceStatus.onServiceDisconnected(token)
    }
}
