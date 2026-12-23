package com.chetan.gesturebridge.navigation

import android.accessibilityservice.AccessibilityService

/**
 * Supported system navigation actions that GestureBridge can request through
 * Android's [AccessibilityService.performGlobalAction] API.
 *
 * API level compatibility (project `minSdk = 29`):
 * - [BACK] (`GLOBAL_ACTION_BACK`): API 16+
 * - [HOME] (`GLOBAL_ACTION_HOME`): API 16+
 * - [RECENTS] (`GLOBAL_ACTION_RECENTS`): API 16+
 * - [SCREENSHOT] (`GLOBAL_ACTION_TAKE_SCREENSHOT`): API 28+
 */
enum class NavigationAction(val globalActionId: Int) {
    BACK(AccessibilityService.GLOBAL_ACTION_BACK),
    HOME(AccessibilityService.GLOBAL_ACTION_HOME),
    RECENTS(AccessibilityService.GLOBAL_ACTION_RECENTS),
    SCREENSHOT(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
}
