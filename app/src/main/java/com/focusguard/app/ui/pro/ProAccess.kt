package com.focusguard.app.ui.pro

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.focusguard.app.core.model.ChallengeType

/**
 * App-wide Pro entitlement + "open the Pro flow" action for UI gates (crown badges, locked options).
 * Provided once at the activity root so shared dialogs don't need extra parameters.
 * The default is the safe free state with a no-op action.
 */
@Immutable
data class ProAccess(
    val isPro: Boolean = false,
    val openUpgrade: () -> Unit = {},
    /** The globally stored challenge type (for grandfathering); null when not known yet. */
    val currentChallengeType: ChallengeType? = null
)

val LocalProAccess = compositionLocalOf { ProAccess() }
