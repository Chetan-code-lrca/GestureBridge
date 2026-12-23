package com.chetan.gesturebridge.navigation

import android.accessibilityservice.AccessibilityService
import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.accessibility.AccessibilityServiceStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationActionDispatcherTest {

    private var activeTokens = mutableListOf<Long>()

    @After
    fun tearDown() {
        // Ensure singleton state is reset between tests.
        activeTokens.forEach { AccessibilityServiceStatus.onServiceDisconnected(it) }
        activeTokens.clear()
    }

    @Test
    fun navigationActions_mapToExpectedGlobalActionConstants() {
        assertEquals(AccessibilityService.GLOBAL_ACTION_BACK, NavigationAction.BACK.globalActionId)
        assertEquals(AccessibilityService.GLOBAL_ACTION_HOME, NavigationAction.HOME.globalActionId)
        assertEquals(AccessibilityService.GLOBAL_ACTION_RECENTS, NavigationAction.RECENTS.globalActionId)
        assertEquals(
            AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT,
            NavigationAction.SCREENSHOT.globalActionId
        )
        assertEquals(1, NavigationAction.BACK.globalActionId)
        assertEquals(2, NavigationAction.HOME.globalActionId)
        assertEquals(3, NavigationAction.RECENTS.globalActionId)
        assertEquals(9, NavigationAction.SCREENSHOT.globalActionId)
    }

    @Test
    fun dispatch_serviceDisabled_rejectsWithoutCallingExecutor() {
        var called = false
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.DISABLED },
            executorHandleProvider = {
                called = true
                handleFor { true }
            }
        )

        val result = dispatcher.dispatch(NavigationAction.BACK)

        assertEquals(NavigationActionResult.ServiceDisabled(NavigationAction.BACK), result)
        assertFalse(called)
    }

    @Test
    fun dispatch_serviceEnabledNotConnected_rejectsWithoutCallingExecutor() {
        var called = false
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.ENABLED_NOT_CONNECTED },
            executorHandleProvider = {
                called = true
                handleFor { true }
            }
        )

        val result = dispatcher.dispatch(NavigationAction.HOME)

        assertEquals(NavigationActionResult.ServiceNotConnected(NavigationAction.HOME), result)
        assertFalse(called)
    }

    @Test
    fun dispatch_serviceUnavailable_rejectsWithoutCallingExecutor() {
        var called = false
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.UNAVAILABLE },
            executorHandleProvider = {
                called = true
                handleFor { true }
            }
        )

        val result = dispatcher.dispatch(NavigationAction.RECENTS)

        assertEquals(NavigationActionResult.ServiceUnavailable(NavigationAction.RECENTS), result)
        assertFalse(called)
    }

    @Test
    fun dispatch_nullExecutorHandle_reportsServiceDisconnected() {
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = { null }
        )

        val result = dispatcher.dispatch(NavigationAction.SCREENSHOT)

        assertEquals(NavigationActionResult.ServiceDisconnected(NavigationAction.SCREENSHOT), result)
    }

    @Test
    fun dispatch_inactiveExecutorHandle_reportsServiceDisconnectedWithoutCallingExecutor() {
        var executorInvoked = false
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = {
                ConnectedExecutorHandle(
                    token = 1L,
                    executor = {
                        executorInvoked = true
                        true
                    },
                    activeCheck = { false }
                )
            }
        )

        val result = dispatcher.dispatch(NavigationAction.BACK)

        assertEquals(NavigationActionResult.ServiceDisconnected(NavigationAction.BACK), result)
        assertFalse(executorInvoked)
    }

    @Test
    fun dispatch_executorAccepts_reportsAccepted() {
        val executed = mutableListOf<NavigationAction>()
        var now = 1000L
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = {
                handleFor { action ->
                    executed += action
                    true
                }
            },
            clockMillis = { now }
        )

        NavigationAction.entries.forEach { action ->
            val result = dispatcher.dispatch(action)
            assertEquals(NavigationActionResult.Accepted(action), result)
            now += 500L
        }

        assertEquals(NavigationAction.entries, executed)
    }

    @Test
    fun dispatch_executorRejects_reportsRejected() {
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = { handleFor { false } }
        )

        val result = dispatcher.dispatch(NavigationAction.SCREENSHOT)

        assertEquals(NavigationActionResult.Rejected(NavigationAction.SCREENSHOT), result)
    }

    @Test
    fun dispatch_executorThrowsWhileActive_reportsErrorWithCause() {
        val boom = IllegalStateException("Unexpected failure")
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = { handleFor { throw boom } }
        )

        val result = dispatcher.dispatch(NavigationAction.RECENTS)

        assertTrue(result is NavigationActionResult.Error)
        val error = result as NavigationActionResult.Error
        assertEquals(NavigationAction.RECENTS, error.action)
        assertEquals(boom, error.cause)
    }

    @Test
    fun dispatch_executorThrowsAfterDisconnect_reportsServiceDisconnected() {
        var active = true
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = {
                ConnectedExecutorHandle(
                    token = 42L,
                    executor = {
                        active = false
                        throw IllegalStateException("Service died")
                    },
                    activeCheck = { active }
                )
            }
        )

        val result = dispatcher.dispatch(NavigationAction.HOME)

        assertEquals(NavigationActionResult.ServiceDisconnected(NavigationAction.HOME), result)
    }

    @Test
    fun dispatch_rapidRepeatWithinCooldown_isDebounced() {
        var callCount = 0
        var now = 10_000L
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = {
                handleFor {
                    callCount++
                    true
                }
            },
            clockMillis = { now },
            minIntervalMs = 350L
        )

        assertEquals(
            NavigationActionResult.Accepted(NavigationAction.BACK),
            dispatcher.dispatch(NavigationAction.BACK)
        )
        now += 100L
        assertEquals(
            NavigationActionResult.Debounced(NavigationAction.BACK),
            dispatcher.dispatch(NavigationAction.BACK)
        )
        now += 300L
        assertEquals(
            NavigationActionResult.Accepted(NavigationAction.BACK),
            dispatcher.dispatch(NavigationAction.BACK)
        )

        assertEquals(2, callCount)
    }

    @Test
    fun serviceStatus_staleDisconnectDoesNotClearNewerConnection() {
        val executorA = GlobalActionExecutor { true }
        val executorB = GlobalActionExecutor { false }

        val tokenA = AccessibilityServiceStatus.onServiceConnected(executorA)
        activeTokens += tokenA
        val tokenB = AccessibilityServiceStatus.onServiceConnected(executorB)
        activeTokens += tokenB

        // Stale instance A disconnects after B replaced it.
        AccessibilityServiceStatus.onServiceDisconnected(tokenA)

        assertTrue(AccessibilityServiceStatus.isServiceConnected.value)
        val handle = AccessibilityServiceStatus.currentExecutorHandle()
        assertNotNull(handle)
        assertEquals(tokenB, handle!!.token)
        assertTrue(handle.isStillActive())
        assertFalse(handle.executor.perform(NavigationAction.BACK))

        // Disconnecting current instance B clears connection cleanly.
        AccessibilityServiceStatus.onServiceDisconnected(tokenB)
        assertFalse(AccessibilityServiceStatus.isServiceConnected.value)
        assertNull(AccessibilityServiceStatus.currentExecutorHandle())
        assertFalse(handle.isStillActive())
    }

    @Test
    fun serviceStatus_disconnectClearsHandleAndBlocksExecution() {
        val executor = GlobalActionExecutor { true }
        val token = AccessibilityServiceStatus.onServiceConnected(executor)
        activeTokens += token

        val handle = AccessibilityServiceStatus.currentExecutorHandle()
        assertNotNull(handle)
        assertTrue(handle!!.isStillActive())

        AccessibilityServiceStatus.onServiceDisconnected(token)

        assertFalse(handle.isStillActive())
        assertNull(AccessibilityServiceStatus.currentExecutorHandle())
    }

    private fun handleFor(
        token: Long = 1L,
        executor: GlobalActionExecutor
    ): ConnectedExecutorHandle {
        return ConnectedExecutorHandle(
            token = token,
            executor = executor,
            activeCheck = { true }
        )
    }
}
