package com.focusguard.app.service.handlers

import kotlin.math.abs

/**
 * Pure Kotlin launcher popup and uninstall drop-target classification logic.
 * Zero android.* imports so all real OEM snapshots can be unit-tested on the JVM.
 */
object LauncherPopupNodeMatcher {

    val POPUP_CONTAINER_VIEW_IDS: List<String> get() = LauncherPopupConstants.POPUP_CONTAINER_VIEW_IDS
    val POPUP_ACTION_LABELS: List<String> get() = LauncherPopupConstants.POPUP_ACTION_LABELS

    fun containsFocusGuardToken(raw: String?): Boolean {
        val lower = raw?.lowercase().orEmpty()
        return lower.isNotEmpty() && LauncherPopupConstants.FOCUSGUARD_TOKENS.any { lower.contains(it) }
    }

    fun isPopupActionText(raw: String?): Boolean {
        val lower = raw?.lowercase().orEmpty()
        return lower.isNotEmpty() && POPUP_ACTION_LABELS.any { lower.contains(it) }
    }

    fun findPopupContainer(
        root: LauncherNodeSnapshot,
        screenWidth: Int,
        screenHeight: Int
    ): LauncherNodeSnapshot? {
        LauncherNodeTreeOps.findFirstByViewId(root, POPUP_CONTAINER_VIEW_IDS)?.let { return it }
        val path = LauncherNodeTreeOps.findPathToActionNode(root, ::isPopupActionText) ?: return null
        if (path.size == 1) return path[0]

        for (i in path.size - 2 downTo 0) {
            val candidate = path[i]
            val b = candidate.bounds
            if (b.isEmpty) {
                if (candidate != root || LauncherNodeTreeOps.countSubtreeNodes(candidate) <= 20) return candidate
            } else if (isCompactPopupContainer(b, screenWidth, screenHeight)) {
                return candidate
            }
        }
        return path.last()
    }

    fun isCompactPopupContainer(bounds: LauncherBounds, screenWidth: Int, screenHeight: Int): Boolean {
        if (bounds.isEmpty || screenWidth <= 0 || screenHeight <= 0) return false
        return bounds.width < (screenWidth * 0.92f) && bounds.height < (screenHeight * 0.75f)
    }

    fun hasRealDragUninstallTarget(className: String, root: LauncherNodeSnapshot?): Boolean {
        if (className.contains("DropTarget", ignoreCase = true) ||
            className.contains("DeleteDropTarget", ignoreCase = true) ||
            className.contains("UninstallDropTarget", ignoreCase = true)
        ) {
            return true
        }
        if (root == null) return false

        val dropBar = LauncherNodeTreeOps.findFirstByViewId(root, LauncherPopupConstants.DROP_TARGET_VIEW_IDS)
        if (dropBar != null) {
            val barText = LauncherNodeTreeOps.extractSubtreeText(dropBar)
            if (LauncherPopupConstants.DROP_TARGET_UNINSTALL_LABELS.any { barText.contains(it) }) return true
        }

        val rootText = LauncherNodeTreeOps.extractSubtreeText(root)
        return rootText.contains("drop to uninstall") ||
            rootText.contains("drag to uninstall") ||
            rootText.contains("drag here to uninstall") ||
            rootText.contains("drag up to uninstall")
    }

    fun hasActiveDragIndicators(root: LauncherNodeSnapshot?): Boolean =
        root != null && LauncherNodeTreeOps.findFirstByViewId(root, LauncherPopupConstants.DRAG_INDICATOR_VIEW_IDS) != null

    fun isFocusGuardPresentElsewhere(root: LauncherNodeSnapshot, slot: LauncherBounds, density: Float = 1f): Boolean {
        var foundElsewhere = false
        LauncherNodeTreeOps.visit(root, 400) { node ->
            if (!foundElsewhere) {
                val combined = "${node.text.orEmpty()} ${node.contentDescription.orEmpty()}"
                if (containsFocusGuardToken(combined) && !node.bounds.isEmpty && !boundsMatchesSlot(node.bounds, slot, density)) {
                    foundElsewhere = true
                }
            }
        }
        return foundElsewhere
    }

    internal data class PopupMatchResult(
        val matched: Boolean,
        val branch: String,
        val slotCheck: SlotCheck? = null
    )

    fun hasDesktopIcons(root: LauncherNodeSnapshot, minIconWidth: Int = 72, minIconHeight: Int = 72): Boolean {
        var count = 0
        LauncherNodeTreeOps.visit(root, 400) { node ->
            if (count < 2 && node.bounds.width >= minIconWidth && node.bounds.height >= minIconHeight) {
                val combined = "${node.text.orEmpty()} ${node.contentDescription.orEmpty()}".trim()
                if (combined.isNotBlank() && !isPopupActionText(combined)) count++
            }
        }
        return count >= 2
    }

    fun isPopupForFocusGuard(
        root: LauncherNodeSnapshot,
        popupNode: LauncherNodeSnapshot?,
        isLatchActive: Boolean,
        cachedFgIconBounds: LauncherBounds? = null,
        isCachedBoundsFresh: Boolean = false,
        launcherPackage: String? = null,
        density: Float = 1f,
        seedCenterX: Int? = null,
        seedCenterY: Int? = null
    ): Boolean = evaluatePopupMatch(
        root, popupNode, isLatchActive, cachedFgIconBounds, isCachedBoundsFresh,
        launcherPackage, density, seedCenterX, seedCenterY
    ).matched

    internal fun evaluatePopupMatch(
        root: LauncherNodeSnapshot,
        popupNode: LauncherNodeSnapshot?,
        isLatchActive: Boolean,
        cachedFgIconBounds: LauncherBounds? = null,
        isCachedBoundsFresh: Boolean = false,
        launcherPackage: String? = null,
        density: Float = 1f,
        seedCenterX: Int? = null,
        seedCenterY: Int? = null
    ): PopupMatchResult {
        if (isLatchActive) return PopupMatchResult(true, "latch")
        if (popupNode == null) return PopupMatchResult(false, "nullPopup")
        if (containsFocusGuardToken(LauncherNodeTreeOps.extractSubtreeText(popupNode))) {
            return PopupMatchResult(true, "popupToken")
        }

        if (!popupNode.bounds.isEmpty && cachedFgIconBounds != null && !cachedFgIconBounds.isEmpty) {
            val profile = LauncherPopupAnchorPolicy.profileForPackage(launcherPackage)
            val slotCheck = inspectSlot(root, cachedFgIconBounds, density)
            val fgElsewhere = isFocusGuardPresentElsewhere(root, cachedFgIconBounds, density)
            if (seedCenterX != null && seedCenterY != null && !LauncherPopupAnchorPolicy.isSeedConsistentWithSlot(
                    seedCenterX, seedCenterY,
                    cachedFgIconBounds.left, cachedFgIconBounds.top, cachedFgIconBounds.right, cachedFgIconBounds.bottom
                )
            ) {
                return PopupMatchResult(false, "seedMismatch", slotCheck)
            }
            val seedMatchesFg = seedCenterX != null && seedCenterY != null
            val hasDesktop = hasDesktopIcons(
                root,
                minIconWidth = (cachedFgIconBounds.width * 0.55f).toInt().coerceAtLeast(48),
                minIconHeight = (cachedFgIconBounds.height * 0.55f).toInt().coerceAtLeast(48)
            )
            val expandedEnoughForProfile = popupNode.bounds.width >= (cachedFgIconBounds.width * 1.70f)
            val effectiveProfile = if (profile != null && seedMatchesFg) {
                profile.copy(edgeToleranceWidthRatio = maxOf(profile.edgeToleranceWidthRatio, 0.18f))
            } else {
                profile
            }
            val canEvaluateProfileFrame = effectiveProfile == null || hasDesktop || expandedEnoughForProfile || seedMatchesFg

            if (isCachedBoundsFresh && !slotCheck.isOccupied && !fgElsewhere && canEvaluateProfileFrame) {
                if (effectiveProfile != null && matchesProfile(popupNode.bounds, cachedFgIconBounds, effectiveProfile)) {
                    return PopupMatchResult(true, "vacated_profile", slotCheck)
                }
                if (effectiveProfile == null && isVacatedSlotPopupAligned(popupNode.bounds, cachedFgIconBounds)) {
                    return PopupMatchResult(true, "vacated_aligned", slotCheck)
                }
            }

            val popupBelowOrSame = effectiveProfile == null || !effectiveProfile.vacatesHeldIcon ||
                !slotCheck.isOccupied || popupNode.bounds.centerY >= cachedFgIconBounds.centerY
            if (isCachedBoundsFresh && !slotCheck.occupiedByOtherLabel && !fgElsewhere && popupBelowOrSame && canEvaluateProfileFrame) {
                if (effectiveProfile != null && (expandedEnoughForProfile || seedMatchesFg) &&
                    matchesProfile(popupNode.bounds, cachedFgIconBounds, effectiveProfile)
                ) {
                    return PopupMatchResult(true, "occupied_profile", slotCheck)
                }
                if (effectiveProfile == null &&
                    isPopupSpatiallyAnchoredToSlot(root, popupNode.bounds, cachedFgIconBounds, slotCheck)
                ) {
                    return PopupMatchResult(true, "occupied_spatial", slotCheck)
                }
            }
            return PopupMatchResult(false, "none", slotCheck)
        }

        if (popupNode.bounds.isEmpty && hasAllEmptyBounds(root) && LauncherNodeTreeOps.countSubtreeNodes(root) <= 25) {
            val popupText = LauncherNodeTreeOps.extractSubtreeText(popupNode)
            val rootText = LauncherNodeTreeOps.extractSubtreeText(root)
            if ((isPopupActionText(popupText) || isPopupActionText(rootText)) && containsFocusGuardToken(rootText)) {
                return PopupMatchResult(true, "emptyBoundsFallback")
            }
        }
        return PopupMatchResult(false, "noMatch")
    }

    internal data class SlotCheck(val isOccupied: Boolean, val occupiedByOtherLabel: Boolean)

    private fun matchesProfile(popup: LauncherBounds, fgSlot: LauncherBounds, profile: LauncherPopupProfile): Boolean =
        LauncherPopupAnchorPolicy.matches(
            popupLeft = popup.left, popupTop = popup.top, popupRight = popup.right, popupBottom = popup.bottom,
            iconLeft = fgSlot.left, iconTop = fgSlot.top, iconRight = fgSlot.right, iconBottom = fgSlot.bottom,
            profile = profile
        )

    private fun isVacatedSlotPopupAligned(popup: LauncherBounds, fgSlot: LauncherBounds): Boolean {
        val horizOverlap = popup.left <= fgSlot.right && popup.right >= fgSlot.left
        val horizClose = abs(popup.centerX - fgSlot.centerX) <= (fgSlot.width * 0.85f)
        if (!horizOverlap && !horizClose) return false

        val gapAbove = (fgSlot.top - popup.bottom).toFloat()
        val gapBelow = (popup.top - fgSlot.bottom).toFloat()
        val minGap = -fgSlot.height * 0.50f
        val maxGap = fgSlot.height * 0.75f
        return gapAbove in minGap..maxGap || gapBelow in minGap..maxGap
    }

    internal fun isPopupSpatiallyAnchoredToSlot(
        root: LauncherNodeSnapshot,
        popup: LauncherBounds,
        fgSlot: LauncherBounds,
        slotCheck: SlotCheck
    ): Boolean {
        if (slotCheck.occupiedByOtherLabel) return false
        val horizAligned = popup.left <= fgSlot.right + fgSlot.width * 0.50f &&
            popup.right >= fgSlot.left - fgSlot.width * 0.50f
        if (!horizAligned) return false

        val verticalDist = verticalDistance(popup, fgSlot)
        if (verticalDist > fgSlot.height * 1.50f) return false

        val fgHorizDelta = abs(popup.centerX - fgSlot.centerX)
        val otherClosestDelta = closestOtherLabelledIconHorizDelta(root, popup, fgSlot)
        if (otherClosestDelta != null && otherClosestDelta <= fgHorizDelta) return false

        if (!slotCheck.isOccupied) return true

        // When FocusGuard stays visible in its slot, reject wide popups that straddle fgSlot without
        // aligning to either edge of fgSlot (e.g. a neighbor's wide popup extending across FocusGuard).
        val leftEdgeAligned = abs(popup.left - fgSlot.left) <= (fgSlot.width * 0.35f)
        val rightEdgeAligned = abs(popup.right - fgSlot.right) <= (fgSlot.width * 0.35f)
        val compactCentered = popup.width <= (fgSlot.width * 1.80f) && fgHorizDelta <= (fgSlot.width * 0.50f)
        val nearVerticalBand = verticalDist <= (fgSlot.height * 0.45f)
        return nearVerticalBand && (leftEdgeAligned || rightEdgeAligned || compactCentered)
    }

    private fun verticalDistance(a: LauncherBounds, b: LauncherBounds): Int = when {
        a.bottom <= b.top -> b.top - a.bottom
        a.top >= b.bottom -> a.top - b.bottom
        else -> 0
    }

    private fun closestOtherLabelledIconHorizDelta(root: LauncherNodeSnapshot, popup: LauncherBounds, fgSlot: LauncherBounds): Int? {
        var best: Int? = null
        LauncherNodeTreeOps.visit(root, 400) { node ->
            val combined = "${node.text.orEmpty()} ${node.contentDescription.orEmpty()}"
            if (combined.isNotBlank() && !containsFocusGuardToken(combined) &&
                !isPopupActionText(combined) && !node.bounds.isEmpty && node.bounds != fgSlot
            ) {
                if (verticalDistance(popup, node.bounds) <= fgSlot.height * 2) {
                    val delta = abs(popup.centerX - node.bounds.centerX)
                    if (best == null || delta < best!!) best = delta
                }
            }
        }
        return best
    }

    private fun inspectSlot(root: LauncherNodeSnapshot, slot: LauncherBounds, density: Float): SlotCheck {
        var occupied = false
        var otherLabel = false
        LauncherNodeTreeOps.visit(root, 400) { node ->
            val combined = "${node.text.orEmpty()} ${node.contentDescription.orEmpty()}"
            if (combined.isNotBlank() && !node.bounds.isEmpty && boundsMatchesSlot(node.bounds, slot, density)) {
                occupied = true
                if (!containsFocusGuardToken(combined) && !isPopupActionText(combined)) otherLabel = true
            }
        }
        return SlotCheck(isOccupied = occupied, occupiedByOtherLabel = otherLabel)
    }

    internal fun boundsMatchesSlot(bounds: LauncherBounds, slot: LauncherBounds, density: Float = 1f): Boolean {
        val tol = maxOf((slot.width * 0.08f).toInt(), (4f * density).toInt())
        return abs(bounds.left - slot.left) <= tol &&
            abs(bounds.top - slot.top) <= tol &&
            abs(bounds.right - slot.right) <= tol &&
            abs(bounds.bottom - slot.bottom) <= tol
    }

    private fun hasAllEmptyBounds(root: LauncherNodeSnapshot): Boolean {
        var nonEmpty = false
        LauncherNodeTreeOps.visit(root, 100) { if (!it.bounds.isEmpty) nonEmpty = true }
        return !nonEmpty
    }
}
