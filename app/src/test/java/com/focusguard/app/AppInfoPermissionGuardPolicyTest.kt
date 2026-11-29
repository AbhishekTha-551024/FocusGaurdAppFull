package com.focusguard.app

import com.focusguard.app.domain.policy.AppInfoPermissionGuardMatch
import com.focusguard.app.domain.policy.AppInfoPermissionGuardPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppInfoPermissionGuardPolicyTest {

    @Test
    fun `blocks FocusGuard app info while protection is active`() {
        assertEquals(
            AppInfoPermissionGuardMatch.FOCUSGUARD_APP_INFO,
            evaluate(
                pkg = "com.android.settings",
                className = "com.android.settings.applications.InstalledAppDetailsTop",
                visibleText = "FocusGuard App info Force stop",
                identityVisible = true
            )
        )
    }

    @Test
    fun `blocks Hindi FocusGuard special access page independent of layout text scale`() {
        assertEquals(
            AppInfoPermissionGuardMatch.FOCUSGUARD_SPECIAL_ACCESS,
            evaluate(
                pkg = "com.google.android.permissioncontroller",
                className = "com.google.android.permissioncontroller.AppPermissionDetails",
                visibleText = "फोकसगार्ड अन्य ऐप्स के ऊपर दिखाएं",
                identityVisible = true
            )
        )
    }

    @Test
    fun `permission manager pages stay blocked unless JIT regrant grace is active`() {
        assertEquals(
            AppInfoPermissionGuardMatch.FOCUSGUARD_SPECIAL_ACCESS,
            evaluate(
                pkg = "com.vivo.permissionmanager",
                className = "com.vivo.permissionmanager.VivoSubSettings",
                visibleText = "FocusGuard Usage access",
                identityVisible = true
            )
        )
        assertEquals(
            AppInfoPermissionGuardMatch.NONE,
            AppInfoPermissionGuardPolicy.evaluate(
                pkg = "com.vivo.permissionmanager",
                className = "com.vivo.permissionmanager.VivoSubSettings",
                visibleText = "FocusGuard Usage access",
                isFocusGuardIdentityVisible = true,
                isProtectionActive = true,
                isInReGrantGraceWindow = true
            )
        )
    }

    @Test
    fun `JIT regrant grace does not allow FocusGuard app info page`() {
        assertEquals(
            AppInfoPermissionGuardMatch.FOCUSGUARD_APP_INFO,
            AppInfoPermissionGuardPolicy.evaluate(
                pkg = "com.android.settings",
                className = "com.android.settings.applications.InstalledAppDetailsTop",
                visibleText = "FocusGuard App info Force stop",
                isFocusGuardIdentityVisible = true,
                isProtectionActive = true,
                isInReGrantGraceWindow = true
            )
        )
    }

    @Test
    fun `does not block when protection is off or its lock is expired`() {
        assertEquals(
            AppInfoPermissionGuardMatch.NONE,
            evaluate(isProtectionActive = false)
        )
    }

    @Test
    fun `does not block another app page or a page without FocusGuard identity`() {
        assertEquals(
            AppInfoPermissionGuardMatch.NONE,
            evaluate(visibleText = "Messenger App info Force stop", identityVisible = false)
        )
        assertEquals(
            AppInfoPermissionGuardMatch.NONE,
            evaluate(identityVisible = false)
        )
    }

    @Test
    fun `monitors OEM packages from the shared registry`() {
        assertTrue(AppInfoPermissionGuardPolicy.isMonitoredPackage("com.oplus.battery"))
        assertFalse(AppInfoPermissionGuardPolicy.isMonitoredPackage("com.example.settings"))
    }

    private fun evaluate(
        pkg: String = "com.android.settings",
        className: String = "com.android.settings.Settings\$AppDrawOverlaySettingsActivity",
        visibleText: String = "FocusGuard Display over other apps",
        identityVisible: Boolean = true,
        isProtectionActive: Boolean = true
    ) = AppInfoPermissionGuardPolicy.evaluate(
        pkg = pkg,
        className = className,
        visibleText = visibleText,
        isFocusGuardIdentityVisible = identityVisible,
        isProtectionActive = isProtectionActive
    )
}
