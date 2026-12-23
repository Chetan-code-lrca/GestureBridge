package com.chetan.gesturebridge.navigation

/**
 * Outcome of requesting a [NavigationAction].
 *
 * Note: [Accepted] indicates that Android's `performGlobalAction()` returned `true`
 * (the system accepted the request). It does not guarantee every downstream visual
 * or OEM-specific effect.
 */
sealed interface NavigationActionResult {
    val action: NavigationAction

    data class Accepted(override val action: NavigationAction) : NavigationActionResult

    data class ServiceDisabled(override val action: NavigationAction) : NavigationActionResult

    data class ServiceNotConnected(override val action: NavigationAction) : NavigationActionResult

    data class ServiceUnavailable(override val action: NavigationAction) : NavigationActionResult

    data class ServiceDisconnected(override val action: NavigationAction) : NavigationActionResult

    data class Rejected(override val action: NavigationAction) : NavigationActionResult

    data class Debounced(override val action: NavigationAction) : NavigationActionResult

    data class Error(
        override val action: NavigationAction,
        val cause: Throwable? = null
    ) : NavigationActionResult
}
