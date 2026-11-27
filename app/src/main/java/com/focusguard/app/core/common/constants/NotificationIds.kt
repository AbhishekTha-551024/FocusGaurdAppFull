package com.focusguard.app.core.common.constants

/**
 * Centralized registry of foreground service and status bar notification IDs.
 */
object NotificationIds {
    /** Foreground notification ID for Adult Content DNS VPN filter */
    const val ID_VPN_SERVICE = 9001

    /** Notification ID for revoked battery optimization exemption alert */
    const val ID_BATTERY_OPTIMIZATION_ALERT = 9907

    /** Notification ID for active Deep Focus session countdown */
    const val ID_FOCUS_SESSION_ONGOING = 4040

    /** Notification ID for completed Deep Focus session alert */
    const val ID_FOCUS_SESSION_COMPLETED = 4041
}

