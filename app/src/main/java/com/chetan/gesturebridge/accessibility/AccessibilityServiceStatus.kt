package com.chetan.gesturebridge.accessibility

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Leak-free state holder for [GestureBridgeAccessibilityService].
 *
 * Stores only a boolean indicating whether a live service instance is currently
 * connected. Holds no references to [GestureBridgeAccessibilityService], [Context],
 * or any UI component.
 */
object AccessibilityServiceStatus {
    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    internal fun onServiceConnected() {
        _isServiceConnected.value = true
    }

    internal fun onServiceDisconnected() {
        _isServiceConnected.value = false
    }

    /**
     * Returns whether the service is enabled in Android secure settings,
     * or `null` if secure settings cannot be read on this device.
     */
    fun isServiceEnabledInSettings(context: Context): Boolean? {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver ?: return null

        return runCatching {
            val masterEnabled = Settings.Secure.getInt(
                resolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            ) == 1
            if (!masterEnabled) return@runCatching false

            val enabledServices = Settings.Secure.getString(
                resolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            isComponentListedInEnabledServices(
                enabledServicesValue = enabledServices,
                targetPackage = appContext.packageName,
                targetClass = GestureBridgeAccessibilityService::class.java.name
            )
        }.getOrNull()
    }

    /**
     * Computes the current [AccessibilityServiceState] by combining secure settings
     * with the live service connection flag.
     */
    fun currentState(
        context: Context,
        isConnected: Boolean = _isServiceConnected.value
    ): AccessibilityServiceState {
        return resolveAccessibilityServiceState(
            isEnabledInSettings = isServiceEnabledInSettings(context),
            isServiceConnected = isConnected
        )
    }

    /**
     * Attempts to open Android's system Accessibility settings screen.
     *
     * Returns `true` if the settings screen was launched, or `false` if no
     * compatible activity is available or launching failed.
     */
    fun openAccessibilitySettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            val packageManager = context.packageManager
            if (intent.resolveActivity(packageManager) == null) {
                return@runCatching false
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
