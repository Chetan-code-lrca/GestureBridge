package com.chetan.gesturebridge.studio

import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.gesture.ContactState
import com.chetan.gesturebridge.gesture.ElectrodeGestureRecognizer
import com.chetan.gesturebridge.gesture.ElectrodeInputEvent
import com.chetan.gesturebridge.gesture.ElectrodeLayout
import com.chetan.gesturebridge.gesture.ElectrodeState
import com.chetan.gesturebridge.gesture.GestureDispatchOutcome
import com.chetan.gesturebridge.gesture.GestureRecognitionConfig
import com.chetan.gesturebridge.gesture.GestureRecognitionResult
import com.chetan.gesturebridge.gesture.GestureSource
import com.chetan.gesturebridge.gesture.GestureToNavigationBridge
import com.chetan.gesturebridge.gesture.PositionGestureRecognizer
import com.chetan.gesturebridge.gesture.PositionInputEvent
import com.chetan.gesturebridge.gesture.toNavigationAction
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionResult
import com.chetan.gesturebridge.navigation.toProtocolCommand
import com.chetan.gesturebridge.protocol.VirtualEsp32Transport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * Pure Kotlin state controller for the debug-only Virtual Sensor Studio.
 *
 * Reuses the existing [PositionGestureRecognizer], [ElectrodeGestureRecognizer],
 * and [GestureToNavigationBridge] without duplicating recognition or global-action logic.
 * Contains no Compose dependencies so it is fully unit-testable on the JVM.
 */
class VirtualSensorStudioController(
    private val config: GestureRecognitionConfig = GestureRecognitionConfig(),
    private val liveBridge: GestureToNavigationBridge? = null,
    private val virtualTransport: VirtualEsp32Transport? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val nanoClock: () -> Long = { System.nanoTime() },
    private val maxHistorySize: Int = DEFAULT_MAX_HISTORY_SIZE
) {
    init {
        require(maxHistorySize > 0) { "maxHistorySize must be > 0, was $maxHistorySize" }
    }

    private var positionRecognizer = PositionGestureRecognizer(config)
    private var electrodeRecognizer = ElectrodeGestureRecognizer(
        layout = ElectrodePreset.DUAL_AXIS_5.layout,
        config = config
    )
    private var lastIssuedTimestampMs: Long = 0L
    private var sequenceCounter: Long = 0L

    private val _state = MutableStateFlow(VirtualSensorStudioState())
    val state: StateFlow<VirtualSensorStudioState> = _state.asStateFlow()

    fun currentElectrodeLayout(): ElectrodeLayout = electrodeRecognizer.layout

    fun updateAccessibilityState(accessibilityState: AccessibilityServiceState) {
        _state.update { it.copy(accessibilityState = accessibilityState) }
    }

    fun requestLiveMode() {
        _state.update { current ->
            if (current.mode == StudioMode.LIVE) {
                current
            } else {
                current.copy(showLiveModeConfirmation = true)
            }
        }
    }

    fun confirmLiveMode() {
        _state.update {
            it.copy(
                mode = StudioMode.LIVE,
                showLiveModeConfirmation = false
            )
        }
    }

    fun dismissLiveModeConfirmation() {
        _state.update { it.copy(showLiveModeConfirmation = false) }
    }

    fun switchToSimulationMode() {
        _state.update {
            it.copy(
                mode = StudioMode.SIMULATION,
                showLiveModeConfirmation = false
            )
        }
    }

    fun setRouteViaVirtualTransport(enabled: Boolean) {
        _state.update { it.copy(routeViaVirtualTransport = enabled) }
    }

    fun onSelectElectrodePreset(preset: ElectrodePreset) {
        positionRecognizer.reset()
        electrodeRecognizer = ElectrodeGestureRecognizer(preset.layout, config)
        _state.update {
            it.copy(
                electrodePreset = preset,
                activeElectrodeIds = emptySet(),
                inProgressStatus = null
            )
        }
    }

    /**
     * Converts raw pixel coordinates into normalized `[0f, 1f]` values and feeds
     * the resulting [PositionInputEvent] into [PositionGestureRecognizer].
     */
    fun onTouchEvent(
        rawX: Float,
        rawY: Float,
        widthPx: Float,
        heightPx: Float,
        contactState: ContactState
    ) {
        val normX = normalizeCoordinate(rawX, widthPx)
        val normY = normalizeCoordinate(rawY, heightPx)
        val event = PositionInputEvent(
            timestampMs = nextMonotonicTimestampMs(),
            x = normX,
            y = normY,
            contactState = contactState
        )
        onPositionEvent(event)
    }

    /**
     * Feeds a pre-normalized [PositionInputEvent] into [PositionGestureRecognizer].
     */
    fun onPositionEvent(event: PositionInputEvent) {
        if (event.timestampMs > lastIssuedTimestampMs) {
            lastIssuedTimestampMs = event.timestampMs
        }
        val startNanos = nanoClock()
        val recognitionResult = positionRecognizer.process(event)
        val elapsedNanos = (nanoClock() - startNanos).coerceAtLeast(0L)

        val mappedAction = (recognitionResult as? GestureRecognitionResult.Recognized)
            ?.gesture
            ?.toNavigationAction()
        val dispatchResult = dispatchIfLive(recognitionResult)

        val summary = String.format(
            Locale.US,
            "%s (%.2f, %.2f)",
            event.contactState.name,
            event.x,
            event.y
        )

        _state.update { current ->
            val updatedTrail = when (event.contactState) {
                ContactState.DOWN -> listOf(event.x to event.y)
                ContactState.MOVE -> (current.strokePreviewPoints + (event.x to event.y)).takeLast(MAX_TRAIL_POINTS)
                ContactState.UP -> current.strokePreviewPoints + (event.x to event.y)
                ContactState.CANCEL -> emptyList()
            }
            val inProgress = when (event.contactState) {
                ContactState.DOWN, ContactState.MOVE -> "Tracking touch stroke (${updatedTrail.size} pts)"
                ContactState.UP, ContactState.CANCEL -> null
            }

            applyOutcome(
                current = current.copy(
                    lastX = event.x,
                    lastY = event.y,
                    contactState = event.contactState,
                    strokePreviewPoints = updatedTrail,
                    inProgressStatus = inProgress
                ),
                timestampMs = event.timestampMs,
                source = GestureSource.POSITION,
                inputSummary = summary,
                recognitionResult = recognitionResult,
                mappedAction = mappedAction,
                dispatchResult = dispatchResult,
                elapsedNanos = elapsedNanos
            )
        }
    }

    fun onCancelTouchStroke() {
        val current = _state.value
        val x = current.lastX ?: 0.5f
        val y = current.lastY ?: 0.5f
        onPositionEvent(
            PositionInputEvent(
                timestampMs = nextMonotonicTimestampMs(),
                x = x,
                y = y,
                contactState = ContactState.CANCEL
            )
        )
    }

    /**
     * Plays a batch of synthetic [PositionInputEvent] samples sequentially.
     */
    fun runSyntheticPositionSequence(events: List<PositionInputEvent>) {
        if (events.isEmpty()) return
        val baseOffset = (nextMonotonicTimestampMs() + SYNTHETIC_GAP_MS) - events.first().timestampMs
        events.forEach { sample ->
            val shifted = sample.copy(timestampMs = (sample.timestampMs + baseOffset).coerceAtLeast(0L))
            onPositionEvent(shifted)
        }
    }

    fun onElectrodeActivated(electrodeId: Int) {
        onElectrodeEvent(
            ElectrodeInputEvent(
                timestampMs = nextMonotonicTimestampMs(),
                electrodeId = electrodeId,
                state = ElectrodeState.ACTIVATED
            )
        )
    }

    fun onElectrodeReleased(electrodeId: Int) {
        onElectrodeEvent(
            ElectrodeInputEvent(
                timestampMs = nextMonotonicTimestampMs(),
                electrodeId = electrodeId,
                state = ElectrodeState.RELEASED
            )
        )
    }

    fun onElectrodeEvent(event: ElectrodeInputEvent) {
        if (event.timestampMs > lastIssuedTimestampMs) {
            lastIssuedTimestampMs = event.timestampMs
        }
        val startNanos = nanoClock()
        val recognitionResult = electrodeRecognizer.process(event)
        val elapsedNanos = (nanoClock() - startNanos).coerceAtLeast(0L)

        val mappedAction = (recognitionResult as? GestureRecognitionResult.Recognized)
            ?.gesture
            ?.toNavigationAction()
        val dispatchResult = dispatchIfLive(recognitionResult)

        _state.update { current ->
            val updatedActive = when (event.state) {
                ElectrodeState.ACTIVATED -> current.activeElectrodeIds + event.electrodeId
                ElectrodeState.RELEASED -> current.activeElectrodeIds - event.electrodeId
            }
            val inProgress = if (updatedActive.isNotEmpty()) {
                "Active pads: ${updatedActive.sorted().joinToString { "E$it" }}"
            } else {
                null
            }
            applyOutcome(
                current = current.copy(
                    activeElectrodeIds = updatedActive,
                    inProgressStatus = inProgress
                ),
                timestampMs = event.timestampMs,
                source = GestureSource.ELECTRODE,
                inputSummary = "E${event.electrodeId} ${event.state.name}",
                recognitionResult = recognitionResult,
                mappedAction = mappedAction,
                dispatchResult = dispatchResult,
                elapsedNanos = elapsedNanos
            )
        }
    }

    fun clearAndReset() {
        positionRecognizer.reset()
        electrodeRecognizer.reset()
        _state.update { current ->
            current.copy(
                lastX = null,
                lastY = null,
                contactState = null,
                strokePreviewPoints = emptyList(),
                inProgressStatus = null,
                activeElectrodeIds = emptySet(),
                lastResult = null,
                lastMappedAction = null,
                lastDispatchResult = null,
                metrics = StudioMetrics(),
                eventHistory = emptyList()
            )
        }
    }

    private fun dispatchIfLive(result: GestureRecognitionResult): NavigationActionResult? {
        if (result !is GestureRecognitionResult.Recognized) return null
        val action = result.gesture.toNavigationAction()

        if (_state.value.routeViaVirtualTransport && virtualTransport != null) {
            val sent = virtualTransport.sendCommand(action.toProtocolCommand())
            if (_state.value.mode != StudioMode.LIVE) return null
            return if (sent) {
                NavigationActionResult.Accepted(action)
            } else {
                NavigationActionResult.ServiceDisconnected(action)
            }
        }

        if (_state.value.mode != StudioMode.LIVE) return null
        val bridge = liveBridge ?: return NavigationActionResult.ServiceUnavailable(action)
        return when (val outcome = bridge.handleRecognition(result)) {
            is GestureDispatchOutcome.Dispatched -> outcome.actionResult
            is GestureDispatchOutcome.NotDispatched -> null
        }
    }

    private fun applyOutcome(
        current: VirtualSensorStudioState,
        timestampMs: Long,
        source: GestureSource,
        inputSummary: String,
        recognitionResult: GestureRecognitionResult,
        mappedAction: NavigationAction?,
        dispatchResult: NavigationActionResult?,
        elapsedNanos: Long
    ): VirtualSensorStudioState {
        val m = current.metrics
        val updatedMetrics = m.copy(
            totalInputEvents = m.totalInputEvents + 1,
            recognizedCount = m.recognizedCount + if (recognitionResult is GestureRecognitionResult.Recognized) 1 else 0,
            rejectedCount = m.rejectedCount + if (recognitionResult is GestureRecognitionResult.Rejected) 1 else 0,
            unsupportedCount = m.unsupportedCount + if (recognitionResult is GestureRecognitionResult.Unsupported) 1 else 0,
            totalProcessingNanos = m.totalProcessingNanos + elapsedNanos
        )

        val entry = StudioEventEntry(
            sequenceNumber = ++sequenceCounter,
            timestampMs = timestampMs,
            source = source,
            inputSummary = inputSummary,
            recognitionResult = recognitionResult,
            mappedAction = mappedAction,
            mode = current.mode,
            dispatchResult = dispatchResult
        )
        val updatedHistory = (listOf(entry) + current.eventHistory).take(maxHistorySize)

        val isTerminalOutcome = recognitionResult !is GestureRecognitionResult.None
        return current.copy(
            lastResult = if (isTerminalOutcome) recognitionResult else current.lastResult,
            lastMappedAction = if (isTerminalOutcome) mappedAction else current.lastMappedAction,
            lastDispatchResult = if (isTerminalOutcome) dispatchResult else current.lastDispatchResult,
            metrics = updatedMetrics,
            eventHistory = updatedHistory
        )
    }

    private fun nextMonotonicTimestampMs(): Long {
        val now = clockMs().coerceAtLeast(0L)
        val next = if (now < lastIssuedTimestampMs) lastIssuedTimestampMs else now
        lastIssuedTimestampMs = next
        return next
    }

    companion object {
        const val DEFAULT_MAX_HISTORY_SIZE: Int = 40
        private const val MAX_TRAIL_POINTS: Int = 64
        private const val SYNTHETIC_GAP_MS: Long = 500L

        /**
         * Normalizes a raw pixel coordinate to `[0f, 1f]`.
         * Returns `0f` if dimension is non-positive or any input is non-finite.
         */
        fun normalizeCoordinate(value: Float, dimensionPx: Float): Float {
            if (!value.isFinite() || !dimensionPx.isFinite() || dimensionPx <= 0f) {
                return 0f
            }
            return (value / dimensionPx).coerceIn(0f, 1f)
        }
    }
}
