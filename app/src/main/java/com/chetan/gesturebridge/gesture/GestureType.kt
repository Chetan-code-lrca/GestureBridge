package com.chetan.gesturebridge.gesture

import com.chetan.gesturebridge.navigation.NavigationAction

/**
 * Hardware-independent gestures supported by GestureBridge.
 */
enum class GestureType {
    SWIPE_LEFT,
    SWIPE_RIGHT,
    SWIPE_UP,
    DOUBLE_TAP
}

/**
 * Maps a recognized [GestureType] to the existing [NavigationAction].
 */
fun GestureType.toNavigationAction(): NavigationAction = when (this) {
    GestureType.SWIPE_LEFT -> NavigationAction.BACK
    GestureType.SWIPE_RIGHT -> NavigationAction.RECENTS
    GestureType.SWIPE_UP -> NavigationAction.HOME
    GestureType.DOUBLE_TAP -> NavigationAction.SCREENSHOT
}
