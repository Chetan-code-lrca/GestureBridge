package com.chetan.gesturebridge.gesture

/**
 * Centralized, validated thresholds for gesture recognition.
 *
 * All spatial values are normalized to the `[0f, 1f]` input space and all
 * temporal values are in milliseconds.
 */
data class GestureRecognitionConfig(
    /** Minimum dominant-axis normalized displacement required to recognize a swipe. */
    val minSwipeDistance: Float = DEFAULT_MIN_SWIPE_DISTANCE,
    /** Maximum elapsed duration (ms) allowed for a swipe sequence. */
    val maxSwipeDurationMs: Long = DEFAULT_MAX_SWIPE_DURATION_MS,
    /**
     * Minimum ratio between the primary axis displacement and secondary axis displacement
     * (e.g., `1.5f` means horizontal movement must be at least 1.5× vertical movement).
     */
    val directionDominanceRatio: Float = DEFAULT_DIRECTION_DOMINANCE_RATIO,
    /** Incremental normalized movement below this threshold is ignored as sensor noise. */
    val noiseThreshold: Float = DEFAULT_NOISE_THRESHOLD,
    /** Maximum normalized displacement from start allowed for a contact to count as a tap. */
    val maxTapDisplacement: Float = DEFAULT_MAX_TAP_DISPLACEMENT,
    /** Minimum duration (ms) for a valid tap (filters momentary contact glitches). */
    val minTapDurationMs: Long = DEFAULT_MIN_TAP_DURATION_MS,
    /** Maximum duration (ms) for a single tap from contact down to release. */
    val maxTapDurationMs: Long = DEFAULT_MAX_TAP_DURATION_MS,
    /** Maximum gap (ms) between first tap release and second tap contact for `DOUBLE_TAP`. */
    val doubleTapIntervalMs: Long = DEFAULT_DOUBLE_TAP_INTERVAL_MS,
    /** Minimum cooldown (ms) between consecutive recognized gestures. */
    val debounceWindowMs: Long = DEFAULT_DEBOUNCE_WINDOW_MS
) {
    init {
        require(minSwipeDistance.isFinite() && minSwipeDistance > 0f && minSwipeDistance <= 1f) {
            "minSwipeDistance must be in (0, 1], was $minSwipeDistance"
        }
        require(maxSwipeDurationMs > 0L) {
            "maxSwipeDurationMs must be > 0, was $maxSwipeDurationMs"
        }
        require(directionDominanceRatio.isFinite() && directionDominanceRatio >= 1f) {
            "directionDominanceRatio must be finite and >= 1, was $directionDominanceRatio"
        }
        require(noiseThreshold.isFinite() && noiseThreshold in 0f..1f) {
            "noiseThreshold must be finite and in [0, 1], was $noiseThreshold"
        }
        require(maxTapDisplacement.isFinite() && maxTapDisplacement in 0f..minSwipeDistance) {
            "maxTapDisplacement must be in [0, minSwipeDistance], was $maxTapDisplacement"
        }
        require(minTapDurationMs >= 0L) {
            "minTapDurationMs must be >= 0, was $minTapDurationMs"
        }
        require(maxTapDurationMs >= minTapDurationMs) {
            "maxTapDurationMs ($maxTapDurationMs) must be >= minTapDurationMs ($minTapDurationMs)"
        }
        require(doubleTapIntervalMs > 0L) {
            "doubleTapIntervalMs must be > 0, was $doubleTapIntervalMs"
        }
        require(debounceWindowMs >= 0L) {
            "debounceWindowMs must be >= 0, was $debounceWindowMs"
        }
    }

    companion object {
        const val DEFAULT_MIN_SWIPE_DISTANCE: Float = 0.25f
        const val DEFAULT_MAX_SWIPE_DURATION_MS: Long = 600L
        const val DEFAULT_DIRECTION_DOMINANCE_RATIO: Float = 1.5f
        const val DEFAULT_NOISE_THRESHOLD: Float = 0.02f
        const val DEFAULT_MAX_TAP_DISPLACEMENT: Float = 0.08f
        const val DEFAULT_MIN_TAP_DURATION_MS: Long = 10L
        const val DEFAULT_MAX_TAP_DURATION_MS: Long = 280L
        const val DEFAULT_DOUBLE_TAP_INTERVAL_MS: Long = 350L
        const val DEFAULT_DEBOUNCE_WINDOW_MS: Long = 400L
    }
}
