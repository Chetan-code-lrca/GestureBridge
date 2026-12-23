package com.chetan.gesturebridge.ui.dashboard

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chetan.gesturebridge.R
import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionResult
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

internal data class NavigationControlItem(
    val action: NavigationAction,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
    @param:StringRes val contentDescriptionRes: Int,
    val accentColor: Color,
    val containerColor: Color
)

internal data class GestureMappingItem(
    @param:StringRes val gestureLabelRes: Int,
    @param:StringRes val actionLabelRes: Int,
    @param:DrawableRes val gestureIconRes: Int,
    val accentColor: Color,
    val containerColor: Color
)

@Composable
internal fun DashboardHeader(
    modifier: Modifier = Modifier
) {
    val statusDescription = stringResource(R.string.header_status_desc)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentCyanContainer)
                    .border(
                        width = 1.dp,
                        color = AccentCyan.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_gesture_bridge),
                    contentDescription = stringResource(R.string.header_logo_desc),
                    tint = AccentCyan,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.header_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        StatusPill(
            text = stringResource(R.string.status_disconnected),
            dotColor = StatusOffline,
            textColor = TextSecondary,
            containerColor = StatusOfflineContainer,
            borderColor = SurfaceBorderStrong,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = statusDescription
            }
        )
    }
}

@Composable
internal fun SectionHeader(
    title: String,
    badgeText: String? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            if (badgeText != null) {
                Spacer(modifier = Modifier.width(8.dp))
                PlaceholderBadge(text = badgeText)
            }
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
    }
}

@Composable
internal fun DeviceConnectionCard(
    modifier: Modifier = Modifier
) {
    val connectButtonDesc = stringResource(R.string.device_connect_button_desc)

    DashboardCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconBadge(
                iconRes = R.drawable.ic_bluetooth_off,
                iconTint = StatusOffline,
                containerColor = StatusOfflineContainer
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = stringResource(R.string.device_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(StatusOffline)
                    )
                    Text(
                        text = stringResource(R.string.device_status_disconnected),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        PlaceholderActionButton(
            text = stringResource(R.string.device_connect_placeholder_button),
            contentDescription = connectButtonDesc
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.device_connect_placeholder_note),
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
    }
}

@Composable
internal fun NavigationControlsGrid(
    controls: List<NavigationControlItem>,
    enabled: Boolean,
    onActionClick: (NavigationAction) -> Unit,
    lastResult: NavigationActionResult?,
    modifier: Modifier = Modifier
) {
    val stateLabel = if (enabled) {
        stringResource(R.string.nav_control_state_ready)
    } else {
        stringResource(R.string.nav_control_state_disabled)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        controls.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { item ->
                    NavigationControlTile(
                        item = item,
                        enabled = enabled,
                        stateLabel = stateLabel,
                        onClick = { onActionClick(item.action) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (lastResult != null && lastResult !is NavigationActionResult.Debounced) {
            NavigationActionFeedbackBanner(result = lastResult)
        }
    }
}

@Composable
private fun NavigationControlTile(
    item: NavigationControlItem,
    enabled: Boolean,
    stateLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(item.contentDescriptionRes)

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 96.dp)
            .alpha(if (enabled) 1f else 0.52f)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                stateDescription = stateLabel
                if (!enabled) {
                    disabled()
                }
            },
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) item.accentColor.copy(alpha = 0.35f) else SurfaceBorderStrong
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(item.containerColor)
                    .border(
                        width = 1.dp,
                        color = item.accentColor.copy(alpha = if (enabled) 0.35f else 0.18f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(item.iconRes),
                    contentDescription = null,
                    tint = item.accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(item.labelRes),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NavigationActionFeedbackBanner(
    result: NavigationActionResult,
    modifier: Modifier = Modifier
) {
    val actionLabel = stringResource(
        when (result.action) {
            NavigationAction.BACK -> R.string.nav_back
            NavigationAction.HOME -> R.string.nav_home
            NavigationAction.RECENTS -> R.string.nav_recents
            NavigationAction.SCREENSHOT -> R.string.nav_screenshot
        }
    )

    val (message, dotColor, containerColor, borderColor) = when (result) {
        is NavigationActionResult.Accepted -> FeedbackVisuals(
            message = stringResource(R.string.nav_feedback_accepted, actionLabel),
            dotColor = StatusReady,
            containerColor = StatusReadyContainer,
            borderColor = StatusReady.copy(alpha = 0.25f)
        )

        is NavigationActionResult.Rejected -> FeedbackVisuals(
            message = if (result.action == NavigationAction.SCREENSHOT) {
                stringResource(R.string.nav_feedback_screenshot_rejected)
            } else {
                stringResource(R.string.nav_feedback_rejected, actionLabel)
            },
            dotColor = StatusWarningAmber,
            containerColor = StatusWarningContainer,
            borderColor = StatusWarningAmber.copy(alpha = 0.25f)
        )

        is NavigationActionResult.ServiceDisabled -> FeedbackVisuals(
            message = stringResource(R.string.nav_feedback_service_disabled, actionLabel),
            dotColor = StatusWarningAmber,
            containerColor = StatusWarningContainer,
            borderColor = StatusWarningAmber.copy(alpha = 0.25f)
        )

        is NavigationActionResult.ServiceNotConnected -> FeedbackVisuals(
            message = stringResource(R.string.nav_feedback_service_not_connected, actionLabel),
            dotColor = AccentCyan,
            containerColor = AccentCyanContainer,
            borderColor = AccentCyan.copy(alpha = 0.25f)
        )

        is NavigationActionResult.ServiceUnavailable -> FeedbackVisuals(
            message = stringResource(R.string.nav_feedback_service_unavailable, actionLabel),
            dotColor = StatusOffline,
            containerColor = StatusOfflineContainer,
            borderColor = SurfaceBorderStrong
        )

        is NavigationActionResult.ServiceDisconnected -> FeedbackVisuals(
            message = stringResource(R.string.nav_feedback_service_disconnected, actionLabel),
            dotColor = StatusWarningAmber,
            containerColor = StatusWarningContainer,
            borderColor = StatusWarningAmber.copy(alpha = 0.25f)
        )

        is NavigationActionResult.Error -> FeedbackVisuals(
            message = stringResource(R.string.nav_feedback_error, actionLabel),
            dotColor = StatusWarningAmber,
            containerColor = StatusWarningContainer,
            borderColor = StatusWarningAmber.copy(alpha = 0.25f)
        )

        is NavigationActionResult.Debounced -> return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary
        )
    }
}

private data class FeedbackVisuals(
    val message: String,
    val dotColor: Color,
    val containerColor: Color,
    val borderColor: Color
)

@Composable
internal fun AccessibilityStatusCard(
    serviceState: AccessibilityServiceState,
    settingsLaunchFailed: Boolean,
    onConfigureClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configureButtonDesc = stringResource(R.string.accessibility_configure_button_desc)

    val (iconTint, containerColor, borderColor, titleRes, descriptionRes) = when (serviceState) {
        AccessibilityServiceState.DISABLED -> AccessibilityCardVisuals(
            iconTint = StatusWarningAmber,
            containerColor = StatusWarningContainer,
            borderColor = StatusWarningAmber.copy(alpha = 0.25f),
            titleRes = R.string.accessibility_status_disabled,
            descriptionRes = R.string.accessibility_description_disabled
        )

        AccessibilityServiceState.ENABLED_NOT_CONNECTED -> AccessibilityCardVisuals(
            iconTint = AccentCyan,
            containerColor = AccentCyanContainer,
            borderColor = AccentCyan.copy(alpha = 0.28f),
            titleRes = R.string.accessibility_status_enabled_not_connected,
            descriptionRes = R.string.accessibility_description_enabled_not_connected
        )

        AccessibilityServiceState.CONNECTED_READY -> AccessibilityCardVisuals(
            iconTint = StatusReady,
            containerColor = StatusReadyContainer,
            borderColor = StatusReady.copy(alpha = 0.28f),
            titleRes = R.string.accessibility_status_connected,
            descriptionRes = R.string.accessibility_description_connected
        )

        AccessibilityServiceState.UNAVAILABLE -> AccessibilityCardVisuals(
            iconTint = StatusOffline,
            containerColor = StatusOfflineContainer,
            borderColor = SurfaceBorderStrong,
            titleRes = R.string.accessibility_status_unavailable,
            descriptionRes = R.string.accessibility_description_unavailable
        )
    }

    DashboardCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconBadge(
                iconRes = R.drawable.ic_accessibility,
                iconTint = iconTint,
                containerColor = containerColor,
                borderColor = borderColor
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onConfigureClick,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.45f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = SurfaceCardElevated,
                contentColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = configureButtonDesc
                }
        ) {
            Text(
                text = stringResource(R.string.accessibility_configure_button),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (settingsLaunchFailed) {
            Text(
                text = stringResource(R.string.accessibility_settings_unavailable_error),
                style = MaterialTheme.typography.bodySmall,
                color = StatusWarningAmber,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                }
            )
        } else {
            Text(
                text = stringResource(R.string.accessibility_settings_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
    }
}

private data class AccessibilityCardVisuals(
    val iconTint: Color,
    val containerColor: Color,
    val borderColor: Color,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int
)

@Composable
internal fun GesturePreviewCard(
    mappings: List<GestureMappingItem>,
    modifier: Modifier = Modifier
) {
    DashboardCard(
        modifier = modifier,
        contentPadding = 0.dp
    ) {
        mappings.forEachIndexed { index, mapping ->
            GestureMappingRow(item = mapping)
            if (index < mappings.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 1.dp,
                    color = SurfaceBorder
                )
            }
        }
    }
}

@Composable
private fun GestureMappingRow(
    item: GestureMappingItem,
    modifier: Modifier = Modifier
) {
    val gestureLabel = stringResource(item.gestureLabelRes)
    val actionLabel = stringResource(item.actionLabelRes)
    val accessibilitySummary = stringResource(
        R.string.gesture_mapping_format,
        gestureLabel,
        actionLabel
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilitySummary
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceCardElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(item.gestureIconRes),
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        Text(
            text = gestureLabel,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Icon(
            painter = painterResource(R.drawable.ic_arrow_right),
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(16.dp)
        )

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(item.containerColor)
                .border(
                    width = 1.dp,
                    color = item.accentColor.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = item.accentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DashboardCard(
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.ui.unit.Dp = 18.dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, SurfaceBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding)
        ) {
            content()
        }
    }
}

@Composable
private fun IconBadge(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    containerColor: Color,
    borderColor: Color = SurfaceBorderStrong,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun PlaceholderActionButton(
    text: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = {},
        enabled = false,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SurfaceBorderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            disabledContainerColor = SurfaceCardElevated,
            disabledContentColor = TextSecondary
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                this.contentDescription = contentDescription
            }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun StatusPill(
    text: String,
    dotColor: Color,
    textColor: Color,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PlaceholderBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SurfaceCardElevated)
            .border(
                width = 1.dp,
                color = SurfaceBorderStrong,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            maxLines = 1
        )
    }
}
