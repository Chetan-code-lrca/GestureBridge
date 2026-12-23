package com.chetan.gesturebridge.studio

import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.gesture.ContactState
import com.chetan.gesturebridge.gesture.GestureRecognitionResult
import com.chetan.gesturebridge.gesture.GestureSimulator
import com.chetan.gesturebridge.gesture.GestureToNavigationBridge
import com.chetan.gesturebridge.gesture.GestureType
import com.chetan.gesturebridge.navigation.ConnectedExecutorHandle
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionDispatcher
import com.chetan.gesturebridge.navigation.NavigationActionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualSensorStudioControllerTest {

    @Test
    fun normalizeCoordinate_clampsAndHandlesInvalidInputs() {
        assertEquals(0.5f, VirtualSensorStudioController.normalizeCoordinate(500f, 1000f), 0.0001f)
        assertEquals(0f, VirtualSensorStudioController.normalizeCoordinate(-50f, 1000f), 0.0001f)
        assertEquals(1f, VirtualSensorStudioController.normalizeCoordinate(1500f, 1000f), 0.0001f)
        assertEquals(0f, VirtualSensorStudioController.normalizeCoordinate(100f, 0f), 0.0001f)
        assertEquals(0f, VirtualSensorStudioController.normalizeCoordinate(Float.NaN, 1000f), 0.0001f)
        assertEquals(0f, VirtualSensorStudioController.normalizeCoordinate(100f, Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun touchEvents_normalizeCoordinatesAndMaintainMonotonicTimestamps() {
        var now = 100L
        val controller = VirtualSensorStudioController(clockMs = { now })

        controller.onTouchEvent(rawX = 800f, rawY = 500f, widthPx = 1000f, heightPx = 1000f, ContactState.DOWN)
        now = 50L // Clock moves backwards — controller must stay monotonic.
        controller.onTouchEvent(rawX = 500f, rawY = 500f, widthPx = 1000f, heightPx = 1000f, ContactState.MOVE)
        now = 250L
        controller.onTouchEvent(rawX = 200f, rawY = 500f, widthPx = 1000f, heightPx = 1000f, ContactState.UP)

        val state = controller.state.value
        assertEquals(0.2f, state.lastX!!, 0.0001f)
        assertEquals(0.5f, state.lastY!!, 0.0001f)
        assertEquals(ContactState.UP, state.contactState)
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_LEFT, 250L, com.chetan.gesturebridge.gesture.GestureSource.POSITION),
            state.lastResult
        )
        assertEquals(NavigationAction.BACK, state.lastMappedAction)
        // Newest-first timestamps must be non-increasing.
        val timestamps = state.eventHistory.map { it.timestampMs }
        assertTrue(timestamps.zipWithNext().all { (newer, older) -> newer >= older })
    }

    @Test
    fun cancelAndReset_clearActiveStateMetricsAndHistory() {
        var now = 0L
        val controller = VirtualSensorStudioController(clockMs = { now })

        controller.onTouchEvent(200f, 500f, 1000f, 1000f, ContactState.DOWN)
        now = 100L
        controller.onCancelTouchStroke()
        assertTrue(controller.state.value.strokePreviewPoints.isEmpty())
        assertEquals(ContactState.CANCEL, controller.state.value.contactState)

        controller.runSyntheticPositionSequence(GestureSimulator.swipeRight())
        assertTrue(controller.state.value.metrics.totalInputEvents > 0)
        assertTrue(controller.state.value.eventHistory.isNotEmpty())

        controller.clearAndReset()
        val cleared = controller.state.value
        assertNull(cleared.lastX)
        assertNull(cleared.lastY)
        assertNull(cleared.contactState)
        assertNull(cleared.lastResult)
        assertNull(cleared.lastMappedAction)
        assertNull(cleared.lastDispatchResult)
        assertTrue(cleared.strokePreviewPoints.isEmpty())
        assertTrue(cleared.activeElectrodeIds.isEmpty())
        assertEquals(0, cleared.metrics.totalInputEvents)
        assertTrue(cleared.eventHistory.isEmpty())
    }

    @Test
    fun electrodePanel_activatesReleasesAndHonorsPresetLimitations() {
        var now = 0L
        val controller = VirtualSensorStudioController(clockMs = { now })

        // Default DUAL_AXIS_5 supports swipe right via pads 0 -> 1.
        controller.onElectrodeActivated(0)
        assertEquals(setOf(0), controller.state.value.activeElectrodeIds)
        now = 40L
        controller.onElectrodeReleased(0)
        assertTrue(controller.state.value.activeElectrodeIds.isEmpty())
        now = 60L
        controller.onElectrodeActivated(1)
        now = 100L
        controller.onElectrodeReleased(1)

        val rec = controller.state.value.lastResult
        assertTrue(rec is GestureRecognitionResult.Recognized)
        assertEquals(GestureType.SWIPE_RIGHT, (rec as GestureRecognitionResult.Recognized).gesture)

        // Switching to EMPTY preset reports Unsupported.
        controller.onSelectElectrodePreset(ElectrodePreset.EMPTY)
        now = 600L
        controller.onElectrodeActivated(0)
        assertTrue(controller.state.value.lastResult is GestureRecognitionResult.Unsupported)
        assertEquals(1, controller.state.value.metrics.unsupportedCount)
    }

    @Test
    fun simulationMode_isDefaultAndNeverDispatchesNavigation() {
        var dispatched = 0
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = {
                ConnectedExecutorHandle(
                    token = 1L,
                    executor = {
                        dispatched++
                        true
                    },
                    activeCheck = { true }
                )
            }
        )
        val controller = VirtualSensorStudioController(
            liveBridge = GestureToNavigationBridge(dispatcher)
        )

        assertEquals(StudioMode.SIMULATION, controller.state.value.mode)
        controller.runSyntheticPositionSequence(GestureSimulator.swipeUp())

        assertEquals(0, dispatched)
        assertEquals(NavigationAction.HOME, controller.state.value.lastMappedAction)
        assertNull(controller.state.value.lastDispatchResult)
    }

    @Test
    fun liveMode_requiresExplicitConfirmationAndDispatchesThroughBridge() {
        val dispatchedActions = mutableListOf<NavigationAction>()
        var serviceState = AccessibilityServiceState.CONNECTED_READY
        var now = 0L
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { serviceState },
            executorHandleProvider = {
                ConnectedExecutorHandle(
                    token = 1L,
                    executor = { action ->
                        dispatchedActions += action
                        true
                    },
                    activeCheck = { true }
                )
            },
            clockMillis = { now }
        )
        val controller = VirtualSensorStudioController(
            liveBridge = GestureToNavigationBridge(dispatcher),
            clockMs = { now }
        )

        // Requesting live mode opens confirmation dialog without switching mode.
        controller.requestLiveMode()
        assertTrue(controller.state.value.showLiveModeConfirmation)
        assertEquals(StudioMode.SIMULATION, controller.state.value.mode)

        // Dismissing keeps simulation mode.
        controller.dismissLiveModeConfirmation()
        assertFalse(controller.state.value.showLiveModeConfirmation)
        assertEquals(StudioMode.SIMULATION, controller.state.value.mode)

        // Confirming switches to LIVE and dispatches recognized actions.
        controller.requestLiveMode()
        controller.confirmLiveMode()
        assertEquals(StudioMode.LIVE, controller.state.value.mode)
        assertFalse(controller.state.value.showLiveModeConfirmation)

        val swipeLeft = GestureSimulator.swipeLeft(startTimeMs = 100L, durationMs = 200L)
        swipeLeft.forEach { event ->
            now = event.timestampMs
            controller.onPositionEvent(event)
        }
        assertEquals(listOf(NavigationAction.BACK), dispatchedActions)
        assertEquals(
            NavigationActionResult.Accepted(NavigationAction.BACK),
            controller.state.value.lastDispatchResult
        )

        // When service is disabled, live dispatch reports ServiceDisabled safely.
        serviceState = AccessibilityServiceState.DISABLED
        val swipeUp = GestureSimulator.swipeUp(startTimeMs = 1000L, durationMs = 200L)
        swipeUp.forEach { event ->
            now = event.timestampMs
            controller.onPositionEvent(event)
        }
        assertEquals(listOf(NavigationAction.BACK), dispatchedActions)
        assertEquals(
            NavigationActionResult.ServiceDisabled(NavigationAction.HOME),
            controller.state.value.lastDispatchResult
        )
    }

    @Test
    fun metricsAndHistoryLimit_trackCountsTimingAndBoundEntries() {
        var fakeNanos = 0L
        val controller = VirtualSensorStudioController(
            nanoClock = {
                fakeNanos += 50_000L // 50 µs per event measurement
                fakeNanos
            },
            maxHistorySize = 5
        )

        // Valid swipe (1 recognized outcome)
        controller.runSyntheticPositionSequence(GestureSimulator.swipeLeft(startTimeMs = 0L, durationMs = 200L))
        // Diagonal swipe (1 rejected outcome)
        controller.runSyntheticPositionSequence(GestureSimulator.diagonalSwipe(startTimeMs = 1000L, durationMs = 200L))
        // Unmapped electrode on EMPTY preset (1 unsupported outcome)
        controller.onSelectElectrodePreset(ElectrodePreset.EMPTY)
        controller.onElectrodeActivated(0)

        val state = controller.state.value
        assertEquals(5, state.eventHistory.size) // capped at maxHistorySize
        assertEquals(1, state.metrics.recognizedCount)
        assertEquals(1, state.metrics.rejectedCount)
        assertEquals(1, state.metrics.unsupportedCount)
        assertEquals(100f / 3f, state.metrics.recognitionRatePercent, 0.1f)
        assertEquals(50.0, state.metrics.averageProcessingMicros, 0.1)
    }
}
