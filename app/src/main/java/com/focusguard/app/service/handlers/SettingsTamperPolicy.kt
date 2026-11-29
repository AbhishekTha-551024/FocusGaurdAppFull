package com.focusguard.app.service.handlers

internal enum class SettingsDestructiveAction {
    NONE,
    DISABLE,
    UNINSTALL,
    FORCE_STOP,
    CLEAR_DATA
}

internal object SettingsTamperPolicy {

    fun classifyClickedAction(
        isClick: Boolean,
        clickedText: String,
        checkedToggleClicked: Boolean
    ): SettingsDestructiveAction {
        if (!isClick) return SettingsDestructiveAction.NONE
        if (checkedToggleClicked) return SettingsDestructiveAction.DISABLE

        val text = clickedText.lowercase()
        return when {
            text.contains(":id/force_stop") ||
                text.contains("force stop") ||
                text.contains("फ़ोर्स स्टॉप") ||
                text.contains("जबरन रोकें") ||
                text.contains("إيقاف إجباري") ||
                text.contains("forzar detención") ||
                text.contains("forcer l'arrêt") ||
                text.contains("erzwungenes beenden") -> SettingsDestructiveAction.FORCE_STOP

            text.contains(":id/clear_data") ||
                text.contains(":id/clear_storage") ||
                text.contains("clear data") ||
                text.contains("clear storage") ||
                text.contains("डेटा साफ़ करें") ||
                text.contains("स्टोरेज साफ़ करें") ||
                text.contains("محو البيانات") ||
                text.contains("مسح البيانات") ||
                text.contains("borrar datos") ||
                text.contains("effacer les données") -> SettingsDestructiveAction.CLEAR_DATA

            text.contains(":id/uninstall") ||
                text.contains("uninstall") ||
                text.contains("delete app") ||
                text.contains("remove app") ||
                text.contains("अनइंस्टॉल") ||
                text.contains("इंस्टॉल रद्द") ||
                text.contains("إلغاء التثبيت") ||
                text.contains("desinstalar") ||
                text.contains("désinstaller") -> SettingsDestructiveAction.UNINSTALL

            text.contains("deactivate") ||
                text.contains("disable") ||
                text.contains("turn off") ||
                text.contains("निष्क्रिय") ||
                text.contains("अक्षम") ||
                text.contains("बंद करें") ||
                text.contains("إلغاء التفعيل") ||
                text.contains("تعطيل") ||
                text.contains("desactivar") ||
                text.contains("désactiver") -> SettingsDestructiveAction.DISABLE

            else -> SettingsDestructiveAction.NONE
        }
    }

    fun isSettingsSearchScreen(className: String, hasFocusedSearchControl: Boolean): Boolean =
        className.contains("search", ignoreCase = true) || hasFocusedSearchControl

    fun shouldBlockAccessibilityDisable(
        isAccessibilityScreen: Boolean,
        targetsFocusGuard: Boolean,
        action: SettingsDestructiveAction
    ): Boolean =
        isAccessibilityScreen &&
                targetsFocusGuard &&
                action == SettingsDestructiveAction.DISABLE

    fun shouldBlockDeviceAdminDisable(
        isDeviceAdminScreen: Boolean,
        targetsFocusGuard: Boolean,
        action: SettingsDestructiveAction
    ): Boolean =
        isDeviceAdminScreen &&
                targetsFocusGuard &&
                action == SettingsDestructiveAction.DISABLE

    fun shouldBlockFocusGuardAppAction(
        isFocusGuardAppDetailsPage: Boolean,
        action: SettingsDestructiveAction
    ): Boolean =
        isFocusGuardAppDetailsPage &&
                (action == SettingsDestructiveAction.DISABLE ||
                        action == SettingsDestructiveAction.UNINSTALL ||
                        action == SettingsDestructiveAction.FORCE_STOP ||
                        action == SettingsDestructiveAction.CLEAR_DATA)
}
