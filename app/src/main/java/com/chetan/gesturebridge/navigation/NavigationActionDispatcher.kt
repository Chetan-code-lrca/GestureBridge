package com.chetan.gesturebridge.navigation

import com.chetan.gesturebridge.accessibility.AccessibilityServiceState

/**
 * Coordinates safe execution of [NavigationAction] requests.
 *
 * Responsibilities:
 * - Verifies [AccessibilityServiceState.CONNECTED_READY] before dispatch.
 * - Guards against rapid repeated taps/commands via a cooldown window.
 * - Checks for live, non-stale service connection immediately before dispatch.
 * - Translates rejection, disconnection, and unexpected exceptions into typed
 *   [NavigationActionResult] values without crashing callers.
 *
 * Reusable by both the dashboard UI and future BLE command handlers.
 */
class NavigationActionDispatcher(
    private val serviceStateProvider: () -> AccessibilityServiceState,
    private val executorHandleProvider: () -> ConnectedExecutorHandle?,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS
) {
    private val dispatchLock = Any()
    private var lastDispatchMillis: Long? = null
    private var inFlight: Boolean = false

    fun dispatch(action: NavigationAction): NavigationActionResult {
        when (serviceStateProvider()) {
            AccessibilityServiceState.DISABLED -> return NavigationActionResult.ServiceDisabled(action)
            AccessibilityServiceState.ENABLED_NOT_CONNECTED -> return NavigationActionResult.ServiceNotConnected(action)
            AccessibilityServiceState.UNAVAILABLE -> return NavigationActionResult.ServiceUnavailable(action)
            AccessibilityServiceState.CONNECTED_READY -> Unit
        }

        val now = clockMillis()
        synchronized(dispatchLock) {
            val previous = lastDispatchMillis
            if (inFlight || (previous != null && now >= previous && (now - previous) < minIntervalMs)) {
                return NavigationActionResult.Debounced(action)
            }
            inFlight = true
            lastDispatchMillis = now
        }

        try {
            val handle = executorHandleProvider()
                ?: return NavigationActionResult.ServiceDisconnected(action)

            if (!handle.isStillActive()) {
                return NavigationActionResult.ServiceDisconnected(action)
            }

            return try {
                val accepted = handle.executor.perform(action)
                if (accepted) {
                    NavigationActionResult.Accepted(action)
                } else {
                    NavigationActionResult.Rejected(action)
                }
            } catch (throwable: Throwable) {
                if (!handle.isStillActive()) {
                    NavigationActionResult.ServiceDisconnected(action)
                } else {
                    NavigationActionResult.Error(action, throwable)
                }
            }
        } finally {
            synchronized(dispatchLock) {
                inFlight = false
            }
        }
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_MS: Long = 350L
    }
}
