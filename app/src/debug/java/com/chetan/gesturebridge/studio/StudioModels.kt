package com.chetan.gesturebridge.studio

import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.gesture.ContactState
import com.chetan.gesturebridge.gesture.ElectrodeLayout
import com.chetan.gesturebridge.gesture.GestureRecognitionResult
import com.chetan.gesturebridge.gesture.GestureSource
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionResult

/**
 * Execution mode for the debug-only Virtual Sensor Studio.
 */
enum class StudioMode {
    /** Recognizes gestures and shows mapped actions without dispatching Android navigation. */
    SIMULATION,

    /** Dispatches recognized gestures through GestureToNavigationBridge and NavigationActionDispatcher. */
    LIVE
}

/**
 * Predefined discrete electrode layouts for testing capability reporting and limitations.
 */
enum class ElectrodePreset(
    val shortLabel: String,
    val layout: ElectrodeLayout
) {
    DUAL_AXIS_5(
        shortLabel = "3H + 2V",
        layout = ElectrodeLayout(
            horizontalAxisIds = listOf(0, 1, 2),
            verticalAxisIds = listOf(3, 4)
        )
    ),
    HORIZONTAL_3(
        shortLabel = "3H only",
        layout = ElectrodeLayout(
            horizontalAxisIds = listOf(0, 1, 2)
        )
    ),
    VERTICAL_2(
        shortLabel = "2V only",
        layout = ElectrodeLayout(
            verticalAxisIds = listOf(0, 1)
        )
    ),
    SINGLE_PAD(
        shortLabel = "1 Pad",
        layout = ElectrodeLayout(
            tapElectrodeIds = setOf(0)
        )
    ),
    EMPTY(
        shortLabel = "Empty",
        layout = ElectrodeLayout()
    )
}

/**
 * Single recorded item in the bounded Virtual Sensor Studio event history.
 */
data class StudioEventEntry(
    val sequenceNumber: Long,
    val timestampMs: Long,
    val source: GestureSource,
    val inputSummary: String,
    val recognitionResult: GestureRecognitionResult,
    val mappedAction: NavigationAction?,
    val mode: StudioMode,
    val dispatchResult: NavigationActionResult?
)

/**
 * Simulation-only telemetry metrics.
 *
 * These numbers reflect synthetic or on-screen touch simulation and are NOT
 * representative of physical capacitive sensor accuracy.
 */
data class StudioMetrics(
    val totalInputEvents: Int = 0,
    val recognizedCount: Int = 0,
    val rejectedCount: Int = 0,
    val unsupportedCount: Int = 0,
    val totalProcessingNanos: Long = 0L
) {
    private val evaluatedOutcomes: Int
        get() = recognizedCount + rejectedCount + unsupportedCount

    val recognitionRatePercent: Float
        get() = if (evaluatedOutcomes == 0) {
            0f
        } else {
            (recognizedCount.toFloat() / evaluatedOutcomes.toFloat()) * 100f
        }

    val averageProcessingMicros: Double
        get() = if (totalInputEvents == 0) {
            0.0
        } else {
            (totalProcessingNanos / 1_000.0) / totalInputEvents.toDouble()
        }
}

/**
 * Immutable UI snapshot exposed by [VirtualSensorStudioController].
 */
data class VirtualSensorStudioState(
    val mode: StudioMode = StudioMode.SIMULATION,
    val routeViaVirtualTransport: Boolean = false,
    val accessibilityState: AccessibilityServiceState = AccessibilityServiceState.DISABLED,
    val showLiveModeConfirmation: Boolean = false,
    val lastX: Float? = null,
    val lastY: Float? = null,
    val contactState: ContactState? = null,
    val strokePreviewPoints: List<Pair<Float, Float>> = emptyList(),
    val inProgressStatus: String? = null,
    val electrodePreset: ElectrodePreset = ElectrodePreset.DUAL_AXIS_5,
    val activeElectrodeIds: Set<Int> = emptySet(),
    val lastResult: GestureRecognitionResult? = null,
    val lastMappedAction: NavigationAction? = null,
    val lastDispatchResult: NavigationActionResult? = null,
    val metrics: StudioMetrics = StudioMetrics(),
    val eventHistory: List<StudioEventEntry> = emptyList()
)
