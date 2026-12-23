package com.chetan.gesturebridge.gesture

import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.navigation.ConnectedExecutorHandle
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionDispatcher
import com.chetan.gesturebridge.navigation.NavigationActionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureEngineTest {

    // --- Position gesture recognition ---

    @Test
    fun position_recognizesSwipeLeft() {
        val recognizer = PositionGestureRecognizer()
        val results = GestureSimulator.runPositionSequence(recognizer, GestureSimulator.swipeLeft())

        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_LEFT, 200L, GestureSource.POSITION),
            results.last()
        )
    }

    @Test
    fun position_recognizesSwipeRight() {
        val recognizer = PositionGestureRecognizer()
        val results = GestureSimulator.runPositionSequence(recognizer, GestureSimulator.swipeRight())

        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_RIGHT, 200L, GestureSource.POSITION),
            results.last()
        )
    }

    @Test
    fun position_recognizesSwipeUp() {
        val recognizer = PositionGestureRecognizer()
        val results = GestureSimulator.runPositionSequence(recognizer, GestureSimulator.swipeUp())

        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_UP, 220L, GestureSource.POSITION),
            results.last()
        )
    }

    @Test
    fun position_recognizesDoubleTap() {
        val recognizer = PositionGestureRecognizer()
        val results = GestureSimulator.runPositionSequence(recognizer, GestureSimulator.doubleTap())

        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.DOUBLE_TAP, 240L, GestureSource.POSITION),
            results.last()
        )
    }

    @Test
    fun position_rejectsDownwardAndDiagonalSwipesAsAmbiguousDirection() {
        val downRecognizer = PositionGestureRecognizer()
        val downResult = GestureSimulator.runPositionSequence(
            downRecognizer,
            GestureSimulator.swipeDown()
        ).last()
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.AMBIGUOUS_DIRECTION, 220L),
            downResult
        )

        val diagRecognizer = PositionGestureRecognizer()
        val diagResult = GestureSimulator.runPositionSequence(
            diagRecognizer,
            GestureSimulator.diagonalSwipe()
        ).last()
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.AMBIGUOUS_DIRECTION, 220L),
            diagResult
        )
    }

    @Test
    fun position_rejectsShortMovement() {
        val recognizer = PositionGestureRecognizer()
        val shortSwipe = GestureSimulator.swipeLeft(startX = 0.5f, endX = 0.35f) // 0.15 < 0.25
        val result = GestureSimulator.runPositionSequence(recognizer, shortSwipe).last()

        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.TOO_SHORT, 200L),
            result
        )
    }

    @Test
    fun position_rejectsSlowMovement() {
        val recognizer = PositionGestureRecognizer()
        val slowSwipe = GestureSimulator.swipeRight(durationMs = 900L) // > 600ms
        val result = GestureSimulator.runPositionSequence(recognizer, slowSwipe).last()

        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.TOO_SLOW, 900L),
            result
        )
    }

    @Test
    fun position_twoUnrelatedTapsDoNotTriggerDoubleTap() {
        val recognizer = PositionGestureRecognizer()
        val tap1 = GestureSimulator.singleTap(startTimeMs = 0L, holdMs = 50L)
        val tap2 = GestureSimulator.singleTap(startTimeMs = 1000L, holdMs = 50L)

        val results1 = GestureSimulator.runPositionSequence(recognizer, tap1)
        val results2 = GestureSimulator.runPositionSequence(recognizer, tap2)

        assertEquals(GestureRecognitionResult.None, results1.last())
        assertEquals(GestureRecognitionResult.None, results2.last())

        // A third tap close to tap2 DOES form a double-tap.
        val tap3 = GestureSimulator.singleTap(startTimeMs = 1150L, holdMs = 50L)
        val results3 = GestureSimulator.runPositionSequence(recognizer, tap3)
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.DOUBLE_TAP, 1200L, GestureSource.POSITION),
            results3.last()
        )
    }

    @Test
    fun position_debouncesRapidBackToBackGestures() {
        val recognizer = PositionGestureRecognizer()
        val first = GestureSimulator.runPositionSequence(
            recognizer,
            GestureSimulator.swipeLeft(startTimeMs = 0L, durationMs = 200L)
        ).last()
        val second = GestureSimulator.runPositionSequence(
            recognizer,
            GestureSimulator.swipeRight(startTimeMs = 250L, durationMs = 150L) // UP at 400 (< 200 + 400)
        ).last()
        val third = GestureSimulator.runPositionSequence(
            recognizer,
            GestureSimulator.swipeUp(startTimeMs = 700L, durationMs = 200L) // UP at 900 (>= 200 + 400)
        ).last()

        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_LEFT, 200L, GestureSource.POSITION),
            first
        )
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.DEBOUNCED, 400L),
            second
        )
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_UP, 900L, GestureSource.POSITION),
            third
        )
    }

    @Test
    fun position_filtersNoiseAndMomentaryContactGlitch() {
        val recognizer = PositionGestureRecognizer()

        // Momentary 2ms contact glitch rejected as noise.
        val glitch = listOf(
            PositionInputEvent(0L, 0.5f, 0.5f, ContactState.DOWN),
            PositionInputEvent(2L, 0.5f, 0.5f, ContactState.UP)
        )
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.NOISE_FILTERED, 2L),
            GestureSimulator.runPositionSequence(recognizer, glitch).last()
        )

        // Small jitter along a valid left swipe still recognizes SWIPE_LEFT.
        val noisyLeft = listOf(
            PositionInputEvent(100L, 0.80f, 0.50f, ContactState.DOWN),
            PositionInputEvent(120L, 0.79f, 0.505f, ContactState.MOVE), // below noiseThreshold
            PositionInputEvent(160L, 0.60f, 0.51f, ContactState.MOVE),
            PositionInputEvent(200L, 0.59f, 0.508f, ContactState.MOVE), // below noiseThreshold
            PositionInputEvent(260L, 0.25f, 0.50f, ContactState.UP)
        )
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_LEFT, 260L, GestureSource.POSITION),
            GestureSimulator.runPositionSequence(recognizer, noisyLeft).last()
        )
    }

    @Test
    fun position_rejectsOutOfOrderAndInvalidSequences() {
        val recognizer = PositionGestureRecognizer()

        // MOVE without DOWN.
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.INVALID_SEQUENCE, 10L),
            recognizer.process(PositionInputEvent(10L, 0.5f, 0.5f, ContactState.MOVE))
        )

        // Active stroke + duplicate DOWN + out-of-order event.
        recognizer.process(PositionInputEvent(20L, 0.5f, 0.5f, ContactState.DOWN))
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.INVALID_SEQUENCE, 30L),
            recognizer.process(PositionInputEvent(30L, 0.5f, 0.5f, ContactState.DOWN))
        )
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.OUT_OF_ORDER, 15L),
            recognizer.process(PositionInputEvent(15L, 0.4f, 0.5f, ContactState.MOVE))
        )

        // Cancel cleanly resets state so a subsequent swipe succeeds.
        assertEquals(
            GestureRecognitionResult.None,
            recognizer.process(PositionInputEvent(40L, 0.5f, 0.5f, ContactState.CANCEL))
        )
        val afterCancel = GestureSimulator.runPositionSequence(
            recognizer,
            GestureSimulator.swipeRight(startTimeMs = 100L, durationMs = 200L)
        ).last()
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_RIGHT, 300L, GestureSource.POSITION),
            afterCancel
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun positionEvent_rejectsNegativeTimestamp() {
        PositionInputEvent(-1L, 0.5f, 0.5f, ContactState.DOWN)
    }

    @Test(expected = IllegalArgumentException::class)
    fun positionEvent_rejectsOutOfRangeCoordinate() {
        PositionInputEvent(0L, 1.2f, 0.5f, ContactState.DOWN)
    }

    @Test(expected = IllegalArgumentException::class)
    fun electrodeEvent_rejectsNegativeTimestampOrId() {
        ElectrodeInputEvent(-5L, 0, ElectrodeState.ACTIVATED)
    }

    @Test
    fun position_wanderingBackToStartIsNotClassifiedAsDoubleTap() {
        val recognizer = PositionGestureRecognizer()
        val tap1 = GestureSimulator.singleTap(startTimeMs = 0L, holdMs = 50L, x = 0.5f, y = 0.5f)
        GestureSimulator.runPositionSequence(recognizer, tap1)

        // Second stroke wanders far away (> maxTapDisplacement) and returns to start.
        val wander = listOf(
            PositionInputEvent(120L, 0.5f, 0.5f, ContactState.DOWN),
            PositionInputEvent(180L, 0.8f, 0.5f, ContactState.MOVE),
            PositionInputEvent(240L, 0.5f, 0.5f, ContactState.UP)
        )
        val result = GestureSimulator.runPositionSequence(recognizer, wander).last()
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.TOO_SHORT, 240L),
            result
        )
    }

    // --- Electrode gesture recognition & limitations ---

    @Test
    fun electrode_reportsCapabilitiesHonestlyForPartialLayouts() {
        val singlePad = ElectrodeLayout(tapElectrodeIds = setOf(0))
        assertEquals(setOf(GestureType.DOUBLE_TAP), singlePad.supportedGestures())
        assertTrue(GestureType.SWIPE_LEFT in singlePad.unsupportedGestures())
        assertTrue(GestureType.SWIPE_RIGHT in singlePad.unsupportedGestures())
        assertTrue(GestureType.SWIPE_UP in singlePad.unsupportedGestures())

        val horizontalOnly = ElectrodeLayout(horizontalAxisIds = listOf(0, 1, 2))
        assertEquals(
            setOf(GestureType.SWIPE_LEFT, GestureType.SWIPE_RIGHT, GestureType.DOUBLE_TAP),
            horizontalOnly.supportedGestures()
        )
        assertTrue(GestureType.SWIPE_UP in horizontalOnly.unsupportedGestures())

        val empty = ElectrodeLayout()
        assertTrue(empty.supportedGestures().isEmpty())
        val recognizer = ElectrodeGestureRecognizer(empty)
        val result = recognizer.process(ElectrodeInputEvent(10L, 0, ElectrodeState.ACTIVATED))
        assertTrue(result is GestureRecognitionResult.Unsupported)
    }

    @Test
    fun electrode_recognizesNonOverlappingAndOverlappingSwipes() {
        val layout = ElectrodeLayout(
            horizontalAxisIds = listOf(0, 1, 2),
            verticalAxisIds = listOf(3, 4)
        )

        // Non-overlapping swipe right (0 -> 1 -> 2).
        val recRight = ElectrodeGestureRecognizer(layout)
        val rightResults = GestureSimulator.runElectrodeSequence(
            recRight,
            GestureSimulator.electrodeSequence(listOf(0, 1, 2), startTimeMs = 0L, stepMs = 60L, holdMs = 40L)
        )
        assertTrue(
            rightResults.any {
                it == GestureRecognitionResult.Recognized(GestureType.SWIPE_RIGHT, 100L, GestureSource.ELECTRODE)
            }
        )

        // Overlapping swipe left (2 -> 1 -> 0).
        val recLeft = ElectrodeGestureRecognizer(layout)
        val overlapLeft = listOf(
            ElectrodeInputEvent(0L, 2, ElectrodeState.ACTIVATED),
            ElectrodeInputEvent(40L, 1, ElectrodeState.ACTIVATED),
            ElectrodeInputEvent(60L, 2, ElectrodeState.RELEASED),
            ElectrodeInputEvent(90L, 0, ElectrodeState.ACTIVATED),
            ElectrodeInputEvent(110L, 1, ElectrodeState.RELEASED),
            ElectrodeInputEvent(140L, 0, ElectrodeState.RELEASED)
        )
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_LEFT, 140L, GestureSource.ELECTRODE),
            GestureSimulator.runElectrodeSequence(recLeft, overlapLeft).last()
        )

        // Vertical swipe up (3 -> 4).
        val recUp = ElectrodeGestureRecognizer(layout)
        val upResults = GestureSimulator.runElectrodeSequence(
            recUp,
            GestureSimulator.electrodeSequence(listOf(3, 4), startTimeMs = 0L, stepMs = 60L, holdMs = 40L)
        )
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.SWIPE_UP, 100L, GestureSource.ELECTRODE),
            upResults.last()
        )
    }

    @Test
    fun electrode_recognizesDoubleTapAndRejectsUnmappedOrMixedAxis() {
        val layout = ElectrodeLayout(
            horizontalAxisIds = listOf(0, 1),
            verticalAxisIds = listOf(2, 3)
        )
        val recognizer = ElectrodeGestureRecognizer(layout)

        // Double tap on electrode 0.
        val doubleTapEvents = listOf(
            ElectrodeInputEvent(0L, 0, ElectrodeState.ACTIVATED),
            ElectrodeInputEvent(50L, 0, ElectrodeState.RELEASED),
            ElectrodeInputEvent(150L, 0, ElectrodeState.ACTIVATED),
            ElectrodeInputEvent(200L, 0, ElectrodeState.RELEASED)
        )
        assertEquals(
            GestureRecognitionResult.Recognized(GestureType.DOUBLE_TAP, 200L, GestureSource.ELECTRODE),
            GestureSimulator.runElectrodeSequence(recognizer, doubleTapEvents).last()
        )

        // Unmapped electrode returns Unsupported.
        assertTrue(
            recognizer.process(ElectrodeInputEvent(1000L, 9, ElectrodeState.ACTIVATED))
                is GestureRecognitionResult.Unsupported
        )

        // Mixed axis (0 -> 2) cannot be mapped unambiguously.
        val mixed = GestureSimulator.electrodeSequence(listOf(0, 2), startTimeMs = 1100L)
        assertTrue(
            GestureSimulator.runElectrodeSequence(recognizer, mixed).last()
                is GestureRecognitionResult.Unsupported
        )
    }

    @Test
    fun electrode_trailingPadAfterSwipeDoesNotTriggerFalseDoubleTap() {
        val layout = ElectrodeLayout(horizontalAxisIds = listOf(0, 1, 2))
        val recognizer = ElectrodeGestureRecognizer(layout)

        // Non-overlapping 3-pad swipe right emits SWIPE_RIGHT at t=100; pad 2 releases at t=160.
        val swipe = GestureSimulator.electrodeSequence(
            listOf(0, 1, 2),
            startTimeMs = 0L,
            stepMs = 60L,
            holdMs = 40L
        )
        val swipeResults = GestureSimulator.runElectrodeSequence(recognizer, swipe)
        assertTrue(
            swipeResults.any {
                it == GestureRecognitionResult.Recognized(GestureType.SWIPE_RIGHT, 100L, GestureSource.ELECTRODE)
            }
        )
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.DEBOUNCED, 160L),
            swipeResults.last()
        )

        // A single tap inside the debounce window is debounced, and a later tap starts fresh.
        val debouncedTap = GestureSimulator.electrodeSequence(
            listOf(2),
            startTimeMs = 260L,
            stepMs = 60L,
            holdMs = 40L
        )
        assertEquals(
            GestureRecognitionResult.Rejected(RejectionReason.DEBOUNCED, 300L),
            GestureSimulator.runElectrodeSequence(recognizer, debouncedTap).last()
        )

        val freshTap = GestureSimulator.electrodeSequence(
            listOf(2),
            startTimeMs = 520L,
            stepMs = 60L,
            holdMs = 40L
        )
        assertEquals(
            GestureRecognitionResult.None,
            GestureSimulator.runElectrodeSequence(recognizer, freshTap).last()
        )
    }

    // --- Gesture to navigation mapping & bridge ---

    @Test
    fun gestureMapping_matchesSpecification() {
        assertEquals(NavigationAction.BACK, GestureType.SWIPE_LEFT.toNavigationAction())
        assertEquals(NavigationAction.RECENTS, GestureType.SWIPE_RIGHT.toNavigationAction())
        assertEquals(NavigationAction.HOME, GestureType.SWIPE_UP.toNavigationAction())
        assertEquals(NavigationAction.SCREENSHOT, GestureType.DOUBLE_TAP.toNavigationAction())
    }

    @Test
    fun bridge_dispatchesRecognizedGestureThroughExistingDispatcher() {
        val dispatched = mutableListOf<NavigationAction>()
        var now = 0L
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = {
                ConnectedExecutorHandle(
                    token = 1L,
                    executor = { action ->
                        dispatched += action
                        true
                    },
                    activeCheck = { true }
                )
            },
            clockMillis = { now }
        )
        val bridge = GestureToNavigationBridge(
            navigationDispatcher = dispatcher,
            positionRecognizer = PositionGestureRecognizer()
        )

        val outcomes = GestureSimulator.swipeLeft(startTimeMs = 0L, durationMs = 200L).map {
            now = it.timestampMs
            bridge.onPositionEvent(it)
        }
        val finalOutcome = outcomes.last()
        assertEquals(
            GestureDispatchOutcome.Dispatched(
                gesture = GestureType.SWIPE_LEFT,
                action = NavigationAction.BACK,
                actionResult = NavigationActionResult.Accepted(NavigationAction.BACK)
            ),
            finalOutcome
        )
        assertEquals(listOf(NavigationAction.BACK), dispatched)
    }
}
