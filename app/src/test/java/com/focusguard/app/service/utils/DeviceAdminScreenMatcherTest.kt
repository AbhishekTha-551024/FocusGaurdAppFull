package com.focusguard.app.service.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceAdminScreenMatcherTest {

    @Test
    fun blocks_focusGuardDeviceAdminAddDetailScreen() {
        assertTrue(
            DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
                className = "com.android.settings.applications.specialaccess.deviceadmin.DeviceAdminAdd",
                screenText = "BlockAll Device admin app Deactivate this device admin app",
                targetsFocusGuard = true,
                isDeviceAdminActive = true,
                clickedDeactivateAction = false
            )
        )
    }

    @Test
    fun neverBlocks_deviceAdminListScreenEvenWhenFocusGuardIsListed() {
        assertFalse(
            DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
                className = "com.android.settings.DeviceAdminSettings",
                screenText = "Device admin apps BlockAll Active Find My Device Active",
                targetsFocusGuard = true,
                isDeviceAdminActive = true,
                clickedDeactivateAction = false
            )
        )
    }

    @Test
    fun neverBlocks_otherAppsDeviceAdminScreen() {
        assertFalse(
            DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
                className = "com.android.settings.applications.specialaccess.deviceadmin.DeviceAdminAdd",
                screenText = "Find My Device Deactivate this device admin app",
                targetsFocusGuard = false,
                isDeviceAdminActive = true,
                clickedDeactivateAction = true
            )
        )
    }

    @Test
    fun matches_multiLocaleDeactivationDetailCuesWhenClassIsGeneric() {
        assertTrue(
            DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
                className = "android.widget.FrameLayout",
                screenText = "BlockAll इस डिवाइस एडमिन ऐप को निष्क्रिय करें",
                targetsFocusGuard = true,
                isDeviceAdminActive = true,
                clickedDeactivateAction = false
            )
        )
        assertTrue(
            DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
                className = "android.widget.LinearLayout",
                screenText = "BlockAll Desactivar esta aplicación de administración",
                targetsFocusGuard = true,
                isDeviceAdminActive = true,
                clickedDeactivateAction = false
            )
        )
    }

    @Test
    fun allows_whenAdminIsNotActiveYet() {
        assertFalse(
            DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
                className = "com.android.settings.DeviceAdminAdd",
                screenText = "BlockAll Activate this device admin app",
                targetsFocusGuard = true,
                isDeviceAdminActive = false,
                clickedDeactivateAction = false
            )
        )
    }

    @Test
    fun neverBlocks_deviceAdminListWrappedInFrameLayoutEvenWithActiveAdminCue() {
        assertFalse(
            DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
                className = "android.widget.FrameLayout",
                screenText = "Device admin apps Alarmy BlockAll Active device admin Find My Device",
                targetsFocusGuard = true,
                isDeviceAdminActive = true,
                clickedDeactivateAction = false
            )
        )
    }
}
