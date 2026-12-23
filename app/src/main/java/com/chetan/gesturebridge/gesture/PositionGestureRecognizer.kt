package com.chetan.gesturebridge.gesture

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Stateful gesture recognizer for normalized 2D [PositionInputEvent] streams.
 *
 * Recognizes:
 * - [GestureType.SWIPE_LEFT]
 * - [GestureType.SWIPE_RIGHT]
 * - [GestureType.SWIPE_UP]
 * - [GestureType.DOUBLE_TAP]
 *
 * Thread-safety: not synchronized internally; invoke sequentially from one consumer.
 */
class PositionGestureRecognizer(
    private val config: GestureRecognitionConfig = GestureRecognitionConfig()
) {
    private var lastEventTimestampMs: Long? = null
    private var activeStart: PositionInputEvent? = null
    private var lastAcceptedPoint: PositionInputEvent? = null
    private var maxDisplacementFromStart: Float = 0f
    private var pendingTapUpTimestampMs: Long? = null
    private var lastEmittedGestureTimestampMs: Long? = null

    fun process(event: PositionInputEvent): GestureRecognitionResult {
        val previousTimestamp = lastEventTimestampMs
        if (previousTimestamp != null && event.timestampMs < previousTimestamp) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.OUT_OF_ORDER,
                timestampMs = event.timestampMs
            )
        }
        lastEventTimestampMs = event.timestampMs

        return when (event.contactState) {
            ContactState.DOWN -> handleDown(event)
            ContactState.MOVE -> handleMove(event)
            ContactState.UP -> handleUp(event)
            ContactState.CANCEL -> handleCancel(event)
        }
    }

    fun reset() {
        lastEventTimestampMs = null
        activeStart = null
        lastAcceptedPoint = null
        maxDisplacementFromStart = 0f
        pendingTapUpTimestampMs = null
        lastEmittedGestureTimestampMs = null
    }

    private fun handleDown(event: PositionInputEvent): GestureRecognitionResult {
        if (activeStart != null) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.INVALID_SEQUENCE,
                timestampMs = event.timestampMs
            )
        }
        activeStart = event
        lastAcceptedPoint = event
        maxDisplacementFromStart = 0f
        return GestureRecognitionResult.None
    }

    private fun handleMove(event: PositionInputEvent): GestureRecognitionResult {
        val start = activeStart ?: return GestureRecognitionResult.Rejected(
            reason = RejectionReason.INVALID_SEQUENCE,
            timestampMs = event.timestampMs
        )
        val lastPoint = lastAcceptedPoint ?: start
        val stepDistance = hypot(event.x - lastPoint.x, event.y - lastPoint.y)
        if (stepDistance < config.noiseThreshold) {
            return GestureRecognitionResult.None
        }

        lastAcceptedPoint = event
        val displacementFromStart = hypot(event.x - start.x, event.y - start.y)
        if (displacementFromStart > maxDisplacementFromStart) {
            maxDisplacementFromStart = displacementFromStart
        }
        return GestureRecognitionResult.None
    }

    private fun handleUp(event: PositionInputEvent): GestureRecognitionResult {
        val start = activeStart ?: return GestureRecognitionResult.Rejected(
            reason = RejectionReason.INVALID_SEQUENCE,
            timestampMs = event.timestampMs
        )
        val recordedMaxDisplacement = maxDisplacementFromStart
        clearActiveStroke()

        val dx = event.x - start.x
        val dy = event.y - start.y
        val endDisplacement = hypot(dx, dy)
        val effectiveMaxDisplacement = maxOf(recordedMaxDisplacement, endDisplacement)
        val durationMs = event.timestampMs - start.timestampMs

        if (effectiveMaxDisplacement <= config.maxTapDisplacement) {
            return evaluateTap(start.timestampMs, event.timestampMs, durationMs)
        }

        // Any significant movement cancels a pending first tap.
        pendingTapUpTimestampMs = null
        return evaluateSwipe(dx, dy, endDisplacement, durationMs, event.timestampMs)
    }

    private fun handleCancel(event: PositionInputEvent): GestureRecognitionResult {
        val hadActiveStroke = activeStart != null
        clearActiveStroke()
        pendingTapUpTimestampMs = null
        return if (hadActiveStroke) {
            GestureRecognitionResult.None
        } else {
            GestureRecognitionResult.Rejected(
                reason = RejectionReason.INVALID_SEQUENCE,
                timestampMs = event.timestampMs
            )
        }
    }

    private fun evaluateTap(
        downTimestampMs: Long,
        upTimestampMs: Long,
        durationMs: Long
    ): GestureRecognitionResult {
        if (durationMs < config.minTapDurationMs) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.NOISE_FILTERED,
                timestampMs = upTimestampMs
            )
        }
        if (durationMs > config.maxTapDurationMs) {
            pendingTapUpTimestampMs = null
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.TOO_SHORT,
                timestampMs = upTimestampMs
            )
        }

        val previousTapUp = pendingTapUpTimestampMs
        if (previousTapUp != null && (downTimestampMs - previousTapUp) <= config.doubleTapIntervalMs) {
            pendingTapUpTimestampMs = null
            return emitWithDebounce(GestureType.DOUBLE_TAP, upTimestampMs)
        }

        // Either the first tap or the previous tap expired; start a new potential pair.
        pendingTapUpTimestampMs = upTimestampMs
        return GestureRecognitionResult.None
    }

    private fun evaluateSwipe(
        dx: Float,
        dy: Float,
        totalDistance: Float,
        durationMs: Long,
        upTimestampMs: Long
    ): GestureRecognitionResult {
        if (durationMs > config.maxSwipeDurationMs) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.TOO_SLOW,
                timestampMs = upTimestampMs
            )
        }
        if (totalDistance < config.minSwipeDistance) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.TOO_SHORT,
                timestampMs = upTimestampMs
            )
        }

        val absDx = abs(dx)
        val absDy = abs(dy)
        val isHorizontalDominant = absDx >= config.minSwipeDistance &&
            absDx >= absDy * config.directionDominanceRatio
        val isVerticalDominant = absDy >= config.minSwipeDistance &&
            absDy >= absDx * config.directionDominanceRatio

        val gesture = when {
            isHorizontalDominant && dx < 0f -> GestureType.SWIPE_LEFT
            isHorizontalDominant && dx > 0f -> GestureType.SWIPE_RIGHT
            isVerticalDominant && dy < 0f -> GestureType.SWIPE_UP
            else -> return GestureRecognitionResult.Rejected(
                reason = RejectionReason.AMBIGUOUS_DIRECTION,
                timestampMs = upTimestampMs
            )
        }

        return emitWithDebounce(gesture, upTimestampMs)
    }

    private fun emitWithDebounce(
        gesture: GestureType,
        timestampMs: Long
    ): GestureRecognitionResult {
        val lastEmitted = lastEmittedGestureTimestampMs
        if (lastEmitted != null && (timestampMs - lastEmitted) < config.debounceWindowMs) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.DEBOUNCED,
                timestampMs = timestampMs
            )
        }
        lastEmittedGestureTimestampMs = timestampMs
        return GestureRecognitionResult.Recognized(
            gesture = gesture,
            timestampMs = timestampMs,
            source = GestureSource.POSITION
        )
    }

    private fun clearActiveStroke() {
        activeStart = null
        lastAcceptedPoint = null
        maxDisplacementFromStart = 0f
    }
}
