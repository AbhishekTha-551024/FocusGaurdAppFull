package com.focusguard.app.utils

import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OemCompatibilityTest {

    private val testPkg = "com.focusguard.app"

    @Test
    fun `all major OEM brands classify cleanly and resolve candidate then fallback`() {
        val cases = listOf(
            Triple("Samsung", "samsung", OemFamily.SAMSUNG),
            Triple("Xiaomi", "Xiaomi", OemFamily.XIAOMI),
            Triple("Redmi", "Redmi", OemFamily.XIAOMI),
            Triple("POCO", "POCO", OemFamily.XIAOMI),
            Triple("OPPO", "OPPO", OemFamily.OPPO_REALME),
            Triple("realme", "realme", OemFamily.OPPO_REALME),
            Triple("OnePlus", "OnePlus", OemFamily.ONEPLUS),
            Triple("vivo", "vivo", OemFamily.VIVO),
            Triple("iQOO", "iQOO", OemFamily.VIVO),
            Triple("HUAWEI", "HUAWEI", OemFamily.HUAWEI_HONOR),
            Triple("HONOR", "HONOR", OemFamily.HUAWEI_HONOR),
            Triple("Google", "google", OemFamily.GENERIC),
            Triple("motorola", "motorola", OemFamily.GENERIC),
            Triple("Nothing", "Nothing", OemFamily.GENERIC),
            Triple("UnknownVendor", "UnknownBrand", OemFamily.GENERIC),
            Triple("", "", OemFamily.GENERIC),
            Triple(null, null, OemFamily.GENERIC)
        )

        for ((manufacturer, brand, expectedFamily) in cases) {
            assertEquals(
                "Family mismatch for $manufacturer/$brand",
                expectedFamily,
                OemCompatibility.classifyFamily(manufacturer, brand)
            )

            val candidates = OemCompatibility.autostartCandidateSpecs(expectedFamily)
            if (expectedFamily == OemFamily.GENERIC) {
                assertTrue(candidates.isEmpty())
            } else {
                assertTrue("Expected OEM candidates for $expectedFamily", candidates.isNotEmpty())
            }

            // When all OEM candidates resolve, first OEM candidate wins; for GENERIC, App Details wins
            val firstResolved = OemCompatibility.resolveAutostartSpec(
                manufacturer = manufacturer,
                brand = brand,
                packageName = testPkg,
                canResolve = { true }
            )
            if (expectedFamily == OemFamily.GENERIC) {
                assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, firstResolved.action)
                assertEquals("package:$testPkg", firstResolved.dataUri)
            } else {
                assertEquals(candidates.first(), firstResolved)
            }

            // When no OEM activity resolves on device, every brand safely falls back to App Details
            val fallbackSpec = OemCompatibility.resolveAutostartSpec(
                manufacturer = manufacturer,
                brand = brand,
                packageName = testPkg,
                canResolve = { false }
            )
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, fallbackSpec.action)
            assertEquals("package:$testPkg", fallbackSpec.dataUri)
        }
    }

    @Test
    fun `battery settings resolution tries request exemption then OEM then battery list then app details`() {
        val brands = listOf("Samsung", "Xiaomi", "Oppo", "Vivo", "OnePlus", "Google", "UnknownBrand")
        for (manufacturer in brands) {
            val direct = OemCompatibility.resolveBatterySettingsSpec(
                manufacturer = manufacturer,
                packageName = testPkg,
                isBatteryOptimizationIgnored = false,
                canResolve = { it.action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS }
            )
            assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, direct.action)

            val genericBatteryList = OemCompatibility.resolveBatterySettingsSpec(
                manufacturer = manufacturer,
                packageName = testPkg,
                isBatteryOptimizationIgnored = true,
                canResolve = { it.action == Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS }
            )
            assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, genericBatteryList.action)

            val safeFallback = OemCompatibility.resolveBatterySettingsSpec(
                manufacturer = manufacturer,
                packageName = testPkg,
                isBatteryOptimizationIgnored = false,
                canResolve = { false }
            )
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, safeFallback.action)
        }
    }

    @Test
    fun `resolver exceptions never crash and always degrade to generic Android settings`() {
        val throwingResolver: (IntentCandidateSpec) -> Boolean = {
            throw SecurityException("simulated package manager error")
        }

        val autostart = OemCompatibility.resolveAutostartSpec("Xiaomi", "Xiaomi", testPkg, throwingResolver)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, autostart.action)

        val battery = OemCompatibility.resolveDirectBatteryExemptionSpec(testPkg, throwingResolver)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, battery.action)

        val a11y = OemCompatibility.resolveAccessibilitySpec(throwingResolver)
        assertEquals(Settings.ACTION_SETTINGS, a11y.action)
    }

    @Test
    fun `unknown and Pixel guidance profiles provide safe generic instructions when no OEM screen resolves`() {
        val pixelProfile = OemCompatibility.buildGuidanceProfile(
            manufacturer = "Google",
            brand = "google",
            model = "Pixel 8",
            hasResolvableOemScreen = false,
            hasInstalledOemPowerManager = false
        )
        assertEquals(OemFamily.GENERIC, pixelProfile.family)
        assertFalse(pixelProfile.hasResolvableOemScreen)
        assertFalse(pixelProfile.requiresSpecialBackgroundConfig)
        assertTrue(pixelProfile.autostartInstructions.any { it.contains("Unrestricted") })

        val unknownProfile = OemCompatibility.buildGuidanceProfile(
            manufacturer = "MysteryOEM",
            brand = "Mystery",
            model = "X1",
            hasResolvableOemScreen = false,
            hasInstalledOemPowerManager = false
        )
        assertEquals(OemFamily.GENERIC, unknownProfile.family)
        assertEquals("Background Battery Permission", unknownProfile.dialogHeadline)
        assertTrue(unknownProfile.autostartInstructions.isNotEmpty())
        assertFalse(unknownProfile.dialogHeadline.contains("Mystery", ignoreCase = true))
        assertFalse(unknownProfile.whyNeeded.contains("Mystery", ignoreCase = true))

        val vivoProfile = OemCompatibility.buildGuidanceProfile(
            manufacturer = "vivo",
            brand = "vivo",
            model = "V2355",
            hasResolvableOemScreen = true,
            hasInstalledOemPowerManager = true
        )
        assertFalse(vivoProfile.dialogHeadline.contains("Vivo", ignoreCase = true))
        assertFalse(vivoProfile.whyNeeded.contains("Vivo", ignoreCase = true))
        assertFalse(vivoProfile.autostartInstructions.any { it.contains("Vivo", ignoreCase = true) || it.contains("iManager", ignoreCase = true) })
    }
}
