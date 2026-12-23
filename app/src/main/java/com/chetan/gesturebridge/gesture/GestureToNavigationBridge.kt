package com.chetan.gesturebridge.gesture

import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionDispatcher
import com.chetan.gesturebridge.navigation.NavigationActionResult

/**
 * Outcome of routing a [GestureRecognitionResult] to [NavigationActionDispatcher].
 */
sealed interface GestureDispatchOutcome {
    data class Dispatched(
        val gesture: GestureType,
        val action: NavigationAction,
        val actionResult: NavigationActionResult
    ) : GestureDispatchOutcome

    data class NotDispatched(
        val recognitionResult: GestureRecognitionResult
    ) : GestureDispatchOutcome
}

/**
 * Bridges hardware-independent gesture recognition to the existing
 * [NavigationActionDispatcher] without duplicating global-action execution logic.
 */
class GestureToNavigationBridge(
    private val navigationDispatcher: NavigationActionDispatcher,
    private val positionRecognizer: PositionGestureRecognizer? = null,
    private val electrodeRecognizer: ElectrodeGestureRecognizer? = null
) {
    fun onPositionEvent(event: PositionInputEvent): GestureDispatchOutcome {
        val recognizer = positionRecognizer ?: return GestureDispatchOutcome.NotDispatched(
            GestureRecognitionResult.Unsupported(
                reason = "No PositionGestureRecognizer is configured.",
                timestampMs = event.timestampMs
            )
        )
        return handleRecognition(recognizer.process(event))
    }

    fun onElectrodeEvent(event: ElectrodeInputEvent): GestureDispatchOutcome {
        val recognizer = electrodeRecognizer ?: return GestureDispatchOutcome.NotDispatched(
            GestureRecognitionResult.Unsupported(
                reason = "No ElectrodeGestureRecognizer is configured.",
                timestampMs = event.timestampMs
            )
        )
        return handleRecognition(recognizer.process(event))
    }

    fun handleRecognition(result: GestureRecognitionResult): GestureDispatchOutcome {
        return when (result) {
            is GestureRecognitionResult.Recognized -> {
                val action = result.gesture.toNavigationAction()
                val actionResult = navigationDispatcher.dispatch(action)
                GestureDispatchOutcome.Dispatched(
                    gesture = result.gesture,
                    action = action,
                    actionResult = actionResult
                )
            }

            GestureRecognitionResult.None,
            is GestureRecognitionResult.Rejected,
            is GestureRecognitionResult.Unsupported -> GestureDispatchOutcome.NotDispatched(result)
        }
    }
}
