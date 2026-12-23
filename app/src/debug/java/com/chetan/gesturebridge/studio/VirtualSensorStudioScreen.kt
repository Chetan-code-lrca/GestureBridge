package com.chetan.gesturebridge.studio

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chetan.gesturebridge.R
import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.accessibility.AccessibilityServiceStatus
import com.chetan.gesturebridge.accessibility.resolveAccessibilityServiceState
import com.chetan.gesturebridge.gesture.ContactState
import com.chetan.gesturebridge.gesture.GestureRecognitionResult
import com.chetan.gesturebridge.gesture.GestureSimulator
import com.chetan.gesturebridge.gesture.GestureToNavigationBridge
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionCommandAdapter
import com.chetan.gesturebridge.navigation.NavigationActionDispatcher
import com.chetan.gesturebridge.navigation.NavigationActionResult
import com.chetan.gesturebridge.protocol.CommandActionHandler
import com.chetan.gesturebridge.protocol.CommandExecutionOutcome
import com.chetan.gesturebridge.protocol.ProtocolCodec
import com.chetan.gesturebridge.protocol.ProtocolCommandProcessor
import com.chetan.gesturebridge.protocol.VirtualEsp32Transport
import com.chetan.gesturebridge.ui.theme.AccentBlue
import com.chetan.gesturebridge.ui.theme.AccentCyan
import com.chetan.gesturebridge.ui.theme.AccentCyanContainer
import com.chetan.gesturebridge.ui.theme.CharcoalBackground
import com.chetan.gesturebridge.ui.theme.StatusOffline
import com.chetan.gesturebridge.ui.theme.StatusOfflineContainer
import com.chetan.gesturebridge.ui.theme.StatusReady
import com.chetan.gesturebridge.ui.theme.StatusReadyContainer
import com.chetan.gesturebridge.ui.theme.StatusWarningAmber
import com.chetan.gesturebridge.ui.theme.StatusWarningContainer
import com.chetan.gesturebridge.ui.theme.SurfaceBorder
import com.chetan.gesturebridge.ui.theme.SurfaceBorderStrong
import com.chetan.gesturebridge.ui.theme.SurfaceCard
import com.chetan.gesturebridge.ui.theme.SurfaceCardElevated
import com.chetan.gesturebridge.ui.theme.TextPrimary
import com.chetan.gesturebridge.ui.theme.TextSecondary
import com.chetan.gesturebridge.ui.theme.TextTertiary
import java.util.Locale

@Composable
internal fun StudioEntryCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.studio_entry_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StudioBadge(
                text = stringResource(R.string.studio_badge_debug),
                textColor = AccentCyan,
                containerColor = AccentCyanContainer,
                borderColor = AccentCyan.copy(alpha = 0.35f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.studio_entry_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.45f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = SurfaceCardElevated,
                contentColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = stringResource(R.string.studio_entry_button),
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

@Composable
fun VirtualSensorStudioScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val appContext = context.applicationContext

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val studioBundle = remember(appContext) {
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceStatus.currentState(appContext) },
            executorHandleProvider = { AccessibilityServiceStatus.currentExecutorHandle() }
        )
        val liveBridge = GestureToNavigationBridge(navigationDispatcher = dispatcher)
        val liveAdapter = NavigationActionCommandAdapter(dispatcher)

        lateinit var controllerRef: VirtualSensorStudioController
        val processor = ProtocolCommandProcessor(
            actionHandler = CommandActionHandler { command ->
                if (controllerRef.state.value.mode == StudioMode.LIVE) {
                    liveAdapter.execute(command)
                } else {
                    CommandExecutionOutcome.ACCEPTED
                }
            }
        )
        val transport = VirtualEsp32Transport(
            clockMs = { SystemClock.elapsedRealtime() },
            scheduler = { delayMs, block ->
                if (delayMs <= 0L) block() else mainHandler.postDelayed(block, delayMs)
            },
            onSessionReset = { processor.resetSession() }
        )
        transport.setIncomingBytesListener { rawBytes ->
            val response = processor.processBytes(rawBytes)
            transport.sendResponse(ProtocolCodec.encode(response))
        }
        controllerRef = VirtualSensorStudioController(
            liveBridge = liveBridge,
            virtualTransport = transport,
            clockMs = { SystemClock.elapsedRealtime() }
        )
        controllerRef to transport
    }
    val controller = studioBundle.first
    val virtualTransport = studioBundle.second

    val isServiceConnected by AccessibilityServiceStatus.isServiceConnected.collectAsState()
    val state by controller.state.collectAsState()
    val transportConnection by virtualTransport.connectionState.collectAsState()
    val transportDelay by virtualTransport.simulatedDelayMs.collectAsState()
    val transportLog by virtualTransport.packetLog.collectAsState()

    DisposableEffect(lifecycleOwner, appContext, isServiceConnected, mainHandler) {
        val refresh = {
            val enabled = AccessibilityServiceStatus.isServiceEnabledInSettings(appContext)
            controller.updateAccessibilityState(
                resolveAccessibilityServiceState(enabled, isServiceConnected)
            )
        }
        refresh()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    if (state.showLiveModeConfirmation) {
        AlertDialog(
            onDismissRequest = controller::dismissLiveModeConfirmation,
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(stringResource(R.string.studio_live_confirm_title)) },
            text = { Text(stringResource(R.string.studio_live_confirm_body)) },
            confirmButton = {
                TextButton(onClick = controller::confirmLiveMode) {
                    Text(stringResource(R.string.studio_live_confirm_action), color = StatusWarningAmber)
                }
            },
            dismissButton = {
                TextButton(onClick = controller::dismissLiveModeConfirmation) {
                    Text(stringResource(R.string.studio_live_cancel_action), color = AccentCyan)
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CharcoalBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                StudioTopBar(onNavigateBack = onNavigateBack)

                ModeSelectorCard(
                    mode = state.mode,
                    accessibilityState = state.accessibilityState,
                    onSelectSimulation = controller::switchToSimulationMode,
                    onRequestLive = controller::requestLiveMode
                )

                TouchSurfaceCard(
                    state = state,
                    onTouchEvent = controller::onTouchEvent,
                    onCancelStroke = controller::onCancelTouchStroke,
                    onPlaySequence = controller::runSyntheticPositionSequence
                )

                ElectrodePanelCard(
                    preset = state.electrodePreset,
                    activeIds = state.activeElectrodeIds,
                    onSelectPreset = controller::onSelectElectrodePreset,
                    onActivated = controller::onElectrodeActivated,
                    onReleased = controller::onElectrodeReleased
                )

                LatestResultCard(state = state)

                VirtualTransportCard(
                    connectionState = transportConnection,
                    routeGesturesViaTransport = state.routeViaVirtualTransport,
                    simulatedDelayMs = transportDelay,
                    packetLog = transportLog,
                    onToggleConnection = {
                        if (transportConnection == com.chetan.gesturebridge.protocol.TransportConnectionState.CONNECTED) {
                            virtualTransport.disconnect()
                        } else {
                            virtualTransport.connect()
                        }
                    },
                    onToggleRouteViaTransport = controller::setRouteViaVirtualTransport,
                    onToggleDelay = {
                        virtualTransport.setSimulatedDelayMs(if (transportDelay == 0L) 150L else 0L)
                    },
                    onSendCommand = virtualTransport::sendCommand,
                    onSendHeartbeat = virtualTransport::sendHeartbeat,
                    onSendDuplicate = virtualTransport::sendDuplicate,
                    onSendMalformed = virtualTransport::sendMalformed,
                    onClearLog = virtualTransport::clearLog
                )

                MetricsCard(metrics = state.metrics)

                EventHistoryCard(
                    history = state.eventHistory,
                    onClear = controller::clearAndReset
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StudioTopBar(onNavigateBack: () -> Unit) {
    val backDesc = stringResource(R.string.studio_back_desc)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, SurfaceBorderStrong, RoundedCornerShape(12.dp))
                .clickable(onClick = onNavigateBack, role = Role.Button)
                .semantics {
                    contentDescription = backDesc
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_nav_back),
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.studio_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
            }
            Text(
                text = stringResource(R.string.studio_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        StudioBadge(
            text = stringResource(R.string.studio_badge_debug),
            textColor = AccentCyan,
            containerColor = AccentCyanContainer,
            borderColor = AccentCyan.copy(alpha = 0.35f)
        )
    }
}

@Composable
private fun ModeSelectorCard(
    mode: StudioMode,
    accessibilityState: AccessibilityServiceState,
    onSelectSimulation: () -> Unit,
    onRequestLive: () -> Unit
) {
    val serviceBadge = when (accessibilityState) {
        AccessibilityServiceState.CONNECTED_READY -> Triple(
            stringResource(R.string.accessibility_badge_ready),
            StatusReady,
            StatusReadyContainer
        )
        AccessibilityServiceState.ENABLED_NOT_CONNECTED -> Triple(
            stringResource(R.string.accessibility_badge_waiting),
            AccentCyan,
            AccentCyanContainer
        )
        AccessibilityServiceState.DISABLED -> Triple(
            stringResource(R.string.accessibility_badge_off),
            StatusWarningAmber,
            StatusWarningContainer
        )
        AccessibilityServiceState.UNAVAILABLE -> Triple(
            stringResource(R.string.accessibility_badge_unavailable),
            StatusOffline,
            StatusOfflineContainer
        )
    }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.studio_mode_title),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            StudioBadge(
                text = serviceBadge.first,
                textColor = serviceBadge.second,
                containerColor = serviceBadge.third,
                borderColor = serviceBadge.second.copy(alpha = 0.3f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModeChipButton(
                label = stringResource(R.string.studio_mode_simulation),
                selected = mode == StudioMode.SIMULATION,
                accentColor = AccentCyan,
                containerColor = AccentCyanContainer,
                onClick = onSelectSimulation,
                modifier = Modifier.weight(1f)
            )
            ModeChipButton(
                label = stringResource(R.string.studio_mode_live),
                selected = mode == StudioMode.LIVE,
                accentColor = StatusWarningAmber,
                containerColor = StatusWarningContainer,
                onClick = onRequestLive,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(
                if (mode == StudioMode.SIMULATION) {
                    R.string.studio_mode_simulation_note
                } else {
                    R.string.studio_mode_live_note
                }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
    }
}

@Composable
private fun ModeChipButton(
    label: String,
    selected: Boolean,
    accentColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) containerColor else SurfaceCardElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accentColor.copy(alpha = 0.6f) else SurfaceBorderStrong
        ),
        modifier = modifier.heightIn(min = 44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) accentColor else TextSecondary
            )
        }
    }
}

@Composable
private fun TouchSurfaceCard(
    state: VirtualSensorStudioState,
    onTouchEvent: (Float, Float, Float, Float, ContactState) -> Unit,
    onCancelStroke: () -> Unit,
    onPlaySequence: (List<com.chetan.gesturebridge.gesture.PositionInputEvent>) -> Unit
) {
    val sizeRef = remember { object { var size = IntSize.Zero } }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.studio_touch_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.studio_touch_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CharcoalBackground)
                .border(1.dp, SurfaceBorderStrong, RoundedCornerShape(16.dp))
                .onSizeChanged { sizeRef.size = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = sizeRef.size.width.toFloat().coerceAtLeast(1f)
                        val h = sizeRef.size.height.toFloat().coerceAtLeast(1f)
                        down.consume()
                        onTouchEvent(down.position.x, down.position.y, w, h, ContactState.DOWN)

                        var cancelled = false
                        var lastPos = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                cancelled = true
                                break
                            }
                            lastPos = change.position
                            if (event.type == PointerEventType.Move && change.pressed) {
                                change.consume()
                                onTouchEvent(change.position.x, change.position.y, w, h, ContactState.MOVE)
                            } else if (!change.pressed) {
                                change.consume()
                                break
                            }
                        }

                        onTouchEvent(
                            lastPos.x,
                            lastPos.y,
                            w,
                            h,
                            if (cancelled) ContactState.CANCEL else ContactState.UP
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridColor = SurfaceBorder.copy(alpha = 0.7f)
                for (i in 1..3) {
                    val gx = size.width * (i / 4f)
                    val gy = size.height * (i / 4f)
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                }

                val pts = state.strokePreviewPoints
                if (pts.size >= 2) {
                    val path = Path().apply {
                        moveTo(pts.first().first * size.width, pts.first().second * size.height)
                        pts.drop(1).forEach { (nx, ny) ->
                            lineTo(nx * size.width, ny * size.height)
                        }
                    }
                    drawPath(
                        path = path,
                        color = AccentCyan,
                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                pts.lastOrNull()?.let { (nx, ny) ->
                    drawCircle(
                        color = AccentCyan,
                        radius = 12f,
                        center = Offset(nx * size.width, ny * size.height)
                    )
                }
            }

            if (state.strokePreviewPoints.isEmpty()) {
                Text(
                    text = stringResource(R.string.studio_touch_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.lastX != null && state.lastY != null) {
                    stringResource(R.string.studio_touch_position_format, state.lastX, state.lastY)
                } else {
                    stringResource(R.string.studio_touch_reset_position)
                },
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = TextSecondary
            )
            Text(
                text = stringResource(
                    R.string.studio_touch_contact_format,
                    state.contactState?.name ?: stringResource(R.string.studio_touch_tracking_none)
                ),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }

        if (state.inProgressStatus != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = state.inProgressStatus,
                style = MaterialTheme.typography.bodySmall,
                color = AccentCyan
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.studio_touch_quick_title),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickChip(stringResource(R.string.studio_preset_swipe_left)) {
                onPlaySequence(GestureSimulator.swipeLeft())
            }
            QuickChip(stringResource(R.string.studio_preset_swipe_right)) {
                onPlaySequence(GestureSimulator.swipeRight())
            }
            QuickChip(stringResource(R.string.studio_preset_swipe_up)) {
                onPlaySequence(GestureSimulator.swipeUp())
            }
            QuickChip(stringResource(R.string.studio_preset_double_tap)) {
                onPlaySequence(GestureSimulator.doubleTap())
            }
            QuickChip(stringResource(R.string.studio_touch_cancel_stroke), onClick = onCancelStroke)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElectrodePanelCard(
    preset: ElectrodePreset,
    activeIds: Set<Int>,
    onSelectPreset: (ElectrodePreset) -> Unit,
    onActivated: (Int) -> Unit,
    onReleased: (Int) -> Unit
) {
    val layout = preset.layout
    val supported = layout.supportedGestures()
    val unsupported = layout.unsupportedGestures().keys

    StudioCard {
        Text(
            text = stringResource(R.string.studio_electrode_title),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        Text(
            text = stringResource(R.string.studio_electrode_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ElectrodePreset.entries.forEach { option ->
                val isSelected = option == preset
                Surface(
                    onClick = { onSelectPreset(option) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) AccentCyanContainer else SurfaceCardElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AccentCyan.copy(alpha = 0.5f) else SurfaceBorderStrong
                    )
                ) {
                    Text(
                        text = option.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) AccentCyan else TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(
                R.string.studio_electrode_supported_format,
                if (supported.isEmpty()) stringResource(R.string.studio_none_label)
                else supported.joinToString { it.name }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (supported.isEmpty()) TextTertiary else StatusReady
        )
        if (unsupported.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.studio_electrode_unsupported_format,
                    unsupported.joinToString { it.name }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = StatusWarningAmber
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (layout.horizontalAxisIds.isNotEmpty()) {
            Text(
                text = stringResource(R.string.studio_electrode_horizontal_label),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                layout.horizontalAxisIds.forEach { id ->
                    ElectrodePad(
                        id = id,
                        active = id in activeIds,
                        onActivated = { onActivated(id) },
                        onReleased = { onReleased(id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (layout.verticalAxisIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.studio_electrode_vertical_label),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                layout.verticalAxisIds.forEach { id ->
                    ElectrodePad(
                        id = id,
                        active = id in activeIds,
                        onActivated = { onActivated(id) },
                        onReleased = { onReleased(id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        val standaloneTaps = layout.tapElectrodeIds -
            layout.horizontalAxisIds.toSet() -
            layout.verticalAxisIds.toSet()
        if (standaloneTaps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.studio_electrode_tap_label),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                standaloneTaps.sorted().forEach { id ->
                    ElectrodePad(
                        id = id,
                        active = id in activeIds,
                        onActivated = { onActivated(id) },
                        onReleased = { onReleased(id) },
                        modifier = Modifier.width(88.dp)
                    )
                }
            }
        }

        if (layout.supportedGestures().isEmpty()) {
            Text(
                text = stringResource(R.string.studio_electrode_empty_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
    }
}

@Composable
private fun ElectrodePad(
    id: Int,
    active: Boolean,
    onActivated: () -> Unit,
    onReleased: () -> Unit,
    modifier: Modifier = Modifier
) {
    val padLabel = stringResource(R.string.studio_electrode_pad_format, id)
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) AccentCyanContainer else SurfaceCardElevated)
            .border(
                width = 1.dp,
                color = if (active) AccentCyan else SurfaceBorderStrong,
                shape = RoundedCornerShape(12.dp)
            )
            .semantics {
                role = Role.Button
                contentDescription = padLabel
            }
            .pointerInput(id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onActivated()
                    waitForUpOrCancellation()
                    onReleased()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = padLabel,
            style = MaterialTheme.typography.titleSmall,
            color = if (active) AccentCyan else TextPrimary
        )
    }
}

@Composable
private fun LatestResultCard(state: VirtualSensorStudioState) {
    val result = state.lastResult

    StudioCard {
        Text(
            text = stringResource(R.string.studio_result_title),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        when (result) {
            null -> Text(
                text = stringResource(R.string.studio_result_empty),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )

            is GestureRecognitionResult.Recognized -> {
                Text(
                    text = stringResource(R.string.studio_result_gesture_format, result.gesture.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusReady
                )
                state.lastMappedAction?.let { action ->
                    Text(
                        text = stringResource(R.string.studio_result_action_format, action.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.studio_result_timestamp_format, result.timestampMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (state.mode == StudioMode.LIVE && state.lastDispatchResult != null) {
                        stringResource(
                            R.string.studio_result_dispatch_format,
                            formatDispatchResult(state.lastDispatchResult)
                        )
                    } else {
                        stringResource(R.string.studio_result_simulation_only)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.lastDispatchResult is NavigationActionResult.Accepted) {
                        StatusReady
                    } else {
                        AccentCyan
                    }
                )
            }

            is GestureRecognitionResult.Rejected -> {
                Text(
                    text = stringResource(R.string.studio_result_reason_format, result.reason.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusWarningAmber
                )
                Text(
                    text = stringResource(R.string.studio_result_timestamp_format, result.timestampMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            is GestureRecognitionResult.Unsupported -> {
                Text(
                    text = stringResource(R.string.studio_result_reason_format, result.reason),
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentBlue
                )
                Text(
                    text = stringResource(R.string.studio_result_timestamp_format, result.timestampMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            GestureRecognitionResult.None -> Unit
        }
    }
}

@Composable
private fun MetricsCard(metrics: StudioMetrics) {
    StudioCard {
        Text(
            text = stringResource(R.string.studio_metrics_title),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        Text(
            text = stringResource(R.string.studio_metrics_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.studio_metric_events),
                value = metrics.totalInputEvents.toString(),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.studio_metric_recognized),
                value = metrics.recognizedCount.toString(),
                valueColor = StatusReady,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.studio_metric_rejected),
                value = metrics.rejectedCount.toString(),
                valueColor = StatusWarningAmber,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.studio_metric_unsupported),
                value = metrics.unsupportedCount.toString(),
                valueColor = AccentBlue,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.studio_metric_rate),
                value = stringResource(R.string.studio_metric_rate_format, metrics.recognitionRatePercent),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.studio_metric_avg_time),
                value = stringResource(R.string.studio_metric_micros_format, metrics.averageProcessingMicros),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TextPrimary
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCardElevated)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontFamily = FontFamily.Monospace,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EventHistoryCard(
    history: List<StudioEventEntry>,
    onClear: () -> Unit
) {
    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.studio_history_title),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onClear,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, SurfaceBorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SurfaceCardElevated,
                    contentColor = TextSecondary
                )
            ) {
                Text(
                    text = stringResource(R.string.studio_history_clear),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        if (history.isEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.studio_history_empty),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        } else {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = pluralStringResource(
                    R.plurals.studio_history_limit_note,
                    history.size,
                    history.size,
                    VirtualSensorStudioController.DEFAULT_MAX_HISTORY_SIZE
                ),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
            Spacer(modifier = Modifier.height(8.dp))
            history.take(15).forEachIndexed { index, entry ->
                val badgeColor = when (entry.recognitionResult) {
                    is GestureRecognitionResult.Recognized -> StatusReady
                    is GestureRecognitionResult.Rejected -> StatusWarningAmber
                    is GestureRecognitionResult.Unsupported -> AccentBlue
                    GestureRecognitionResult.None -> TextTertiary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${entry.inputSummary} · ${formatResultSummary(entry.recognitionResult)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detail = buildString {
                            append(String.format(Locale.US, "%s · %d ms", entry.source.name, entry.timestampMs))
                            if (entry.mappedAction != null) {
                                append(" · → ${entry.mappedAction.name}")
                            }
                            if (entry.dispatchResult != null) {
                                append(" · [${formatDispatchResult(entry.dispatchResult)}]")
                            }
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (index < minOf(history.lastIndex, 14)) {
                    HorizontalDivider(color = SurfaceBorder, thickness = 1.dp)
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = SurfaceCardElevated,
        border = BorderStroke(1.dp, SurfaceBorderStrong)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun StudioCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun StudioBadge(
    text: String,
    textColor: Color,
    containerColor: Color,
    borderColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1
        )
    }
}

private fun formatResultSummary(result: GestureRecognitionResult): String = when (result) {
    is GestureRecognitionResult.Recognized -> result.gesture.name
    is GestureRecognitionResult.Rejected -> "Rejected: ${result.reason.name}"
    is GestureRecognitionResult.Unsupported -> "Unsupported"
    GestureRecognitionResult.None -> "No gesture yet"
}

private fun formatDispatchResult(result: NavigationActionResult): String = when (result) {
    is NavigationActionResult.Accepted -> "Accepted (${result.action.name})"
    is NavigationActionResult.Rejected -> "Rejected (${result.action.name})"
    is NavigationActionResult.ServiceDisabled -> "Service disabled"
    is NavigationActionResult.ServiceNotConnected -> "Service not connected"
    is NavigationActionResult.ServiceUnavailable -> "Service unavailable"
    is NavigationActionResult.ServiceDisconnected -> "Service disconnected"
    is NavigationActionResult.Debounced -> "Debounced"
    is NavigationActionResult.Error -> "Error"
}
