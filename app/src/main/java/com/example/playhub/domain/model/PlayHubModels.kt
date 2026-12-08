package com.example.playhub.domain.model

enum class UserRole(val key: String) {
    USER("user"),
    DEVELOPER("developer"),
    ADMIN("admin")
}

enum class DeveloperAccountStatus(val key: String) {
    PENDING("PENDING"),
    ACTIVE("ACTIVE"),
    SUSPENDED("SUSPENDED")
}

enum class AppType {
    APP,
    GAME
}

enum class AppApprovalStatus {
    DRAFT,
    PENDING_REVIEW,
    APPROVED,
    REJECTED,
    SUSPENDED
}

enum class SecurityReviewStatus {
    PENDING,
    VALIDATING,
    PASSED,
    FAILED,
    MANUAL_REVIEW_REQUIRED
}

enum class MonetizationTier {
    FREE,
    PAID,
    PROMOTED
}

enum class ReportStatus(val key: String) {
    OPEN("OPEN"),
    IN_REVIEW("IN_REVIEW"),
    RESOLVED("RESOLVED"),
    DISMISSED("DISMISSED")
}

enum class SortOrder {
    POPULARITY,
    LATEST
}

enum class ServiceConfigState {
    NOT_CONFIGURED,
    CONFIGURED
}

data class ServiceStatus(
    val serviceName: String,
    val phaseLabel: String,
    val state: ServiceConfigState
)

data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val role: UserRole = UserRole.USER,
    val preferredLanguageCode: String = "en",
    val isSuspended: Boolean = false,
    val wishlistAppIds: List<String> = emptyList(),
    val createdAtMillis: Long = 0L
)

data class DeveloperProfile(
    val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val developerName: String = "",
    val email: String = "",
    val profileImageUrl: String = "",
    val contactInfo: String = "",
    val accountStatus: DeveloperAccountStatus = DeveloperAccountStatus.PENDING,
    val accountActive: Boolean = false,
    val approvalStatus: AppApprovalStatus = AppApprovalStatus.PENDING_REVIEW,
    val rejectionReason: String = "",
    val totalViews: Long = 0L
)

data class AppCategory(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val titleHi: String,
    val appType: AppType? = null,
    val active: Boolean = true,
    val sortOrder: Int = 0
)

data class AppVersion(
    val id: String,
    val appId: String,
    val developerUid: String = "",
    val packageName: String = "",
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val minAndroidVersion: String,
    val fileSizeLabel: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val apkStoragePath: String? = null,
    val apkDownloadUrl: String? = null,
    val securityStatus: SecurityReviewStatus,
    val isApprovedAndPublished: Boolean,
    val rejectionReason: String? = null,
    val releasedAtLabel: String
)

data class AppReview(
    val id: String,
    val appId: String,
    val authorName: String,
    val rating: Int,
    val comment: String,
    val createdAtLabel: String,
    val helpfulCount: Int = 0
)

data class DownloadRecord(
    val id: String,
    val appId: String,
    val appName: String,
    val versionName: String,
    val versionCode: Int,
    val downloadedAtLabel: String,
    val installedVersionCode: Int? = null,
    val sha256Checksum: String? = null
)

data class NotificationItem(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val titleHi: String,
    val bodyEn: String,
    val bodyBn: String,
    val bodyHi: String,
    val appId: String? = null,
    val timeLabel: String,
    val isUnread: Boolean = true
)

data class MonetizationConfig(
    val tier: MonetizationTier = MonetizationTier.FREE,
    val priceDisplay: String? = null,
    val paymentGatewayEnabled: Boolean = false
)

data class AppReportItem(
    val id: String,
    val appId: String,
    val appName: String,
    val reporterId: String,
    val reason: String,
    val status: ReportStatus,
    val createdAtLabel: String
)

data class AdminSettingsConfig(
    val id: String = "platform",
    val maintenanceMode: Boolean = false,
    val requireApkChecksum: Boolean = true,
    val allowDeveloperRegistrations: Boolean = true,
    val monetizationEnabled: Boolean = true,
    val featuredBannerTitle: String = "PLAYHUB Editorial",
    val updatedBy: String = ""
)

data class AuditLogEntry(
    val id: String,
    val actorUid: String,
    val actorRole: String,
    val action: String,
    val targetCollection: String,
    val targetId: String,
    val details: String,
    val createdAtLabel: String
)

data class ApkInspectionMetadata(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdkVersion: Int,
    val fileSizeBytes: Long,
    val fileSizeLabel: String,
    val sha256Checksum: String,
    val isZipValid: Boolean
)

enum class AppIconGlyph {
    TASK_FLOW,
    PIXEL_QUEST,
    FIN_LEDGER,
    SOUND_WAVE,
    CODE_PAD,
    STAR_DRIFT,
    HEALTH_PULSE,
    LINGUA_LOOP,
    MAP_SCOUT,
    BLOCK_CRAFT,
    SCAN_VAULT,
    RHYTHM_DASH
}

data class MarketplaceApp(
    val id: String,
    val packageName: String,
    val name: String,
    val developerId: String,
    val developerUid: String = "",
    val developerName: String,
    val categoryId: String,
    val categoryLabel: String,
    val appType: AppType,
    val shortDescription: String,
    val fullDescription: String,
    val whatsNew: String,
    val ratingAverage: Float,
    val ratingCount: Int,
    val downloadCountLabel: String,
    val downloadCountNumeric: Long,
    val viewCount: Long = 0L,
    val currentVersionName: String,
    val currentVersionCode: Int,
    val installedVersionCode: Int? = null,
    val fileSizeLabel: String,
    val androidCompatibility: String,
    val contentRating: String,
    val approvalStatus: AppApprovalStatus = AppApprovalStatus.APPROVED,
    val rejectionReason: String? = null,
    val isPublished: Boolean = true,
    val isForYou: Boolean = false,
    val isRecommended: Boolean = false,
    val isTrending: Boolean = false,
    val isEditorsChoice: Boolean = false,
    val isFeatured: Boolean = false,
    val isRecentlyAdded: Boolean = false,
    val chartRank: Int? = null,
    val publishedOrderScore: Long,
    val accentColorHex: Long,
    val iconGlyph: AppIconGlyph,
    val iconUrl: String? = null,
    val featureBannerUrl: String? = null,
    val screenshotUrls: List<String> = emptyList(),
    val latestSha256: String? = null,
    val latestApkStoragePath: String? = null,
    val latestDownloadUrl: String? = null,
    val screenshotTitles: List<String>,
    val versions: List<AppVersion>,
    val reviews: List<AppReview>,
    val monetization: MonetizationConfig = MonetizationConfig()
) {
    val hasUpdateAvailable: Boolean
        get() = installedVersionCode != null && currentVersionCode > installedVersionCode
}
