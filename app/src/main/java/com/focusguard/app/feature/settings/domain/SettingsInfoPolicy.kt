package com.focusguard.app.feature.settings.domain

/**
 * Versioned bundled announcement / changelog entry.
 */
data class NoticeMeta(
    val id: String,
    val version: String,
    val dateLabel: String
)

/**
 * Pure unread badge calculation for bundled Settings Notices.
 */
object NoticeUnreadPolicy {
    val bundledNotices: List<NoticeMeta> = listOf(
        NoticeMeta(id = "notice_theme_icons", version = "1.6.2", dateLabel = "Current"),
        NoticeMeta(id = "notice_dial_allowed", version = "1.6.1", dateLabel = "Previous"),
        NoticeMeta(id = "notice_local_privacy", version = "1.6.0", dateLabel = "Baseline")
    )

    val latestVersion: String
        get() = bundledNotices.firstOrNull()?.version.orEmpty()

    fun hasUnread(lastReadVersion: String, latest: String = latestVersion): Boolean {
        if (latest.isBlank()) return false
        return lastReadVersion.trim() != latest.trim()
    }
}

/**
 * Localized FAQ entry supplied from string resources for pure search/filtering.
 */
data class FaqEntry(
    val id: String,
    val categoryKey: String,
    val question: String,
    val answer: String
)

/**
 * Case-insensitive token matching for the Settings FAQ accordion.
 */
object FaqSearchPolicy {
    fun filter(
        entries: List<FaqEntry>,
        query: String,
        selectedCategoryKey: String? = null
    ): List<FaqEntry> {
        val normalizedQuery = query.trim().lowercase()
        val terms = if (normalizedQuery.isEmpty()) emptyList() else normalizedQuery.split(Regex("\\s+"))
        return entries.filter { entry ->
            val categoryOk = selectedCategoryKey.isNullOrBlank() ||
                selectedCategoryKey == CATEGORY_ALL ||
                entry.categoryKey == selectedCategoryKey
            if (!categoryOk) return@filter false
            if (terms.isEmpty()) return@filter true
            val haystack = "${entry.question} ${entry.answer}".lowercase()
            terms.all { term -> haystack.contains(term) }
        }
    }

    const val CATEGORY_ALL = "all"
}

/**
 * Formats an opt-in user feedback email draft without exposing unnecessary identifiers.
 * When [includeDeviceInfo] is true, attaches ONLY app version, Android version, and device model.
 */
object FeedbackDraftPolicy {
    const val FEEDBACK_RECIPIENT = "support@focusguard.invalid"

    fun buildSubject(categoryLabel: String): String {
        val clean = categoryLabel.trim().ifEmpty { "General" }
        return "FocusGuard Feedback · $clean"
    }

    fun buildBody(
        userMessage: String,
        includeDeviceInfo: Boolean,
        appVersion: String,
        androidVersion: String,
        deviceModel: String
    ): String {
        val trimmed = userMessage.trim()
        val sb = StringBuilder()
        if (trimmed.isNotEmpty()) {
            sb.append(trimmed)
        } else {
            sb.append("[Write your feedback or issue steps here]")
        }
        if (includeDeviceInfo) {
            sb.append("\n\n---\nDevice info (opt-in):")
            sb.append("\nApp version: ").append(appVersion.trim().ifEmpty { "unknown" })
            sb.append("\nAndroid version: ").append(androidVersion.trim().ifEmpty { "unknown" })
            sb.append("\nDevice model: ").append(deviceModel.trim().ifEmpty { "unknown" })
        }
        return sb.toString()
    }
}

/**
 * Bundled open-source attribution entry for the lightweight About -> Licenses viewer.
 */
data class OssLicenseEntry(
    val name: String,
    val license: String,
    val summary: String
)

object OssLicensesCatalog {
    val entries: List<OssLicenseEntry> = listOf(
        OssLicenseEntry(
            name = "Kotlin & Kotlin Coroutines",
            license = "Apache License 2.0",
            summary = "JetBrains s.r.o. and contributors"
        ),
        OssLicenseEntry(
            name = "Jetpack Compose, Material 3, Room & DataStore",
            license = "Apache License 2.0",
            summary = "The Android Open Source Project (AndroidX)"
        ),
        OssLicenseEntry(
            name = "Dagger & Hilt",
            license = "Apache License 2.0",
            summary = "Google LLC"
        ),
        OssLicenseEntry(
            name = "Inter Font Family",
            license = "SIL Open Font License 1.1",
            summary = "Rasmus Andersson (bundled OFL typography)"
        ),
        OssLicenseEntry(
            name = "JetBrains Mono Font Family",
            license = "SIL Open Font License 1.1",
            summary = "JetBrains s.r.o. (bundled tabular numerals)"
        ),
        OssLicenseEntry(
            name = "Firebase Auth & Firestore SDKs",
            license = "Apache License 2.0",
            summary = "Google LLC (optional cloud accountability sync)"
        )
    )
}
