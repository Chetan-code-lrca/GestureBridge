package com.chetan.gesturebridge.gesture

/**
 * Source modality that produced a gesture recognition result.
 */
enum class GestureSource {
    POSITION,
    ELECTRODE
}

/**
 * Contact state for normalized position-based input streams.
 */
enum class ContactState {
    DOWN,
    MOVE,
    UP,
    CANCEL
}

/**
 * Normalized 2D touch/position sample.
 *
 * Coordinate convention:
 * - Origin `(0f, 0f)` is top-left.
 * - `+X` points right (`1f` is right edge).
 * - `+Y` points down (`1f` is bottom edge), so upward swipes have decreasing `y`.
 */
data class PositionInputEvent(
    val timestampMs: Long,
    val x: Float,
    val y: Float,
    val contactState: ContactState
) {
    init {
        require(timestampMs >= 0L) { "timestampMs must be >= 0, was $timestampMs" }
        require(x.isFinite() && x in 0f..1f) { "x must be finite and in 0..1, was $x" }
        require(y.isFinite() && y in 0f..1f) { "y must be finite and in 0..1, was $y" }
    }
}

/**
 * Activation state for discrete capacitive electrode input streams.
 */
enum class ElectrodeState {
    ACTIVATED,
    RELEASED
}

/**
 * Discrete electrode event for sensors that do not supply continuous X/Y coordinates
 * (e.g., capacitive touch electrode arrays such as MPR121-class hardware).
 */
data class ElectrodeInputEvent(
    val timestampMs: Long,
    val electrodeId: Int,
    val state: ElectrodeState
) {
    init {
        require(timestampMs >= 0L) { "timestampMs must be >= 0, was $timestampMs" }
        require(electrodeId >= 0) { "electrodeId must be >= 0, was $electrodeId" }
    }
}

/**
 * Reasons why an input sequence was rejected without producing a gesture.
 */
enum class RejectionReason {
    OUT_OF_ORDER,
    INVALID_SEQUENCE,
    TOO_SHORT,
    TOO_SLOW,
    AMBIGUOUS_DIRECTION,
    NOISE_FILTERED,
    DEBOUNCED
}

/**
 * Outcome returned by a gesture recognizer after processing an input event.
 */
sealed interface GestureRecognitionResult {
    data class Recognized(
        val gesture: GestureType,
        val timestampMs: Long,
        val source: GestureSource
    ) : GestureRecognitionResult

    data object None : GestureRecognitionResult

    data class Rejected(
        val reason: RejectionReason,
        val timestampMs: Long
    ) : GestureRecognitionResult

    data class Unsupported(
        val reason: String,
        val timestampMs: Long
    ) : GestureRecognitionResult
}
