package com.focusguard.app.service.handlers

import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.domain.model.BlockReason

/**
 * Host interface providing service-bound capabilities to [TargetAppPipeline].
 * Implemented directly by [com.focusguard.app.service.FocusGuardAccessibilityService].
 */
interface TargetAppHost {
    fun currentRoot(): AccessibilityNodeInfo?
    fun cachedAppLabel(pkg: String): String
    fun triggerBlock(reason: BlockReason)
    fun forceCloseApp(pkg: String)
    fun isOverlayShowing(): Boolean
}
