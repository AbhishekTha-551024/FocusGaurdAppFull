package com.focusguard.app.domain.policy

import com.focusguard.app.core.model.ChallengeType

/**
 * Pure Kotlin map of what needs FocusGuard Pro.
 *
 * FREE forever (never gated): unlimited app/website/keyword blocks, Reels & Shorts blocker, daily limits,
 * schedules, mindful apps, Deep Focus, custom overlay wallpaper, Daily Quotes & bookmarks, auto-block new
 * apps, adult/incognito guard, 1-day Uninstall Protection, the 24-hour wait challenge and Support Code.
 *
 * PRO: multi-day Uninstall Protection (strict lock), Accountability Partner and the Typing Pledge challenge.
 *
 * Grandfathering: only ACTIVATING a new Pro lock is gated. Anything a user already has keeps working
 * after a downgrade and is never removed by this policy.
 */
object ProFeatureGatePolicy {

    /** Free users can arm Uninstall Protection for up to this many days. */
    const val FREE_UNINSTALL_PROTECTION_MAX_DAYS = 1

    /** The challenge free users start with and can always switch to. */
    val FREE_CHALLENGE_TYPE: ChallengeType = ChallengeType.DELAY

    fun isUninstallDurationPro(days: Int): Boolean = days > FREE_UNINSTALL_PROTECTION_MAX_DAYS

    fun isChallengeTypePro(type: ChallengeType): Boolean = when (type) {
        ChallengeType.TYPING, ChallengeType.PARTNER -> true
        ChallengeType.DELAY -> false
    }

    /** True when arming Uninstall Protection for [days] must open the Pro flow instead. */
    fun requiresProForUninstallDays(isPro: Boolean, days: Int): Boolean =
        !isPro && isUninstallDurationPro(days)

    /**
     * True when switching to [requested] must open the Pro flow instead.
     * Keeping the type the user already has ([current]) is always allowed (grandfathering).
     */
    fun requiresProForChallenge(isPro: Boolean, requested: ChallengeType, current: ChallengeType): Boolean =
        !isPro && requested != current && isChallengeTypePro(requested)
}
