package com.focusguard.app.core.common.constants

/**
 * Centralized registry of system and OEM package names used for
 * event classification, accessibility filtering, tamper defense, and launcher interactions.
 */
object OemPackages {
    // Android Framework & Core
    const val ANDROID = "android"
    const val SYSTEM_UI = "com.android.systemui"
    const val SETTINGS = "com.android.settings"
    const val PLAY_STORE = "com.android.vending"
    const val PACKAGE_INSTALLER = "com.android.packageinstaller"
    const val GOOGLE_PACKAGE_INSTALLER = "com.google.android.packageinstaller"
    const val GMS = "com.google.android.gms"
    const val GSF = "com.google.android.gsf"
    const val CHROME = "com.android.chrome"
    const val YOUTUBE = "com.google.android.youtube"

    // BBK / Vivo / iQOO
    const val BBK_LAUNCHER = "com.bbk.launcher2"
    const val VIVO_ABE = "com.vivo.abe"
    const val VIVO_PERMISSION_MANAGER = "com.vivo.permissionmanager"
    const val VIVO_SAFE_CENTER = "com.vivo.safecenter"
    const val VIVO_IMANAGER = "com.vivo.imanager"
    const val VIVO_UPSLIDE = "com.vivo.upslide"
    const val VIVO_DOUBLE_INSTANCE = "com.vivo.doubleinstance"
    const val IQOO_SECURE = "com.iqoo.secure"
    const val IQOO_POWERSAVING = "com.iqoo.powersaving"

    // Xiaomi / MIUI / HyperOS / Redmi / POCO
    const val MIUI_SECURITY_CENTER = "com.miui.securitycenter"
    const val MIUI_SECURITY_ADD = "com.miui.securityadd"

    // Oppo / ColorOS / Realme / Oplus
    const val COLOROS_SAFE_CENTER = "com.coloros.safecenter"
    const val OPPO_SAFE = "com.oppo.safe"
    const val OPLUS_SAFECENTER = "com.oplus.safecenter"
    const val OPLUS_BATTERY = "com.oplus.battery"

    // OnePlus / OxygenOS
    const val ONEPLUS_SECURITY = "com.oneplus.security"

    // Samsung / One UI
    const val SAMSUNG_DEVICE_CARE = "com.samsung.android.lool"
    const val SAMSUNG_SMART_MANAGER = "com.samsung.android.sm"
    const val SAMSUNG_SMART_MANAGER_CN = "com.samsung.android.sm_cn"

    // Huawei / Honor / HarmonyOS
    const val HUAWEI_SYSTEM_MANAGER = "com.huawei.systemmanager"
    const val HONOR_SYSTEM_MANAGER = "com.hihonor.systemmanager"

    // OEM Settings Packages
    const val GOOGLE_SETTINGS = "com.google.android.settings"
    const val SAMSUNG_SETTINGS = "com.samsung.android.settings"
    const val MIUI_SETTINGS = "com.miui.settings"
    const val ONEPLUS_SETTINGS = "com.oneplus.settings"
    const val COLOROS_SETTINGS = "com.coloros.settings"
    const val OPPO_SETTINGS = "com.oppo.settings"
    const val REALME_SETTINGS = "com.realme.settings"
    const val VIVO_SETTINGS = "com.vivo.settings"
    const val MOTOROLA_SETTINGS = "com.motorola.settings"
    const val NOTHING_SETTINGS = "com.nothing.settings"
    const val ASUS_SETTINGS = "com.asus.settings"
    const val HTC_SETTINGS = "com.htc.settings"
    const val LGE_SETTINGS = "com.lge.settings"
    const val TRANSSION_SETTINGS = "com.transsion.settings"
    const val HISSAGE_SETTINGS = "com.hissage.settings"

    val OEM_SETTINGS_PACKAGES: Set<String> = setOf(
        SETTINGS,
        GOOGLE_SETTINGS,
        SAMSUNG_SETTINGS,
        MIUI_SETTINGS,
        ONEPLUS_SETTINGS,
        COLOROS_SETTINGS,
        OPPO_SETTINGS,
        REALME_SETTINGS,
        VIVO_SETTINGS,
        MOTOROLA_SETTINGS,
        NOTHING_SETTINGS,
        ASUS_SETTINGS,
        HTC_SETTINGS,
        LGE_SETTINGS,
        TRANSSION_SETTINGS,
        HISSAGE_SETTINGS
    )

    /**
     * Exact package names of OEM security centers, permission managers, and power monitors
     * that may scan apps or restrict background Accessibility bindings.
     */
    val OEM_SECURITY_PACKAGES: Set<String> = setOf(
        VIVO_IMANAGER,
        VIVO_SAFE_CENTER,
        VIVO_PERMISSION_MANAGER,
        VIVO_ABE,
        IQOO_SECURE,
        IQOO_POWERSAVING,
        ONEPLUS_SECURITY,
        MIUI_SECURITY_CENTER,
        MIUI_SECURITY_ADD,
        COLOROS_SAFE_CENTER,
        OPPO_SAFE,
        OPLUS_SAFECENTER,
        OPLUS_BATTERY,
        SAMSUNG_DEVICE_CARE,
        SAMSUNG_SMART_MANAGER,
        SAMSUNG_SMART_MANAGER_CN,
        HUAWEI_SYSTEM_MANAGER,
        HONOR_SYSTEM_MANAGER
    )
}

