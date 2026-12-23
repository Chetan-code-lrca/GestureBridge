package com.chetan.gesturebridge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.chetan.gesturebridge.studio.StudioEntryCard
import com.chetan.gesturebridge.studio.VirtualSensorStudioScreen
import com.chetan.gesturebridge.ui.dashboard.GestureBridgeDashboard

/**
 * Debug build app host exposing the development-only Virtual Sensor Studio.
 */
@Composable
fun GestureBridgeAppHost() {
    var showVirtualStudio by remember { mutableStateOf(false) }

    if (showVirtualStudio) {
        VirtualSensorStudioScreen(
            onNavigateBack = { showVirtualStudio = false }
        )
    } else {
        GestureBridgeDashboard(
            debugSlot = {
                StudioEntryCard(onClick = { showVirtualStudio = true })
            }
        )
    }
}
