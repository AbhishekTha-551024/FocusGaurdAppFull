package com.focusguard.app.domain.model

/**
 * Pure-Kotlin user theme preference resolved synchronously before the first frame paints.
 */
enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    fun resolveIsDark(isSystemInDark: Boolean): Boolean = when (this) {
        SYSTEM -> isSystemInDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun fromStorageKey(raw: String?): ThemeMode =
            entries.firstOrNull { it.storageKey.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}
