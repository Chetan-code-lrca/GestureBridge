package com.chetan.gesturebridge.navigation

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.chetan.gesturebridge.accessibility.AccessibilityServiceStatus

/**
 * Android entry point that binds [NavigationActionDispatcher] to
 * [AccessibilityServiceStatus] and guarantees `performGlobalAction()` executes on
 * the main thread regardless of caller thread (e.g., UI taps or future BLE callbacks).
 */
class AndroidNavigationActionController(
    context: Context,
    private val mainHandler: Handler = Handler(Looper.getMainLooper())
) {
    private val appContext = context.applicationContext

    private val dispatcher = NavigationActionDispatcher(
        serviceStateProvider = { AccessibilityServiceStatus.currentState(appContext) },
        executorHandleProvider = { AccessibilityServiceStatus.currentExecutorHandle() }
    )

    /**
     * Requests [action] and delivers the resulting [NavigationActionResult] on the main thread.
     */
    fun execute(
        action: NavigationAction,
        onResult: (NavigationActionResult) -> Unit
    ) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onResult(dispatcher.dispatch(action))
        } else {
            mainHandler.post {
                onResult(dispatcher.dispatch(action))
            }
        }
    }
}
