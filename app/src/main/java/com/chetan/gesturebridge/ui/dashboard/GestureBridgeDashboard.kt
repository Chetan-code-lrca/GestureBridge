package com.chetan.gesturebridge.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chetan.gesturebridge.R
import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.accessibility.AccessibilityServiceStatus
import com.chetan.gesturebridge.accessibility.resolveAccessibilityServiceState
import com.chetan.gesturebridge.navigation.AndroidNavigationActionController
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionResult
import com.chetan.gesturebridge.ui.theme.AccentBlue
import com.chetan.gesturebridge.ui.theme.AccentBlueContainer
import com.chetan.gesturebridge.ui.theme.AccentCyan
import com.chetan.gesturebridge.ui.theme.AccentCyanContainer
import com.chetan.gesturebridge.ui.theme.AccentIndigo
import com.chetan.gesturebridge.ui.theme.AccentIndigoContainer
import com.chetan.gesturebridge.ui.theme.AccentTeal
import com.chetan.gesturebridge.ui.theme.AccentTealContainer
import com.chetan.gesturebridge.ui.theme.CharcoalBackground
import com.chetan.gesturebridge.ui.theme.GestureBridgeTheme
import com.chetan.gesturebridge.ui.theme.TextTertiary

private val dashboardNavigationControls = listOf(
    NavigationControlItem(
        action = NavigationAction.BACK,
        labelRes = R.string.nav_back,
        iconRes = R.drawable.ic_nav_back,
        contentDescriptionRes = R.string.nav_back_desc,
        accentColor = AccentCyan,
        containerColor = AccentCyanContainer
    ),
    NavigationControlItem(
        action = NavigationAction.HOME,
        labelRes = R.string.nav_home,
        iconRes = R.drawable.ic_nav_home,
        contentDescriptionRes = R.string.nav_home_desc,
        accentColor = AccentBlue,
        containerColor = AccentBlueContainer
    ),
    NavigationControlItem(
        action = NavigationAction.RECENTS,
        labelRes = R.string.nav_recents,
        iconRes = R.drawable.ic_nav_recents,
        contentDescriptionRes = R.string.nav_recents_desc,
        accentColor = AccentTeal,
        containerColor = AccentTealContainer
    ),
    NavigationControlItem(
        action = NavigationAction.SCREENSHOT,
        labelRes = R.string.nav_screenshot,
        iconRes = R.drawable.ic_nav_screenshot,
        contentDescriptionRes = R.string.nav_screenshot_desc,
        accentColor = AccentIndigo,
        containerColor = AccentIndigoContainer
    )
)

private val plannedGestureMappings = listOf(
    GestureMappingItem(
        gestureLabelRes = R.string.gesture_swipe_left,
        actionLabelRes = R.string.nav_back,
        gestureIconRes = R.drawable.ic_gesture_swipe_left,
        accentColor = AccentCyan,
        containerColor = AccentCyanContainer
    ),
    GestureMappingItem(
        gestureLabelRes = R.string.gesture_swipe_right,
        actionLabelRes = R.string.nav_recents,
        gestureIconRes = R.drawable.ic_gesture_swipe_right,
        accentColor = AccentTeal,
        containerColor = AccentTealContainer
    ),
    GestureMappingItem(
        gestureLabelRes = R.string.gesture_swipe_up,
        actionLabelRes = R.string.nav_home,
        gestureIconRes = R.drawable.ic_gesture_swipe_up,
        accentColor = AccentBlue,
        containerColor = AccentBlueContainer
    ),
    GestureMappingItem(
        gestureLabelRes = R.string.gesture_double_tap,
        actionLabelRes = R.string.nav_screenshot,
        gestureIconRes = R.drawable.ic_gesture_double_tap,
        accentColor = AccentIndigo,
        containerColor = AccentIndigoContainer
    )
)

@Composable
fun GestureBridgeDashboard(
    modifier: Modifier = Modifier,
    debugSlot: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val actionController = remember(context) {
        AndroidNavigationActionController(context)
    }
    val isServiceConnected by AccessibilityServiceStatus.isServiceConnected.collectAsState()
    var isEnabledInSettings by remember {
        mutableStateOf(AccessibilityServiceStatus.isServiceEnabledInSettings(context))
    }
    var settingsLaunchFailed by remember { mutableStateOf(false) }
    var lastActionResult by remember { mutableStateOf<NavigationActionResult?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isEnabledInSettings = AccessibilityServiceStatus.isServiceEnabledInSettings(context)
                settingsLaunchFailed = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val accessibilityState = resolveAccessibilityServiceState(
        isEnabledInSettings = isEnabledInSettings,
        isServiceConnected = isServiceConnected
    )

    GestureBridgeDashboardContent(
        accessibilityState = accessibilityState,
        settingsLaunchFailed = settingsLaunchFailed,
        lastActionResult = lastActionResult,
        onNavigationAction = { action ->
            actionController.execute(action) { result ->
                if (result !is NavigationActionResult.Debounced) {
                    lastActionResult = result
                }
            }
        },
        onConfigureAccessibility = {
            settingsLaunchFailed = !AccessibilityServiceStatus.openAccessibilitySettings(context)
        },
        debugSlot = debugSlot,
        modifier = modifier
    )
}

@Composable
internal fun GestureBridgeDashboardContent(
    accessibilityState: AccessibilityServiceState,
    settingsLaunchFailed: Boolean,
    lastActionResult: NavigationActionResult?,
    onNavigationAction: (NavigationAction) -> Unit,
    onConfigureAccessibility: () -> Unit,
    modifier: Modifier = Modifier,
    debugSlot: (@Composable () -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    val navigationEnabled = accessibilityState == AccessibilityServiceState.CONNECTED_READY
    val accessibilityBadgeRes = when (accessibilityState) {
        AccessibilityServiceState.DISABLED -> R.string.accessibility_badge_off
        AccessibilityServiceState.ENABLED_NOT_CONNECTED -> R.string.accessibility_badge_waiting
        AccessibilityServiceState.CONNECTED_READY -> R.string.accessibility_badge_ready
        AccessibilityServiceState.UNAVAILABLE -> R.string.accessibility_badge_unavailable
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
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                DashboardHeader()

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.device_section_title),
                        badgeText = stringResource(R.string.badge_coming_soon)
                    )
                    DeviceConnectionCard()
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.nav_section_title),
                        badgeText = stringResource(
                            if (navigationEnabled) R.string.accessibility_badge_ready else R.string.badge_disabled
                        ),
                        subtitle = stringResource(
                            if (navigationEnabled) {
                                R.string.nav_section_subtitle_ready
                            } else {
                                R.string.nav_section_subtitle_disabled
                            }
                        )
                    )
                    val visibleActionResult = if (
                        !navigationEnabled && lastActionResult is NavigationActionResult.Accepted
                    ) {
                        null
                    } else {
                        lastActionResult
                    }
                    NavigationControlsGrid(
                        controls = dashboardNavigationControls,
                        enabled = navigationEnabled,
                        onActionClick = onNavigationAction,
                        lastResult = visibleActionResult
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.accessibility_section_title),
                        badgeText = stringResource(accessibilityBadgeRes)
                    )
                    AccessibilityStatusCard(
                        serviceState = accessibilityState,
                        settingsLaunchFailed = settingsLaunchFailed,
                        onConfigureClick = onConfigureAccessibility
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.gestures_section_title),
                        badgeText = stringResource(R.string.badge_planned),
                        subtitle = stringResource(R.string.gestures_section_subtitle)
                    )
                    GesturePreviewCard(mappings = plannedGestureMappings)
                }

                if (debugSlot != null) {
                    debugSlot()
                }

                Text(
                    text = stringResource(R.string.dashboard_footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Preview(
    name = "Phone Dark",
    showBackground = true,
    backgroundColor = 0xFF0E1116,
    widthDp = 390,
    heightDp = 844
)
@Composable
private fun GestureBridgeDashboardPreview() {
    GestureBridgeTheme {
        GestureBridgeDashboardContent(
            accessibilityState = AccessibilityServiceState.CONNECTED_READY,
            settingsLaunchFailed = false,
            lastActionResult = NavigationActionResult.Accepted(NavigationAction.BACK),
            onNavigationAction = {},
            onConfigureAccessibility = {}
        )
    }
}

@Preview(
    name = "Compact Phone Dark",
    showBackground = true,
    backgroundColor = 0xFF0E1116,
    widthDp = 320,
    heightDp = 640
)
@Composable
private fun GestureBridgeDashboardCompactPreview() {
    GestureBridgeTheme {
        GestureBridgeDashboardContent(
            accessibilityState = AccessibilityServiceState.DISABLED,
            settingsLaunchFailed = false,
            lastActionResult = null,
            onNavigationAction = {},
            onConfigureAccessibility = {}
        )
    }
}
