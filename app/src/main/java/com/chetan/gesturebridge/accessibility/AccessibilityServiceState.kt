package com.chetan.gesturebridge.accessibility

/**
 * Distinct availability states for GestureBridge's AccessibilityService.
 *
 * A service is only considered [CONNECTED_READY] when it is both enabled in
 * Android secure settings and actively bound via [GestureBridgeAccessibilityService.onServiceConnected].
 */
enum class AccessibilityServiceState {
    DISABLED,
    ENABLED_NOT_CONNECTED,
    CONNECTED_READY,
    UNAVAILABLE
}

/**
 * Resolves the combined service state from secure settings and the live connection flag.
 *
 * Returns [AccessibilityServiceState.UNAVAILABLE] if secure settings could not be read,
 * and never reports [AccessibilityServiceState.CONNECTED_READY] solely from settings.
 */
fun resolveAccessibilityServiceState(
    isEnabledInSettings: Boolean?,
    isServiceConnected: Boolean
): AccessibilityServiceState = when {
    isEnabledInSettings == null -> AccessibilityServiceState.UNAVAILABLE
    !isEnabledInSettings -> AccessibilityServiceState.DISABLED
    isServiceConnected -> AccessibilityServiceState.CONNECTED_READY
    else -> AccessibilityServiceState.ENABLED_NOT_CONNECTED
}

/**
 * Checks whether [targetPackage]/[targetClass] is listed in the colon-separated
 * value of `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES`.
 *
 * Handles both full (`pkg/pkg.Class`) and shortened (`pkg/.Class`) component notations.
 */
fun isComponentListedInEnabledServices(
    enabledServicesValue: String?,
    targetPackage: String,
    targetClass: String
): Boolean {
    if (enabledServicesValue.isNullOrBlank()) return false

    return enabledServicesValue
        .split(':')
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .any { entry ->
            val parts = entry.split('/')
            if (parts.size != 2) return@any false

            val entryPackage = parts[0]
            val rawClass = parts[1]
            if (entryPackage != targetPackage || rawClass.isEmpty()) return@any false

            val resolvedClass = if (rawClass.startsWith(".")) {
                entryPackage + rawClass
            } else {
                rawClass
            }
            resolvedClass == targetClass
        }
}
