package com.focusguard.app.domain.policy

import com.focusguard.app.core.model.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowedAppsPolicyTest {

    private val installedApps = listOf(
        AppInfo("com.google.android.calculator", "Calculator"),
        AppInfo("com.whatsapp", "WhatsApp"),
        AppInfo("com.google.android.calendar", "Calendar"),
        AppInfo("md.obsidian", "Obsidian"),
        AppInfo("com.android.settings", "Settings"),
        AppInfo("com.android.vending", "Google Play Store"),
        AppInfo("com.google.android.inputmethod.latin", "Gboard")
    )

    private val installedSet = installedApps.map { it.packageName }.toSet()
    private val essentialsSet = setOf("com.blockall.blocker", "com.google.android.dialer", "com.google.android.inputmethod.latin")

    @Test
    fun `pruneAndSanitize removes uninstalled tamper and essential packages and never auto-adds new installs`() {
        val savedSelection = setOf(
            "com.whatsapp",
            "com.uninstalled.app",
            "com.android.settings",
            "com.android.vending",
            "com.google.android.inputmethod.latin"
        )
        val installedWithNewInstall = installedSet + "com.new.social.app"

        val result = AllowedAppsPolicy.pruneAndSanitize(
            selectedPackages = savedSelection,
            installedUserPackages = installedWithNewInstall,
            essentialPackages = essentialsSet
        )

        assertEquals(setOf("com.whatsapp"), result)
        assertFalse(result.contains("com.new.social.app"))
        assertFalse(result.contains("com.uninstalled.app"))
        assertFalse(result.contains("com.android.settings"))
    }

    @Test
    fun `fourth selection is disabled until a selected app is removed`() {
        val selected = linkedSetOf("first", "second", "third")
        assertFalse(AllowedAppsPolicy.canSelect(selected, "fourth"))
        assertTrue(AllowedAppsPolicy.canSelect(selected, "third"))
        assertTrue(AllowedAppsPolicy.canSelect(selected - "third", "fourth"))
    }

    @Test
    fun `session snapshot caps eligible selections after removing duplicate and essential packages`() {
        val selected = linkedSetOf("phone", "FIRST", "first", "second", "third", "fourth")
        val validation = AllowedAppsPolicy.validateSessionStart(
            25, selected, setOf("phone", "first", "second", "third", "fourth"), setOf("phone")
        ) as SessionStartValidation.Valid
        assertEquals(linkedSetOf("first", "second", "third"), validation.allowedPackages)
    }

    @Test
    fun `preset never supplies more than three apps`() {
        val apps = (1..4).map { AppInfo("app.note$it", "Note $it") }
        val selected = AllowedAppsPolicy.resolvePreset(AllowedAppPreset.STUDY, apps, emptySet())
        assertEquals(setOf("app.note1", "app.note2", "app.note3"), selected)
    }

    @Test
    fun `sortAppsForPicker places selected apps first then alphabetical`() {
        val sorted = AllowedAppsPolicy.sortAppsForPicker(
            apps = listOf(
                AppInfo("com.whatsapp", "WhatsApp"),
                AppInfo("com.google.android.calculator", "Calculator"),
                AppInfo("md.obsidian", "Obsidian")
            ),
            selectedPackages = setOf("md.obsidian", "com.whatsapp")
        )
        assertEquals(listOf("md.obsidian", "com.whatsapp", "com.google.android.calculator"), sorted.map { it.packageName })
    }

    @Test
    fun `resolvePreset returns matching installed non-tamper non-essential apps`() {
        assertTrue(AllowedAppsPolicy.resolvePreset(AllowedAppPreset.ESSENTIALS_ONLY, installedApps, essentialsSet).isEmpty())

        val study = AllowedAppsPolicy.resolvePreset(AllowedAppPreset.STUDY, installedApps, essentialsSet)
        assertTrue(study.contains("com.google.android.calculator"))
        assertTrue(study.contains("com.google.android.calendar"))
        assertTrue(study.contains("md.obsidian"))
        assertFalse(study.contains("com.whatsapp"))
        assertFalse(study.contains("com.android.settings"))
    }

    @Test
    fun `validateSessionStart allows empty list as essentials-only and rejects invalid duration`() {
        val emptyValid = AllowedAppsPolicy.validateSessionStart(
            durationMinutes = 25,
            selectedPackages = emptySet(),
            installedUserPackages = installedSet,
            essentialPackages = essentialsSet
        )
        assertTrue(emptyValid is SessionStartValidation.Valid)
        assertEquals(emptySet<String>(), (emptyValid as SessionStartValidation.Valid).allowedPackages)

        val invalid = AllowedAppsPolicy.validateSessionStart(
            durationMinutes = 0,
            selectedPackages = setOf("com.whatsapp"),
            installedUserPackages = installedSet,
            essentialPackages = essentialsSet
        )
        assertTrue(invalid is SessionStartValidation.InvalidDuration)
    }
}
