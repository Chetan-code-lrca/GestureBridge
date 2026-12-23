package com.chetan.gesturebridge

import androidx.compose.runtime.Composable
import com.chetan.gesturebridge.ui.dashboard.GestureBridgeDashboard

/**
 * Release build app host. Development-only Virtual Sensor Studio is excluded from release builds.
 */
@Composable
fun GestureBridgeAppHost() {
    GestureBridgeDashboard()
}
