package com.chetan.gesturebridge.accessibility

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityServiceStateTest {

    private val targetPkg = "com.chetan.gesturebridge"
    private val targetCls = "com.chetan.gesturebridge.accessibility.GestureBridgeAccessibilityService"

    @Test
    fun resolveState_settingsUnavailable_returnsUnavailable() {
        assertEquals(
            AccessibilityServiceState.UNAVAILABLE,
            resolveAccessibilityServiceState(isEnabledInSettings = null, isServiceConnected = false)
        )
        assertEquals(
            AccessibilityServiceState.UNAVAILABLE,
            resolveAccessibilityServiceState(isEnabledInSettings = null, isServiceConnected = true)
        )
    }

    @Test
    fun resolveState_disabledInSettings_returnsDisabledEvenIfStaleConnectedFlag() {
        assertEquals(
            AccessibilityServiceState.DISABLED,
            resolveAccessibilityServiceState(isEnabledInSettings = false, isServiceConnected = false)
        )
        assertEquals(
            AccessibilityServiceState.DISABLED,
            resolveAccessibilityServiceState(isEnabledInSettings = false, isServiceConnected = true)
        )
    }

    @Test
    fun resolveState_enabledInSettingsButNotConnected_doesNotClaimReady() {
        assertEquals(
            AccessibilityServiceState.ENABLED_NOT_CONNECTED,
            resolveAccessibilityServiceState(isEnabledInSettings = true, isServiceConnected = false)
        )
    }

    @Test
    fun resolveState_enabledAndConnected_returnsConnectedReady() {
        assertEquals(
            AccessibilityServiceState.CONNECTED_READY,
            resolveAccessibilityServiceState(isEnabledInSettings = true, isServiceConnected = true)
        )
    }

    @Test
    fun isComponentListed_matchesFullAndShortNotation() {
        val full = "com.other.app/.Service:$targetPkg/$targetCls"
        val short = "com.other.app/.Service:$targetPkg/.accessibility.GestureBridgeAccessibilityService"

        assertTrue(isComponentListedInEnabledServices(full, targetPkg, targetCls))
        assertTrue(isComponentListedInEnabledServices(short, targetPkg, targetCls))
    }

    @Test
    fun isComponentListed_rejectsBlankOtherAndMalformedEntries() {
        assertFalse(isComponentListedInEnabledServices(null, targetPkg, targetCls))
        assertFalse(isComponentListedInEnabledServices("", targetPkg, targetCls))
        assertFalse(isComponentListedInEnabledServices("   ", targetPkg, targetCls))
        assertFalse(
            isComponentListedInEnabledServices(
                "com.other.app/$targetCls",
                targetPkg,
                targetCls
            )
        )
        assertFalse(
            isComponentListedInEnabledServices(
                "$targetPkg/com.chetan.gesturebridge.OtherService",
                targetPkg,
                targetCls
            )
        )
        assertFalse(
            isComponentListedInEnabledServices(
                "$targetPkg/too/many/parts",
                targetPkg,
                targetCls
            )
        )
        assertFalse(
            isComponentListedInEnabledServices(
                "$targetPkg/",
                targetPkg,
                targetCls
            )
        )
    }
}
