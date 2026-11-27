package com.focusguard.app.domain.repository

import com.focusguard.app.domain.policy.UninstallProtectionSnapshot

/**
 * Domain read port exposing the single source of truth for uninstall-protection state.
 */
interface UninstallProtectionStateProvider {
    fun currentUninstallProtectionState(): UninstallProtectionSnapshot
}
