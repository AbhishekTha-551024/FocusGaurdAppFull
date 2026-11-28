package com.focusguard.app.domain.usecase

/**
 * Pure Kotlin coordinator for authorized disable / uninstall execution after a friction challenge
 * or emergency support unlock succeeds. Zero android.* dependencies.
 */
object AuthorizedUninstallFlow {

    const val PAYLOAD_LAUNCH_UNINSTALL = "LAUNCH_UNINSTALL"

    /**
     * Disarms uninstall protection first, deactivates Device Admin second, and launches the
     * system uninstaller only when [targetPayload] == [PAYLOAD_LAUNCH_UNINSTALL].
     */
    suspend fun execute(
        targetPayload: String?,
        disarmProtection: suspend () -> Unit,
        deactivateDeviceAdmin: () -> Boolean,
        launchCleanUninstall: () -> Unit
    ) {
        val launchesUninstall = targetPayload == PAYLOAD_LAUNCH_UNINSTALL
        disarmProtection()
        deactivateDeviceAdmin()
        if (launchesUninstall) {
            launchCleanUninstall()
        }
    }
}
