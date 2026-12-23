package com.chetan.gesturebridge.navigation

/**
 * Executes a [NavigationAction] against an active Android accessibility service.
 *
 * Kept as a minimal functional interface so tests and future handlers (such as BLE)
 * do not depend directly on [android.accessibilityservice.AccessibilityService].
 */
fun interface GlobalActionExecutor {
    /**
     * Dispatches [action]. Returns `true` if Android accepted the request, `false` otherwise.
     */
    fun perform(action: NavigationAction): Boolean
}

/**
 * Snapshot representing a connected [GlobalActionExecutor] bound to a specific
 * service connection token so callers can detect disconnection or stale instances.
 */
class ConnectedExecutorHandle(
    val token: Long,
    val executor: GlobalActionExecutor,
    private val activeCheck: (Long) -> Boolean
) {
    fun isStillActive(): Boolean = activeCheck(token)
}
