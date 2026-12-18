package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
enum class AppStatus(val raw: String, val label: String) {
    PENDING("pending", "Pending Review"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    REMOVED("removed", "Removed"),
    BLOCKED("blocked", "Blocked");

    companion object {
        fun fromRaw(raw: String?): AppStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING
    }
}

@Keep
enum class UpdateApprovalStatus(val raw: String, val label: String) {
    PENDING("pending", "Pending Approval"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromRaw(raw: String?): UpdateApprovalStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING
    }
}

@Keep
enum class NotificationType(val raw: String) {
    UPLOAD_SUBMITTED("upload_submitted"),
    APP_APPROVED("app_approved"),
    APP_REJECTED("app_rejected"),
    APP_UPDATE("app_update"),
    ACCOUNT_ALERT("account_alert");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.raw == raw } ?: ACCOUNT_ALERT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val developerBio: String = "",
    val profileCompleted: Boolean = false,
    val verifiedBadge: Boolean = false,
    val suspended: Boolean = false,
    val role: String = "user",
    val savedAppIds: List<String> = emptyList(),
    val totalDownloads: Long = 0L,
    val uploadedCount: Long = 0L,
    val fcmToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveName: String
        get() = displayName.ifBlank { username.ifBlank { "Publisher" } }

    val canUploadApks: Boolean
        get() = !suspended && profileCompleted && username.trim().length >= 3

    val adminAccess: Boolean
        get() = role == "admin"
}

@Keep
@IgnoreExtraProperties
data class PublicCreator(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val developerBio: String = "",
    val verifiedBadge: Boolean = false,
    val suspended: Boolean = false,
    val uploadedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveName: String
        get() = displayName.ifBlank { username.ifBlank { "Creator" } }
}

@Keep
@IgnoreExtraProperties
data class AppCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val iconKey: String = "apps",
    val description: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    val appCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ApplicationListing(
    @DocumentId val id: String = "",
    val uploaderId: String = "",
    val uploaderName: String = "",
    val uploaderUsername: String = "",
    val name: String = "",
    val packageName: String = "",
    val shortDescription: String = "",
    val fullDescription: String = "",
    val category: String = "Other",
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val whatsNew: String = "",
    val developerName: String = "",
    val appSizeBytes: Long = 0L,
    val minAndroidVersion: String = "8.0",
    val minSdk: Long = 26L,
    val iconUrl: String = "",
    val screenshotUrls: List<String> = emptyList(),
    val apkUrl: String = "",
    val apkSha256: String = "",
    val signingCertSha256: String = "",
    val securityCheckSummary: String = "",
    val status: String = AppStatus.PENDING.raw,
    val rejectionReason: String = "",
    val latestUpdateStatus: String = "",
    val latestUpdateRejectionReason: String = "",
    val latestUpdateRequestId: String = "",
    val featured: Boolean = false,
    val trendingScore: Long = 0L,
    val downloadCount: Long = 0L,
    val averageRating: Double = 0.0,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val appStatus: AppStatus
        get() = AppStatus.fromRaw(status)

    val demoListing: Boolean
        get() = id.startsWith("demo_")
}

@Keep
@IgnoreExtraProperties
data class ApkUpdateRequest(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appName: String = "",
    val packageName: String = "",
    val appIconUrl: String = "",
    val uploaderId: String = "",
    val uploaderName: String = "",
    val uploaderUsername: String = "",
    val uploaderEmail: String = "",
    val previousVersionName: String = "",
    val previousVersionCode: Long = 1L,
    val previousApkUrl: String = "",
    val newVersionName: String = "",
    val newVersionCode: Long = 1L,
    val apkUrl: String = "",
    val apkSha256: String = "",
    val appSizeBytes: Long = 0L,
    val minSdk: Long = 26L,
    val minAndroidVersion: String = "8.0",
    val signingCertSha256: String = "",
    val securityCheckSummary: String = "",
    val updateNotes: String = "",
    val status: String = UpdateApprovalStatus.PENDING.raw,
    val adminId: String = "",
    val adminReviewedAt: Timestamp? = null,
    val rejectionReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val approvalStatus: UpdateApprovalStatus
        get() = UpdateApprovalStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AppReview(
    @DocumentId val id: String = "",
    val appId: String = "",
    val userId: String = "",
    val username: String = "",
    val userPhotoUrl: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val status: String = "visible",
    val reportCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportItem(
    @DocumentId val id: String = "",
    val targetType: String = "app",
    val targetId: String = "",
    val appId: String = "",
    val reporterId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open",
    val resolutionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DownloadRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appId: String = "",
    val appName: String = "",
    val packageName: String = "",
    val versionName: String = "",
    val versionCode: Long = 1L,
    val appSizeBytes: Long = 0L,
    val sha256: String = "",
    val verified: Boolean = false,
    val localFilePath: String = "",
    val status: String = "completed",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = NotificationType.ACCOUNT_ALERT.raw,
    val relatedAppId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val notificationType: NotificationType
        get() = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class AdminSettings(
    @DocumentId val id: String = "global",
    val maxApkSizeMb: Long = 150L,
    val requirePhoneVerification: Boolean = true,
    val maintenanceMode: Boolean = false,
    val featuredBannerTitle: String = "divu स्टोर्स",
    val featuredBannerSubtitle: String = "Verified Android builds, SHA-256 checked & direct install",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ParsedApkMetadata(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val minAndroidVersion: String,
    val appLabel: String,
    val fileSizeBytes: Long,
    val sha256: String,
    val hasValidArchive: Boolean,
    val hasManifest: Boolean,
    val hasDexCode: Boolean,
    val hasSigningCerts: Boolean,
    val signingCertSha256: String = "",
    val requestedPermissions: List<String>,
    val securitySummary: String,
    val extractedIconBytes: ByteArray? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SortOption(val label: String) {
    TRENDING("Trending"),
    MOST_DOWNLOADED("Most Downloaded"),
    RECENTLY_ADDED("Recently Added"),
    HIGHEST_RATED("Highest Rated")
}

object MarketplaceConstants {
    const val BOOTSTRAP_ADMIN_EMAIL = "jha518379@gmail.com"
    const val MAX_APK_BYTES = 157_286_400L // 150 MB

    val DEFAULT_CATEGORIES: List<AppCategory> = listOf(
        AppCategory(id = "cat_games", name = "Games", slug = "games", iconKey = "games", description = "Action, strategy, puzzle, and indie Android games", sortOrder = 1),
        AppCategory(id = "cat_education", name = "Education", slug = "education", iconKey = "education", description = "Learning, flashcards, coding, and study tools", sortOrder = 2),
        AppCategory(id = "cat_entertainment", name = "Entertainment", slug = "entertainment", iconKey = "entertainment", description = "Streaming, media, comics, and fun apps", sortOrder = 3),
        AppCategory(id = "cat_ai", name = "AI & Artificial Intelligence", slug = "ai-artificial-intelligence", iconKey = "ai", description = "AI assistants, creative generators, and smart tools", sortOrder = 4),
        AppCategory(id = "cat_productivity", name = "Productivity", slug = "productivity", iconKey = "productivity", description = "Notes, task planners, calendars, and focus suites", sortOrder = 5),
        AppCategory(id = "cat_photography", name = "Photography", slug = "photography", iconKey = "photography", description = "Pro cameras, RAW editors, and filters", sortOrder = 6),
        AppCategory(id = "cat_video_editing", name = "Video Editing", slug = "video-editing", iconKey = "video", description = "Timeline editors, screen recorders, and effects", sortOrder = 7),
        AppCategory(id = "cat_music", name = "Music", slug = "music", iconKey = "music", description = "Audio players, DAWs, synthesizers, and podcasts", sortOrder = 8),
        AppCategory(id = "cat_social_media", name = "Social Media", slug = "social-media", iconKey = "social", description = "Communities, feeds, and creator networks", sortOrder = 9),
        AppCategory(id = "cat_communication", name = "Communication", slug = "communication", iconKey = "communication", description = "Encrypted messaging, email, and VoIP clients", sortOrder = 10),
        AppCategory(id = "cat_tools", name = "Tools & Utilities", slug = "tools-utilities", iconKey = "tools", description = "File managers, system monitors, and dev utilities", sortOrder = 11),
        AppCategory(id = "cat_personalization", name = "Personalization", slug = "personalization", iconKey = "personalization", description = "Launchers, icon packs, live wallpapers, and widgets", sortOrder = 12),
        AppCategory(id = "cat_business", name = "Business", slug = "business", iconKey = "business", description = "CRM, invoicing, POS, and team workflows", sortOrder = 13),
        AppCategory(id = "cat_finance", name = "Finance", slug = "finance", iconKey = "finance", description = "Budgets, expense trackers, and portfolio tools", sortOrder = 14),
        AppCategory(id = "cat_lifestyle", name = "Lifestyle", slug = "lifestyle", iconKey = "lifestyle", description = "Travel, cooking, smart home, and daily habits", sortOrder = 15),
        AppCategory(id = "cat_health", name = "Health & Fitness", slug = "health-fitness", iconKey = "health", description = "Workouts, nutrition, sleep, and mindfulness", sortOrder = 16),
        AppCategory(id = "cat_other", name = "Other", slug = "other", iconKey = "other", description = "Experimental builds and specialty Android apps", sortOrder = 17)
    )
}
