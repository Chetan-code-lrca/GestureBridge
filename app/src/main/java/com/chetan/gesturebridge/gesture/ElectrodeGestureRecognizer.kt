package com.chetan.gesturebridge.gesture

/**
 * Physical ordering of discrete capacitive electrodes.
 *
 * Discrete electrodes do not supply continuous 2D coordinates. Capabilities are
 * explicitly derived from the configured axes so unsupported gestures are reported
 * instead of guessed.
 */
data class ElectrodeLayout(
    /** Ordered electrode IDs from left to right. Needs at least 2 IDs for horizontal swipes. */
    val horizontalAxisIds: List<Int> = emptyList(),
    /** Ordered electrode IDs from bottom to top. Needs at least 2 IDs for upward swipes. */
    val verticalAxisIds: List<Int> = emptyList(),
    /** Electrode IDs eligible for tap / double-tap detection. */
    val tapElectrodeIds: Set<Int> = (horizontalAxisIds + verticalAxisIds).toSet()
) {
    init {
        require(horizontalAxisIds.all { it >= 0 }) { "horizontalAxisIds must be >= 0" }
        require(verticalAxisIds.all { it >= 0 }) { "verticalAxisIds must be >= 0" }
        require(tapElectrodeIds.all { it >= 0 }) { "tapElectrodeIds must be >= 0" }
        require(horizontalAxisIds.size == horizontalAxisIds.toSet().size) {
            "horizontalAxisIds must not contain duplicates"
        }
        require(verticalAxisIds.size == verticalAxisIds.toSet().size) {
            "verticalAxisIds must not contain duplicates"
        }
    }

    val supportsHorizontalSwipes: Boolean
        get() = horizontalAxisIds.size >= 2

    val supportsVerticalUpSwipe: Boolean
        get() = verticalAxisIds.size >= 2

    val supportsDoubleTap: Boolean
        get() = tapElectrodeIds.isNotEmpty()

    /**
     * Gestures that this electrode layout can distinguish from discrete activations.
     */
    fun supportedGestures(): Set<GestureType> = buildSet {
        if (supportsHorizontalSwipes) {
            add(GestureType.SWIPE_LEFT)
            add(GestureType.SWIPE_RIGHT)
        }
        if (supportsVerticalUpSwipe) {
            add(GestureType.SWIPE_UP)
        }
        if (supportsDoubleTap) {
            add(GestureType.DOUBLE_TAP)
        }
    }

    /**
     * Human-readable explanation for every gesture not reliably supported by this layout.
     */
    fun unsupportedGestures(): Map<GestureType, String> = buildMap {
        if (!supportsHorizontalSwipes) {
            put(
                GestureType.SWIPE_LEFT,
                "Horizontal swipe left requires at least 2 ordered electrodes on horizontalAxisIds."
            )
            put(
                GestureType.SWIPE_RIGHT,
                "Horizontal swipe right requires at least 2 ordered electrodes on horizontalAxisIds."
            )
        }
        if (!supportsVerticalUpSwipe) {
            put(
                GestureType.SWIPE_UP,
                "Upward swipe requires at least 2 ordered electrodes (bottom to top) on verticalAxisIds."
            )
        }
        if (!supportsDoubleTap) {
            put(
                GestureType.DOUBLE_TAP,
                "Double tap requires at least 1 configured electrode in tapElectrodeIds."
            )
        }
    }
}

/**
 * Hardware-independent gesture recognizer for discrete [ElectrodeInputEvent] sequences.
 *
 * Independent of MPR121 or any specific touch-controller driver. Does not fabricate
 * continuous X/Y coordinates and returns [GestureRecognitionResult.Unsupported] when
 * an electrode layout cannot reliably distinguish a gesture.
 *
 * Supports both:
 * - Overlapping multi-electrode slides (e.g., `0↓, 1↓, 0↑, 2↓, 1↑, 2↑`)
 * - Non-overlapping sequential pad touches within `maxSwipeDurationMs` (e.g., `0↓, 0↑, 1↓, 1↑`)
 * - Single-electrode `DOUBLE_TAP` within `doubleTapIntervalMs`
 */
class ElectrodeGestureRecognizer(
    val layout: ElectrodeLayout,
    private val config: GestureRecognitionConfig = GestureRecognitionConfig()
) {
    private val activeElectrodes = mutableMapOf<Int, Long>()
    private val sequence = mutableListOf<ElectrodeActivation>()
    private var lastEventTimestampMs: Long? = null
    private var pendingTap: PendingElectrodeTap? = null
    private var lastEmittedGestureTimestampMs: Long? = null

    fun process(event: ElectrodeInputEvent): GestureRecognitionResult {
        val previousTimestamp = lastEventTimestampMs
        if (previousTimestamp != null && event.timestampMs < previousTimestamp) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.OUT_OF_ORDER,
                timestampMs = event.timestampMs
            )
        }
        lastEventTimestampMs = event.timestampMs

        if (layout.supportedGestures().isEmpty()) {
            return GestureRecognitionResult.Unsupported(
                reason = "Electrode layout defines no usable gesture axes or tap electrodes.",
                timestampMs = event.timestampMs
            )
        }

        val isKnownElectrode = event.electrodeId in layout.horizontalAxisIds ||
            event.electrodeId in layout.verticalAxisIds ||
            event.electrodeId in layout.tapElectrodeIds
        if (!isKnownElectrode) {
            return GestureRecognitionResult.Unsupported(
                reason = "Electrode ${event.electrodeId} is not mapped in the configured layout.",
                timestampMs = event.timestampMs
            )
        }

        return when (event.state) {
            ElectrodeState.ACTIVATED -> handleActivated(event)
            ElectrodeState.RELEASED -> handleReleased(event)
        }
    }

    fun reset() {
        activeElectrodes.clear()
        sequence.clear()
        lastEventTimestampMs = null
        pendingTap = null
        lastEmittedGestureTimestampMs = null
    }

    private fun handleActivated(event: ElectrodeInputEvent): GestureRecognitionResult {
        if (event.electrodeId in activeElectrodes) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.INVALID_SEQUENCE,
                timestampMs = event.timestampMs
            )
        }
        activeElectrodes[event.electrodeId] = event.timestampMs

        val firstActivation = sequence.firstOrNull()
        if (firstActivation != null && (event.timestampMs - firstActivation.timestampMs) > config.maxSwipeDurationMs) {
            sequence.clear()
        }
        if (sequence.lastOrNull()?.electrodeId != event.electrodeId) {
            sequence += ElectrodeActivation(event.electrodeId, event.timestampMs)
        }
        return GestureRecognitionResult.None
    }

    private fun handleReleased(event: ElectrodeInputEvent): GestureRecognitionResult {
        val activationTime = activeElectrodes.remove(event.electrodeId)
            ?: return GestureRecognitionResult.Rejected(
                reason = RejectionReason.INVALID_SEQUENCE,
                timestampMs = event.timestampMs
            )

        // Wait until all active electrodes are released before evaluating an overlapping stroke.
        if (activeElectrodes.isNotEmpty()) {
            return GestureRecognitionResult.None
        }

        val capturedSequence = sequence.toList()
        sequence.clear()

        val distinctIds = capturedSequence.map { it.electrodeId }.distinct()
        if (distinctIds.size > 1) {
            pendingTap = null
            return evaluateElectrodeSequence(capturedSequence, event.timestampMs)
        }

        val previousTap = pendingTap
        if (
            previousTap != null &&
            previousTap.electrodeId != event.electrodeId &&
            (event.timestampMs - previousTap.activatedAtMs) <= config.maxSwipeDurationMs
        ) {
            pendingTap = null
            val paired = listOf(
                ElectrodeActivation(previousTap.electrodeId, previousTap.activatedAtMs),
                ElectrodeActivation(event.electrodeId, activationTime)
            )
            return evaluateElectrodeSequence(paired, event.timestampMs)
        }

        return evaluateSingleElectrodeTap(
            electrodeId = event.electrodeId,
            activatedAtMs = activationTime,
            releasedAtMs = event.timestampMs
        )
    }

    private fun evaluateSingleElectrodeTap(
        electrodeId: Int,
        activatedAtMs: Long,
        releasedAtMs: Long
    ): GestureRecognitionResult {
        if (!layout.supportsDoubleTap || electrodeId !in layout.tapElectrodeIds) {
            return GestureRecognitionResult.Unsupported(
                reason = "Electrode $electrodeId is not configured for tap detection.",
                timestampMs = releasedAtMs
            )
        }

        val durationMs = releasedAtMs - activatedAtMs
        if (durationMs < config.minTapDurationMs) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.NOISE_FILTERED,
                timestampMs = releasedAtMs
            )
        }
        val lastEmitted = lastEmittedGestureTimestampMs
        if (lastEmitted != null && (activatedAtMs - lastEmitted) < config.debounceWindowMs) {
            // Suppress trailing electrodes from an immediately preceding swipe so they
            // cannot become the first tap of a false DOUBLE_TAP.
            pendingTap = null
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.DEBOUNCED,
                timestampMs = releasedAtMs
            )
        }
        if (durationMs > config.maxTapDurationMs) {
            pendingTap = null
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.TOO_SHORT,
                timestampMs = releasedAtMs
            )
        }

        val previous = pendingTap
        if (
            previous != null &&
            previous.electrodeId == electrodeId &&
            (activatedAtMs - previous.releasedAtMs) <= config.doubleTapIntervalMs
        ) {
            pendingTap = null
            return emitWithDebounce(GestureType.DOUBLE_TAP, releasedAtMs)
        }

        pendingTap = PendingElectrodeTap(electrodeId, activatedAtMs, releasedAtMs)
        return GestureRecognitionResult.None
    }

    private fun evaluateElectrodeSequence(
        captured: List<ElectrodeActivation>,
        releasedAtMs: Long
    ): GestureRecognitionResult {
        val durationMs = releasedAtMs - captured.first().timestampMs
        if (durationMs > config.maxSwipeDurationMs) {
            return GestureRecognitionResult.Rejected(
                reason = RejectionReason.TOO_SLOW,
                timestampMs = releasedAtMs
            )
        }

        val ids = captured.map { it.electrodeId }
        val onHorizontal = ids.all { it in layout.horizontalAxisIds }
        val onVertical = ids.all { it in layout.verticalAxisIds }

        if (onHorizontal && !onVertical) {
            if (!layout.supportsHorizontalSwipes) {
                return GestureRecognitionResult.Unsupported(
                    reason = "Horizontal swipes require at least 2 ordered electrodes.",
                    timestampMs = releasedAtMs
                )
            }
            val indices = ids.map { layout.horizontalAxisIds.indexOf(it) }
            return when {
                isStrictlyIncreasing(indices) -> emitWithDebounce(GestureType.SWIPE_RIGHT, releasedAtMs)
                isStrictlyDecreasing(indices) -> emitWithDebounce(GestureType.SWIPE_LEFT, releasedAtMs)
                else -> GestureRecognitionResult.Rejected(
                    reason = RejectionReason.AMBIGUOUS_DIRECTION,
                    timestampMs = releasedAtMs
                )
            }
        }

        if (onVertical && !onHorizontal) {
            if (!layout.supportsVerticalUpSwipe) {
                return GestureRecognitionResult.Unsupported(
                    reason = "Upward swipe requires at least 2 ordered vertical electrodes.",
                    timestampMs = releasedAtMs
                )
            }
            val indices = ids.map { layout.verticalAxisIds.indexOf(it) }
            return if (isStrictlyIncreasing(indices)) {
                emitWithDebounce(GestureType.SWIPE_UP, releasedAtMs)
            } else {
                GestureRecognitionResult.Rejected(
                    reason = RejectionReason.AMBIGUOUS_DIRECTION,
                    timestampMs = releasedAtMs
                )
            }
        }

        // Mixed-axis or shared-electrode sequence cannot reliably distinguish a swipe direction.
        return GestureRecognitionResult.Unsupported(
            reason = "Electrode sequence $ids cannot be unambiguously mapped to a supported gesture.",
            timestampMs = releasedAtMs
        )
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
            source = GestureSource.ELECTRODE
        )
    }

    private fun isStrictlyIncreasing(values: List<Int>): Boolean =
        values.zipWithNext().all { (a, b) -> b > a }

    private fun isStrictlyDecreasing(values: List<Int>): Boolean =
        values.zipWithNext().all { (a, b) -> b < a }

    private data class ElectrodeActivation(val electrodeId: Int, val timestampMs: Long)
    private data class PendingElectrodeTap(
        val electrodeId: Int,
        val activatedAtMs: Long,
        val releasedAtMs: Long
    )
}
