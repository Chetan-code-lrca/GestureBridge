package com.chetan.gesturebridge.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chetan.gesturebridge.R
import com.chetan.gesturebridge.protocol.MalformedPacketType
import com.chetan.gesturebridge.protocol.PacketLogDirection
import com.chetan.gesturebridge.protocol.ProtocolCommand
import com.chetan.gesturebridge.protocol.ProtocolLogEntry
import com.chetan.gesturebridge.protocol.ProtocolStatusCode
import com.chetan.gesturebridge.protocol.TransportConnectionState
import com.chetan.gesturebridge.ui.theme.AccentBlue
import com.chetan.gesturebridge.ui.theme.AccentCyan
import com.chetan.gesturebridge.ui.theme.AccentCyanContainer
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
internal fun VirtualTransportCard(
    connectionState: TransportConnectionState,
    routeGesturesViaTransport: Boolean,
    simulatedDelayMs: Long,
    packetLog: List<ProtocolLogEntry>,
    onToggleConnection: () -> Unit,
    onToggleRouteViaTransport: (Boolean) -> Unit,
    onToggleDelay: () -> Unit,
    onSendCommand: (ProtocolCommand) -> Unit,
    onSendHeartbeat: () -> Unit,
    onSendDuplicate: () -> Unit,
    onSendMalformed: (MalformedPacketType) -> Unit,
    onClearLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = connectionState == TransportConnectionState.CONNECTED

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.proto_card_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.proto_card_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isConnected) StatusReadyContainer else StatusOfflineContainer)
                        .border(
                            1.dp,
                            if (isConnected) StatusReady.copy(alpha = 0.35f) else SurfaceBorderStrong,
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isConnected) R.string.proto_state_connected else R.string.proto_state_disconnected
                        ).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isConnected) StatusReady else StatusOffline
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.proto_route_gestures_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = routeGesturesViaTransport,
                    onCheckedChange = onToggleRouteViaTransport,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AccentCyan,
                        checkedTrackColor = AccentCyanContainer
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransportActionChip(
                    label = stringResource(
                        if (isConnected) R.string.proto_action_disconnect else R.string.proto_action_connect
                    ),
                    onClick = onToggleConnection
                )
                TransportActionChip(
                    label = stringResource(R.string.proto_delay_format, simulatedDelayMs),
                    onClick = onToggleDelay,
                    highlighted = simulatedDelayMs > 0L
                )
                TransportActionChip(
                    label = stringResource(R.string.proto_action_heartbeat),
                    onClick = onSendHeartbeat
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.proto_commands_label),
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
                ProtocolCommand.entries.forEach { command ->
                    TransportActionChip(
                        label = command.name,
                        onClick = { onSendCommand(command) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.proto_faults_label),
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
                TransportActionChip(
                    label = stringResource(R.string.proto_fault_duplicate),
                    onClick = onSendDuplicate
                )
                MalformedPacketType.entries.forEach { fault ->
                    TransportActionChip(
                        label = fault.label,
                        onClick = { onSendMalformed(fault) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.proto_log_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
                OutlinedButton(
                    onClick = onClearLog,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SurfaceBorderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = SurfaceCardElevated,
                        contentColor = TextSecondary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.proto_log_clear),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            if (packetLog.isEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.proto_log_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                packetLog.take(10).forEachIndexed { index, entry ->
                    val dotColor = when {
                        entry.direction == PacketLogDirection.SYSTEM -> AccentBlue
                        entry.direction == PacketLogDirection.TX_DEVICE -> AccentCyan
                        entry.statusCode == ProtocolStatusCode.OK -> StatusReady
                        else -> StatusWarningAmber
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (entry.rawHex.isNotEmpty()) {
                                Text(
                                    text = entry.rawHex,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%s · %d ms",
                                    entry.direction.name,
                                    entry.timestampMs
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                    if (index < minOf(packetLog.lastIndex, 9)) {
                        HorizontalDivider(color = SurfaceBorder, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportActionChip(
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) AccentCyanContainer else SurfaceCardElevated,
        border = BorderStroke(
            1.dp,
            if (highlighted) AccentCyan.copy(alpha = 0.5f) else SurfaceBorderStrong
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) AccentCyan else TextPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
