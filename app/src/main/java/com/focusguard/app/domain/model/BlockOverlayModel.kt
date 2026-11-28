package com.focusguard.app.domain.model

enum class BlockSeverity {
    PROTECTION,
    CONTENT,
    LIMIT,
    LOCKDOWN,
    PREVIEW
}

enum class BlockPrimaryAction {
    LEAVE_APP,
    CLOSE_OVERLAY
}

enum class BlockSecondaryAction {
    GO_BACK
}

/**
 * Pure reference to a localized Android string resource and optional format arguments.
 */
data class LocalizedText(
    val resId: Int,
    val args: List<Any> = emptyList()
)

data class BlockDetailLine(
    val label: LocalizedText,
    val value: LocalizedText
)

data class BlockOverlayModel(
    val severity: BlockSeverity,
    val categoryLabel: LocalizedText,
    val title: LocalizedText,
    val summary: LocalizedText,
    val detailLines: List<BlockDetailLine>,
    val nextStep: LocalizedText,
    val primaryAction: BlockPrimaryAction,
    val secondaryAction: BlockSecondaryAction? = null
)

object MaskingUtils {
    /**
     * Masks matched words by preserving only the first visible alphanumeric character
     * followed by asterisks (`a***`), so built-in profile matches never reveal explicit terms.
     */
    fun maskMatchedWord(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "***"
        val firstChar = trimmed.firstOrNull { it.isLetterOrDigit() } ?: trimmed.first()
        val starCount = (trimmed.length - 1).coerceIn(3, 8)
        return firstChar + "*".repeat(starCount)
    }

    /**
     * Masks host/domain display preserving only the first label's initial + TLD indicator
     * when masking is active (`s***.invalid`).
     */
    fun maskDomainOrRule(raw: String): String {
        val clean = raw.trim().lowercase().trimEnd('.')
        if (clean.isEmpty()) return "***"
        val dotIdx = clean.lastIndexOf('.')
        if (dotIdx <= 0 || dotIdx >= clean.length - 1) {
            return maskMatchedWord(clean)
        }
        val first = clean.firstOrNull { it.isLetterOrDigit() } ?: '*'
        val tld = clean.substring(dotIdx)
        return "$first***$tld"
    }
}
