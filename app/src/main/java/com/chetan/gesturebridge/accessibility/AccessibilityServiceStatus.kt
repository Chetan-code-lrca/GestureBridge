package com.chetan.gesturebridge.accessibility

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.chetan.gesturebridge.navigation.ConnectedExecutorHandle
import com.chetan.gesturebridge.navigation.GlobalActionExecutor
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Leak-free state holder for [GestureBridgeAccessibilityService].
 *
 * Holds a [StateFlow] connection flag and a [WeakReference] to the active service's
 * [GlobalActionExecutor] guarded by a monotonic connection token. No strong static
 * references to [GestureBridgeAccessibilityService], [Context], or UI components are retained.
 */
object AccessibilityServiceStatus {
    private val lock = Any()
    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private var connectionTokenCounter: Long = 0L
    private var activeConnectionToken: Long = 0L
    private var executorRef: WeakReference<GlobalActionExecutor>? = null

    /**
     * Registers a connected [executor] and returns a unique connection token.
     *
     * Callers must retain this token and pass it to [onServiceDisconnected] so a
     * stale service instance cannot clear a newer live connection.
     */
    internal fun onServiceConnected(executor: GlobalActionExecutor): Long {
        synchronized(lock) {
            val token = ++connectionTokenCounter
            activeConnectionToken = token
            executorRef = WeakReference(executor)
            _isServiceConnected.value = true
            return token
        }
    }

    /**
     * Clears the active connection only if [token] matches the current connection.
     */
    internal fun onServiceDisconnected(token: Long) {
        synchronized(lock) {
            if (token != 0L && activeConnectionToken == token) {
                activeConnectionToken = 0L
                executorRef = null
                _isServiceConnected.value = false
            }
        }
    }

    /**
     * Returns a [ConnectedExecutorHandle] for the currently active service,
     * or `null` if no live executor is available.
     *
     * If the weak reference has been cleared by the runtime, the stale connection
     * flag is reset safely.
     */
    fun currentExecutorHandle(): ConnectedExecutorHandle? {
        synchronized(lock) {
            if (!_isServiceConnected.value || activeConnectionToken == 0L) {
                return null
            }
            val executor = executorRef?.get()
            if (executor == null) {
                activeConnectionToken = 0L
                executorRef = null
                _isServiceConnected.value = false
                return null
            }
            val token = activeConnectionToken
            return ConnectedExecutorHandle(
                token = token,
                executor = executor,
                activeCheck = ::isTokenActive
            )
        }
    }

    private fun isTokenActive(token: Long): Boolean {
        synchronized(lock) {
            return _isServiceConnected.value &&
                token != 0L &&
                activeConnectionToken == token &&
                executorRef?.get() != null
        }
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
