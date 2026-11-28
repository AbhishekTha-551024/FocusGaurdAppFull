package com.focusguard.app.overlay.manager

import com.focusguard.app.domain.model.BlockOverlayModel
import com.focusguard.app.domain.model.BlockReason

/**
 * Strongly-typed overlay presentation request carrying the domain [BlockReason]
 * and window behavior metadata from decision point to [BlockOverlayManager].
 */
data class BlockOverlayRequest(
    val reason: BlockReason,
    val durationSeconds: Int = 5,
    val customMessage: String? = null,
    val sendHomeOnDismiss: Boolean = true,
    val holdUntilForegroundChanges: Boolean = false,
    val onAttached: () -> Unit = {},
    val onDismissed: () -> Unit = {}
)

/**
 * Live state rendered by the mounted block overlay window.
 * Updating this state in place when a new [BlockReason] arrives avoids WindowManager teardown flicker.
 */
data class ActiveBlockOverlayState(
    val revision: Long,
    val request: BlockOverlayRequest,
    val model: BlockOverlayModel
)

/**
 * Pure decision helper governing how [BlockOverlayManager] handles incoming requests
 * while an overlay is already visible.
 */
internal enum class OverlayUpdateAction {
    MOUNT_NEW,
    UPDATE_IN_PLACE,
    IGNORE_SAME_REASON
}

internal object OverlayUpdatePolicy {
    fun decide(
        isShowing: Boolean,
        currentReason: BlockReason?,
        incomingReason: BlockReason
    ): OverlayUpdateAction {
        if (!isShowing || currentReason == null) return OverlayUpdateAction.MOUNT_NEW
        return if (currentReason == incomingReason) {
            OverlayUpdateAction.IGNORE_SAME_REASON
        } else {
            OverlayUpdateAction.UPDATE_IN_PLACE
        }
    }
}
