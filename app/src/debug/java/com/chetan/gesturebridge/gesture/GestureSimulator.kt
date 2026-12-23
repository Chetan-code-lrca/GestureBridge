package com.chetan.gesturebridge.gesture

/**
 * Development-only synthetic gesture event generator (debug source set only).
 *
 * Excluded from release builds and not exposed in the production dashboard UI.
 */
object GestureSimulator {

    fun swipeLeft(
        startTimeMs: Long = 0L,
        durationMs: Long = 200L,
        startX: Float = 0.8f,
        endX: Float = 0.2f,
        y: Float = 0.5f,
        steps: Int = 5
    ): List<PositionInputEvent> = linearStroke(startTimeMs, durationMs, startX, y, endX, y, steps)

    fun swipeRight(
        startTimeMs: Long = 0L,
        durationMs: Long = 200L,
        startX: Float = 0.2f,
        endX: Float = 0.8f,
        y: Float = 0.5f,
        steps: Int = 5
    ): List<PositionInputEvent> = linearStroke(startTimeMs, durationMs, startX, y, endX, y, steps)

    fun swipeUp(
        startTimeMs: Long = 0L,
        durationMs: Long = 220L,
        x: Float = 0.5f,
        startY: Float = 0.8f,
        endY: Float = 0.2f,
        steps: Int = 5
    ): List<PositionInputEvent> = linearStroke(startTimeMs, durationMs, x, startY, x, endY, steps)

    fun swipeDown(
        startTimeMs: Long = 0L,
        durationMs: Long = 220L,
        x: Float = 0.5f,
        startY: Float = 0.2f,
        endY: Float = 0.8f,
        steps: Int = 5
    ): List<PositionInputEvent> = linearStroke(startTimeMs, durationMs, x, startY, x, endY, steps)

    fun diagonalSwipe(
        startTimeMs: Long = 0L,
        durationMs: Long = 220L
    ): List<PositionInputEvent> = linearStroke(startTimeMs, durationMs, 0.2f, 0.8f, 0.65f, 0.35f, 5)

    fun singleTap(
        startTimeMs: Long = 0L,
        holdMs: Long = 60L,
        x: Float = 0.5f,
        y: Float = 0.5f
    ): List<PositionInputEvent> = listOf(
        PositionInputEvent(startTimeMs, x, y, ContactState.DOWN),
        PositionInputEvent(startTimeMs + holdMs, x, y, ContactState.UP)
    )

    fun doubleTap(
        startTimeMs: Long = 0L,
        holdMs: Long = 60L,
        gapMs: Long = 120L,
        x: Float = 0.5f,
        y: Float = 0.5f
    ): List<PositionInputEvent> =
        singleTap(startTimeMs, holdMs, x, y) +
            singleTap(startTimeMs + holdMs + gapMs, holdMs, x, y)

    fun electrodeSequence(
        electrodeIds: List<Int>,
        startTimeMs: Long = 0L,
        stepMs: Long = 60L,
        holdMs: Long = 40L
    ): List<ElectrodeInputEvent> = buildList {
        electrodeIds.forEachIndexed { index, id ->
            val downTime = startTimeMs + (index * stepMs)
            add(ElectrodeInputEvent(downTime, id, ElectrodeState.ACTIVATED))
            add(ElectrodeInputEvent(downTime + holdMs, id, ElectrodeState.RELEASED))
        }
    }

    fun runPositionSequence(
        recognizer: PositionGestureRecognizer,
        events: List<PositionInputEvent>
    ): List<GestureRecognitionResult> = events.map { recognizer.process(it) }

    fun runElectrodeSequence(
        recognizer: ElectrodeGestureRecognizer,
        events: List<ElectrodeInputEvent>
    ): List<GestureRecognitionResult> = events.map { recognizer.process(it) }

    private fun linearStroke(
        startTimeMs: Long,
        durationMs: Long,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        steps: Int
    ): List<PositionInputEvent> {
        require(steps >= 2) { "steps must be >= 2" }
        return (0..steps).map { index ->
            val fraction = index.toFloat() / steps.toFloat()
            val time = startTimeMs + (durationMs * index) / steps
            val x = (startX + (endX - startX) * fraction).coerceIn(0f, 1f)
            val y = (startY + (endY - startY) * fraction).coerceIn(0f, 1f)
            val state = when (index) {
                0 -> ContactState.DOWN
                steps -> ContactState.UP
                else -> ContactState.MOVE
            }
            PositionInputEvent(time, x, y, state)
        }
    }
}
