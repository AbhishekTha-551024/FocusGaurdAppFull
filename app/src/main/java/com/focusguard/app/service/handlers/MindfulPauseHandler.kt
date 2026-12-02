package com.focusguard.app.service.handlers

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.data.repository.MindfulRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.overlay.manager.BlockOverlayManager
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MindfulPauseHandler @Inject constructor(
    private val mindfulRepository: MindfulRepository,
    private val overlayManager: BlockOverlayManager,
    private val sessionBlockManager: SessionBlockManager
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mindfulExpiryRunnables = ConcurrentHashMap<String, Runnable>()

    /**
     * Determines whether the incoming event should trigger a Mindful Pause overlay.
     * Evaluated with zero allocations on the non-intercept path.
     */
    fun shouldIntercept(
        pkg: String,
        isHardBlocked: Boolean,
        isPackageChanged: Boolean,
        isWindowTransition: Boolean
    ): Boolean {
        if (isHardBlocked || !mindfulRepository.isPackageMindful(pkg)) {
            return false
        }
        if (mindfulRepository.isAllowanceActive(pkg)) {
            return false
        }
        return !overlayManager.isOverlayShowing && (isPackageChanged || isWindowTransition)
    }

    /**
     * Displays the Mindful Pause overlay and wires allowance expiry and walk-away callbacks.
     */
    fun showMindfulPause(
        pkg: String,
        appLabel: String,
        isForegroundPackage: () -> Boolean,
        onTriggerBlock: (BlockReason) -> Unit,
        onForceClose: (String) -> Unit
    ) {
        Log.i(TAG, "Mindful Pause triggered for $pkg ($appLabel)")

        val durationMinutes = mindfulRepository.configuredAllowanceMinutes(pkg)
        overlayManager.showMindfulPauseOverlay(
            appName = appLabel,
            breathingDurationSeconds = mindfulRepository.configuredBreathSeconds.value,
            allowanceMinutes = durationMinutes,
            onAllowanceGranted = {
                mindfulRepository.grantAllowance(pkg, durationMinutes)
                scheduleAllowanceExpiry(
                    pkg = pkg,
                    appLabel = appLabel,
                    durationMinutes = durationMinutes,
                    isForegroundPackage = isForegroundPackage,
                    isOverlayShowing = { overlayManager.isOverlayShowing },
                    onTriggerBlock = onTriggerBlock
                )
            },
            onWalkAway = {
                if (!sessionBlockManager.isSessionCurrentlyActive()) onForceClose(pkg)
            }
        )
    }

    fun scheduleAllowanceExpiry(
        pkg: String,
        appLabel: String,
        durationMinutes: Int,
        isForegroundPackage: () -> Boolean,
        isOverlayShowing: () -> Boolean,
        onTriggerBlock: (BlockReason) -> Unit
    ) {
        val prevRunnable = mindfulExpiryRunnables[pkg]
        if (prevRunnable != null) {
            mainHandler.removeCallbacks(prevRunnable)
        }
        val r = Runnable {
            mindfulRepository.revokeAllowance(pkg)
            if (isForegroundPackage() && !isOverlayShowing()) {
                Log.i(TAG, "Mindful allowance expired for $pkg -> Triggering conscious re-block and closing app!")
                onTriggerBlock(
                    BlockReason.MindfulAllowanceEnded(
                        sourceApp = TriggerAppInfo(pkg, appLabel),
                        allowanceMinutes = durationMinutes
                    )
                )
            }
            mindfulExpiryRunnables.remove(pkg)
        }
        mindfulExpiryRunnables[pkg] = r
        mainHandler.postDelayed(r, durationMinutes * 60 * 1000L)
    }

    fun cancelAll() {
        mindfulExpiryRunnables.values.forEach { mainHandler.removeCallbacks(it) }
        mindfulExpiryRunnables.clear()
    }

    private companion object {
        const val TAG = "FocusGuardService"
    }
}
