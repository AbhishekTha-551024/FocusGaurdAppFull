package com.focusguard.app.utils

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.focusguard.app.core.common.constants.OemPackages

private const val TAG = "OemCompatibility"

/**
 * Coarse OEM skin family used purely as an ordering hint for candidate system Settings Intents
 * and tailored guidance text. Never used to skip capability probing or bypass fallbacks.
 */
enum class OemFamily {
    SAMSUNG,
    XIAOMI,
    OPPO_REALME,
    ONEPLUS,
    VIVO,
    HUAWEI_HONOR,
    GENERIC
}

/**
 * Pure JVM-safe description of an [Intent] target so candidate lists and resolution order can
 * be unit-tested without Android framework stubs.
 */
data class IntentCandidateSpec(
    val action: String? = null,
    val packageName: String? = null,
    val className: String? = null,
    val category: String? = null,
    val dataUri: String? = null
)

/**
 * UI guidance profile returned by [OemCompatibility.getGuidanceProfile].
 */
data class OemGuidanceProfile(
    val family: OemFamily,
    val shortName: String,
    val displayName: String,
    val deviceLabel: String,
    val deviceBadge: String,
    val hasResolvableOemScreen: Boolean,
    val requiresSpecialBackgroundConfig: Boolean,
    val dialogHeadline: String,
    val protectionTitle: String,
    val whyNeeded: String,
    val actionSummary: String,
    val shortToast: String,
    val autostartInstructions: List<String>,
    val batteryCardTitle: String,
    val batteryCardDescription: String
)

/**
 * Central device-compatibility and capability-probing layer.
 *
 * Design rules:
 * - This class is the single place in the app that reads [Build.MANUFACTURER], [Build.BRAND],
 *   and [Build.MODEL].
 * - Every OEM settings shortcut is defined in a data list and verified at runtime via
 *   [PackageManager.resolveActivity] / [PackageManager.queryIntentActivities] before launch.
 * - Standard Android Settings (`ACTION_APPLICATION_DETAILS_SETTINGS`,
 *   `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`, `ACTION_ACCESSIBILITY_SETTINGS`) are always
 *   present as fallbacks so no brand or stock ROM can crash or dead-end.
 */
object OemCompatibility {

    private val FAMILY_AUTOSTART_SPECS: Map<OemFamily, List<IntentCandidateSpec>> = mapOf(
        OemFamily.XIAOMI to listOf(
            IntentCandidateSpec(
                packageName = OemPackages.MIUI_SECURITY_CENTER,
                className = "com.miui.permcenter.autostart.AutoStartManagementActivity"
            ),
            IntentCandidateSpec(
                action = "miui.intent.action.OP_AUTO_START",
                category = Intent.CATEGORY_DEFAULT
            )
        ),
        OemFamily.OPPO_REALME to listOf(
            IntentCandidateSpec(
                packageName = OemPackages.COLOROS_SAFE_CENTER,
                className = "com.coloros.safecenter.permission.startup.StartupAppListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.COLOROS_SAFE_CENTER,
                className = "com.coloros.safecenter.startupapp.StartupAppListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.OPPO_SAFE,
                className = "com.oppo.safe.permission.startup.StartupAppListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.OPLUS_SAFECENTER,
                className = "com.oplus.safecenter.startupapp.StartupAppListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.OPLUS_BATTERY,
                className = "com.oplus.battery.permission.startup.StartupAppListActivity"
            )
        ),
        OemFamily.ONEPLUS to listOf(
            IntentCandidateSpec(
                packageName = OemPackages.ONEPLUS_SECURITY,
                className = "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.OPLUS_SAFECENTER,
                className = "com.oplus.safecenter.startupapp.StartupAppListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.COLOROS_SAFE_CENTER,
                className = "com.coloros.safecenter.permission.startup.StartupAppListActivity"
            )
        ),
        OemFamily.VIVO to listOf(
            IntentCandidateSpec(
                packageName = OemPackages.IQOO_POWERSAVING,
                className = "com.iqoo.powersaving.BackgroundHighUsageActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.VIVO_PERMISSION_MANAGER,
                className = "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.VIVO_ABE,
                className = "com.vivo.abe.feature.power.ui.AppPowerManagerActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.IQOO_SECURE,
                className = "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.IQOO_SECURE,
                className = "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.IQOO_SECURE,
                className = "com.iqoo.secure.MainGuideActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.VIVO_PERMISSION_MANAGER,
                className = "com.vivo.permissionmanager.activity.PurviewTabActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.IQOO_POWERSAVING,
                className = "com.iqoo.powersaving.PowerManagerSettingsActivity"
            )
        ),
        OemFamily.SAMSUNG to listOf(
            IntentCandidateSpec(
                packageName = OemPackages.SAMSUNG_DEVICE_CARE,
                className = "com.samsung.android.sm.ui.battery.BatteryActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.SAMSUNG_SMART_MANAGER,
                className = "com.samsung.android.sm.ui.battery.BatteryActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.SAMSUNG_SMART_MANAGER_CN,
                className = "com.samsung.android.sm.ui.battery.BatteryActivity"
            )
        ),
        OemFamily.HUAWEI_HONOR to listOf(
            IntentCandidateSpec(
                packageName = OemPackages.HUAWEI_SYSTEM_MANAGER,
                className = "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.HUAWEI_SYSTEM_MANAGER,
                className = "com.huawei.systemmanager.optimize.bootstart.BootStartActivity"
            ),
            IntentCandidateSpec(
                packageName = OemPackages.HONOR_SYSTEM_MANAGER,
                className = "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
            )
        ),
        OemFamily.GENERIC to emptyList()
    )

    // ── Pure, JVM-testable classification & resolution helpers ──────────────────

    fun classifyFamily(manufacturer: String?, brand: String? = null): OemFamily {
        val combined = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase()
        return when {
            combined.contains("samsung") -> OemFamily.SAMSUNG
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") -> OemFamily.XIAOMI
            combined.contains("oneplus") -> OemFamily.ONEPLUS
            combined.contains("oppo") || combined.contains("realme") -> OemFamily.OPPO_REALME
            combined.contains("vivo") || combined.contains("iqoo") -> OemFamily.VIVO
            combined.contains("huawei") || combined.contains("honor") -> OemFamily.HUAWEI_HONOR
            else -> OemFamily.GENERIC
        }
    }

    fun shortNameFor(manufacturer: String?, brand: String? = null): String {
        val rawM = manufacturer.orEmpty().trim()
        val combined = "$rawM ${brand.orEmpty()}".lowercase()
        return when (classifyFamily(manufacturer, brand)) {
            OemFamily.SAMSUNG -> "Samsung"
            OemFamily.XIAOMI -> when {
                combined.contains("poco") -> "Poco"
                combined.contains("redmi") -> "Redmi"
                else -> "Xiaomi"
            }
            OemFamily.OPPO_REALME -> if (combined.contains("realme")) "Realme" else "OPPO"
            OemFamily.ONEPLUS -> "OnePlus"
            OemFamily.VIVO -> if (combined.contains("iqoo")) "iQOO" else "Vivo"
            OemFamily.HUAWEI_HONOR -> if (combined.contains("honor")) "Honor" else "Huawei"
            OemFamily.GENERIC -> rawM.ifEmpty { brand.orEmpty().trim() }
                .ifEmpty { "Android" }
                .replaceFirstChar { it.uppercase() }
        }
    }

    fun displayNameFor(manufacturer: String?, brand: String? = null): String {
        val short = shortNameFor(manufacturer, brand)
        return when (classifyFamily(manufacturer, brand)) {
            OemFamily.SAMSUNG -> "Samsung / One UI"
            OemFamily.XIAOMI -> "$short / MIUI / HyperOS"
            OemFamily.OPPO_REALME -> if (short == "Realme") "Realme / Realme UI" else "OPPO / ColorOS"
            OemFamily.ONEPLUS -> "OnePlus / OxygenOS"
            OemFamily.VIVO -> "$short / FuntouchOS / OriginOS"
            OemFamily.HUAWEI_HONOR -> "$short / EMUI / MagicOS"
            OemFamily.GENERIC -> "$short / Android"
        }
    }

    fun autostartCandidateSpecs(family: OemFamily): List<IntentCandidateSpec> =
        FAMILY_AUTOSTART_SPECS[family].orEmpty()

    fun appDetailsSpec(packageName: String): IntentCandidateSpec =
        IntentCandidateSpec(
            action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            dataUri = "package:$packageName"
        )

    fun ignoreBatterySettingsSpec(): IntentCandidateSpec =
        IntentCandidateSpec(action = Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun requestIgnoreBatterySpec(packageName: String): IntentCandidateSpec =
        IntentCandidateSpec(
            action = Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            dataUri = "package:$packageName"
        )

    fun accessibilitySettingsSpec(): IntentCandidateSpec =
        IntentCandidateSpec(action = Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun resolveAutostartSpec(
        manufacturer: String?,
        brand: String? = null,
        packageName: String,
        canResolve: (IntentCandidateSpec) -> Boolean
    ): IntentCandidateSpec {
        val family = classifyFamily(manufacturer, brand)
        val candidates = autostartCandidateSpecs(family)
        for (spec in candidates) {
            if (safeCanResolve(spec, canResolve)) return spec
        }
        return appDetailsSpec(packageName)
    }

    fun resolveBatterySettingsSpec(
        manufacturer: String?,
        brand: String? = null,
        packageName: String,
        isBatteryOptimizationIgnored: Boolean,
        canResolve: (IntentCandidateSpec) -> Boolean
    ): IntentCandidateSpec {
        if (!isBatteryOptimizationIgnored) {
            val requestSpec = requestIgnoreBatterySpec(packageName)
            if (safeCanResolve(requestSpec, canResolve)) return requestSpec
        }
        val family = classifyFamily(manufacturer, brand)
        for (spec in autostartCandidateSpecs(family)) {
            if (safeCanResolve(spec, canResolve)) return spec
        }
        val ignoreListSpec = ignoreBatterySettingsSpec()
        if (safeCanResolve(ignoreListSpec, canResolve)) return ignoreListSpec
        return appDetailsSpec(packageName)
    }

    fun resolveDirectBatteryExemptionSpec(
        packageName: String,
        canResolve: (IntentCandidateSpec) -> Boolean
    ): IntentCandidateSpec {
        val candidates = listOf(
            requestIgnoreBatterySpec(packageName),
            ignoreBatterySettingsSpec()
        )
        for (spec in candidates) {
            if (safeCanResolve(spec, canResolve)) return spec
        }
        return appDetailsSpec(packageName)
    }

    fun resolveAccessibilitySpec(canResolve: (IntentCandidateSpec) -> Boolean): IntentCandidateSpec {
        val a11y = accessibilitySettingsSpec()
        if (safeCanResolve(a11y, canResolve)) return a11y
        return IntentCandidateSpec(action = Settings.ACTION_SETTINGS)
    }

    fun buildGuidanceProfile(
        manufacturer: String?,
        brand: String?,
        model: String?,
        hasResolvableOemScreen: Boolean,
        hasInstalledOemPowerManager: Boolean
    ): OemGuidanceProfile {
        val family = classifyFamily(manufacturer, brand)
        val shortName = shortNameFor(manufacturer, brand)
        val displayName = displayNameFor(manufacturer, brand)
        val mLabel = manufacturer.orEmpty().trim().ifEmpty { shortName }
        val modelLabel = model.orEmpty().trim()
        val deviceLabel = if (modelLabel.isNotEmpty()) "$mLabel $modelLabel" else mLabel
        val deviceBadge = deviceLabel.uppercase()
        val specialOem = hasResolvableOemScreen || hasInstalledOemPowerManager

        val autostartSteps = when (family) {
            OemFamily.VIVO -> listOf(
                "1. Open iManager -> App Management -> Autostart -> Turn ON for FocusGuard.",
                "2. Set Battery -> Unrestricted (enable High background power consumption).",
                "3. Open App Info -> 3-dot menu (top-right) -> Allow restricted settings (if shown)."
            )
            OemFamily.XIAOMI -> listOf(
                "1. Open Autostart / Security -> Turn Autostart ON for FocusGuard.",
                "2. Set Battery Saver -> No restrictions."
            )
            OemFamily.OPPO_REALME,
            OemFamily.ONEPLUS -> listOf(
                "1. Enable Auto-launch -> ON for FocusGuard.",
                "2. Enable Allow background activity in Battery usage."
            )
            OemFamily.SAMSUNG -> listOf(
                "1. Set Battery -> Unrestricted for FocusGuard.",
                "2. Add FocusGuard to Never sleeping apps (Device Care -> Battery -> Background usage limits)."
            )
            OemFamily.HUAWEI_HONOR -> listOf(
                "1. Open App Launch / Startup Manager -> Manage manually.",
                "2. Enable Auto-launch, Secondary launch, and Run in background."
            )
            OemFamily.GENERIC -> listOf(
                "1. Open Background / App Settings below.",
                "2. Set Battery usage to 'Unrestricted' (or disable battery optimization).",
                "3. Allow background activity or autostart if your device shows that option."
            )
        }

        return OemGuidanceProfile(
            family = family,
            shortName = shortName,
            displayName = displayName,
            deviceLabel = deviceLabel,
            deviceBadge = deviceBadge,
            hasResolvableOemScreen = hasResolvableOemScreen,
            requiresSpecialBackgroundConfig = specialOem,
            dialogHeadline = "Background Battery Permission",
            protectionTitle = "Background Battery Permission",
            whyNeeded = "Allowing unrestricted battery usage prevents Android from pausing or stopping FocusGuard in the background.",
            actionSummary = "Allow unrestricted background battery usage so protection stays active",
            shortToast = "Set FocusGuard battery usage to 'Unrestricted'",
            autostartInstructions = autostartSteps,
            batteryCardTitle = "Step 1: Unrestricted Battery Usage",
            batteryCardDescription = "Prevent Android battery optimization from pausing FocusGuard while running in the background."
        )
    }

    private fun safeCanResolve(
        spec: IntentCandidateSpec,
        canResolve: (IntentCandidateSpec) -> Boolean
    ): Boolean = try {
        canResolve(spec)
    } catch (_: Throwable) {
        false
    }

    // ── Runtime Android Capability & Intent API ───────────────────────────────

    fun getCurrentFamily(): OemFamily = classifyFamily(Build.MANUFACTURER, Build.BRAND)

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return try {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Throwable) {
            false
        }
    }

    fun hasResolvableAutostartSettings(context: Context): Boolean {
        val candidates = autostartCandidateSpecs(getCurrentFamily())
        return candidates.any { canResolveSpec(context, it) }
    }

    fun hasInstalledOemPowerManager(context: Context): Boolean {
        val pm = context.packageManager
        return OemPackages.OEM_SECURITY_PACKAGES.any { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /**
     * Capability-based check used to decide whether this device needs extra OEM background
     * survival configuration beyond standard Android protections.
     */
    fun requiresOemBackgroundConfiguration(context: Context): Boolean =
        hasResolvableAutostartSettings(context) || hasInstalledOemPowerManager(context)

    fun getGuidanceProfile(context: Context): OemGuidanceProfile =
        buildGuidanceProfile(
            manufacturer = Build.MANUFACTURER,
            brand = Build.BRAND,
            model = Build.MODEL,
            hasResolvableOemScreen = hasResolvableAutostartSettings(context),
            hasInstalledOemPowerManager = hasInstalledOemPowerManager(context)
        )

    fun getAutostartIntent(context: Context): Intent {
        val spec = resolveAutostartSpec(
            manufacturer = Build.MANUFACTURER,
            brand = Build.BRAND,
            packageName = context.packageName,
            canResolve = { canResolveSpec(context, it) }
        )
        return toIntent(spec)
    }

    fun getBatterySettingsIntent(context: Context): Intent {
        val spec = resolveBatterySettingsSpec(
            manufacturer = Build.MANUFACTURER,
            brand = Build.BRAND,
            packageName = context.packageName,
            isBatteryOptimizationIgnored = isBatteryOptimizationIgnored(context),
            canResolve = { canResolveSpec(context, it) }
        )
        return toIntent(spec)
    }

    @SuppressLint("BatteryLife")
    fun getDirectBatteryExemptionIntent(context: Context): Intent {
        val spec = resolveDirectBatteryExemptionSpec(
            packageName = context.packageName,
            canResolve = { canResolveSpec(context, it) }
        )
        return toIntent(spec)
    }

    fun getAccessibilitySettingsIntent(context: Context): Intent {
        val spec = resolveAccessibilitySpec { canResolveSpec(context, it) }
        return toIntent(spec)
    }

    fun getAppDetailsIntent(context: Context): Intent =
        toIntent(appDetailsSpec(context.packageName))

    fun openAutostartSettings(context: Context): Boolean {
        val candidates = autostartCandidateSpecs(getCurrentFamily())
            .map { toIntent(it) }
            .filter { canResolveIntent(context, it) }
        val fallback = listOf(getAppDetailsIntent(context))
        return launchFirstResolvable(context, candidates + fallback)
    }

    @SuppressLint("BatteryLife")
    fun openDirectBatterySettings(context: Context): Boolean {
        val pkg = context.packageName
        val orderedSpecs = buildList {
            if (!isBatteryOptimizationIgnored(context)) {
                add(requestIgnoreBatterySpec(pkg))
            }
            addAll(autostartCandidateSpecs(getCurrentFamily()))
            add(ignoreBatterySettingsSpec())
            add(appDetailsSpec(pkg))
        }
        return launchFirstResolvableSpecs(context, orderedSpecs)
    }

    @SuppressLint("BatteryLife")
    fun requestBatteryOptimizationExemption(context: Context): Boolean {
        val pkg = context.packageName
        val orderedSpecs = listOf(
            requestIgnoreBatterySpec(pkg),
            ignoreBatterySettingsSpec(),
            appDetailsSpec(pkg)
        )
        return launchFirstResolvableSpecs(context, orderedSpecs)
    }

    fun openAppDetailsSettings(context: Context): Boolean =
        launchSafely(context, getAppDetailsIntent(context))

    fun openAccessibilitySettings(context: Context): Boolean =
        launchFirstResolvableSpecs(
            context,
            listOf(
                accessibilitySettingsSpec(),
                IntentCandidateSpec(action = Settings.ACTION_SETTINGS)
            )
        )

    private fun launchFirstResolvableSpecs(
        context: Context,
        specs: List<IntentCandidateSpec>
    ): Boolean {
        val resolvable = specs.map(::toIntent).filter { canResolveIntent(context, it) }
        if (launchFirstResolvable(context, resolvable)) return true
        // Last resort if package visibility / resolver behaved unexpectedly
        return launchSafely(context, getAppDetailsIntent(context))
    }

    private fun launchFirstResolvable(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            if (launchSafely(context, intent)) return true
        }
        return false
    }

    private fun launchSafely(context: Context, intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Log.d(TAG, "Activity not found for ${intent.component ?: intent.action}: ${e.message}")
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission denied launching ${intent.component ?: intent.action}: ${e.message}")
            false
        } catch (e: Exception) {
            Log.w(TAG, "Failed to launch ${intent.component ?: intent.action}: ${e.message}")
            false
        }
    }

    private fun canResolveSpec(context: Context, spec: IntentCandidateSpec): Boolean =
        canResolveIntent(context, toIntent(spec))

    private fun canResolveIntent(context: Context, intent: Intent): Boolean {
        return try {
            val pm = context.packageManager ?: return false
            val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            if (resolved != null) {
                resolved.activityInfo?.exported != false ||
                    resolved.activityInfo?.packageName == context.packageName
            } else {
                val matches = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                matches.any { it.activityInfo?.exported != false }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Intent resolution failed for ${intent.component ?: intent.action}: ${e.message}")
            false
        }
    }

    private fun toIntent(spec: IntentCandidateSpec): Intent {
        return Intent().apply {
            spec.action?.let { action = it }
            if (spec.packageName != null && spec.className != null) {
                component = ComponentName(spec.packageName, spec.className)
            }
            spec.category?.let { addCategory(it) }
            spec.dataUri?.let { data = Uri.parse(it) }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }
}
