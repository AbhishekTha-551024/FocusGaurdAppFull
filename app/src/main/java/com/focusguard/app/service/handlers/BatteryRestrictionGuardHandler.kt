package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.focusguard.app.R
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.domain.policy.BatteryRestrictionDecision
import com.focusguard.app.domain.policy.BatteryRestrictionPolicy
import com.focusguard.app.domain.usecase.ShouldBlockBatteryRestrictionUseCase
import com.focusguard.app.service.utils.AccessibilityScreenSnapshot
import com.focusguard.app.service.utils.BatteryRestrictionScreenMatcher
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Settings"

/**
 * Click-level guard for FocusGuard's battery / background usage settings.
 * Allows opening the page and selecting Unrestricted / Optimized; blocks only clicking Restricted
 * for FocusGuard while protection or Deep Focus is active.
 */
@Singleton
class BatteryRestrictionGuardHandler @Inject constructor(
    private val shouldBlockBatteryRestrictionUseCase: ShouldBlockBatteryRestrictionUseCase,
    private val sessionBlockManager: SessionBlockManager
) {
    private var lastBatteryRestrictBlockTimestamp: Long = 0L

    fun process(
        service: AccessibilityService,
        eventType: Int,
        screenSnapshot: AccessibilityScreenSnapshot,
        clickedText: String,
        pkg: String,
        className: String,
        isAuthorizedTeardown: Boolean,
        isWithinGrace: Boolean,
        nowRealtime: Long,
        getCachedAppLabel: (String) -> String,
        onHandleSecurityTamper: (reason: BlockReason, customToastMessage: String?) -> Unit
    ): Boolean {
        if (eventType != AccessibilityEvent.TYPE_VIEW_CLICKED) return false
        if (!BatteryRestrictionScreenMatcher.isRestrictActionClick(clickedText)) return false
        if (!BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(screenSnapshot)) return false

        val decision = shouldBlockBatteryRestrictionUseCase(
            isDeepFocusSessionActive = sessionBlockManager.isSessionCurrentlyActive(),
            isAuthorizedTeardown = isAuthorizedTeardown,
            isWithinOnboardingOrActivationGrace = isWithinGrace,
            isFocusGuardBatteryScreen = true,
            isRestrictActionClicked = true
        )
        if (decision !is BatteryRestrictionDecision.Block) return false

        if (BatteryRestrictionPolicy.isBlockDue(lastBatteryRestrictBlockTimestamp, nowRealtime, Timings.TRANSITION_DEBOUNCE_MS)) {
            lastBatteryRestrictBlockTimestamp = nowRealtime
            Log.w(TAG, "BLOCKING FocusGuard battery restriction click (cls: $className)")
            onHandleSecurityTamper(
                BlockReason.SettingsTamper.BatteryRestrictionBlocked(
                    sourceApp = TriggerAppInfo(pkg, getCachedAppLabel(pkg))
                ),
                service.getString(R.string.toast_battery_restriction_protected)
            )
        } else {
            Log.d(TAG, "Battery restriction block debounced while Settings transitions")
        }
        return true
    }
}
