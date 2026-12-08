package com.example.playhub.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val role: String = "user",
    val preferredLanguage: String = "en",
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeveloperProfileDto(
    @DocumentId val id: String = "",
    val developerId: String = "",
    val uid: String = "",
    val fullName: String = "",
    val developerName: String = "",
    val email: String = "",
    val profileImageUrl: String = "",
    val contactInfo: String = "",
    val accountStatus: String = "PENDING",
    val approvalStatus: String = "PENDING_REVIEW",
    val rejectionReason: String = "",
    val totalViews: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WishlistItemDto(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appName: String = "",
    val developerName: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DownloadRecordDto(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appName: String = "",
    val versionName: String = "",
    val versionCode: Long = 1L,
    val installedVersionCode: Long? = null,
    val sha256Checksum: String? = null,
    @ServerTimestamp val downloadedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotificationDto(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val appId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppCategoryDto(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val titleHi: String = "",
    val appType: String = "APP",
    val active: Boolean = true,
    val sortOrder: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class MarketplaceAppDto(
    @DocumentId val id: String = "",
    val packageName: String = "",
    val name: String = "",
    val developerId: String = "",
    val developerUid: String = "",
    val developerName: String = "",
    val categoryId: String = "",
    val categoryLabel: String = "",
    val appType: String = "APP",
    val shortDescription: String = "",
    val fullDescription: String = "",
    val whatsNew: String = "",
    val ratingAverage: Double = 0.0,
    val ratingCount: Long = 0L,
    val downloadCountLabel: String = "0",
    val downloadCountNumeric: Long = 0L,
    val viewCount: Long = 0L,
    val currentVersionName: String = "1.0.0",
    val currentVersionCode: Long = 1L,
    val fileSizeLabel: String = "10 MB",
    val androidCompatibility: String = "Android 8.0+",
    val contentRating: String = "Everyone",
    val approvalStatus: String = "APPROVED",
    val rejectionReason: String? = null,
    val published: Boolean = false,
    val forYou: Boolean = false,
    val recommended: Boolean = false,
    val trending: Boolean = false,
    val editorsChoice: Boolean = false,
    val featured: Boolean = false,
    val recentlyAdded: Boolean = false,
    val chartRank: Long? = null,
    val publishedOrderScore: Long = 0L,
    val accentColorHex: Long = 0xFF16834CL,
    val iconGlyph: String = "TASK_FLOW",
    val iconUrl: String? = null,
    val featureBannerUrl: String? = null,
    val screenshotUrls: List<String> = emptyList(),
    val latestSha256: String? = null,
    val latestApkStoragePath: String? = null,
    val latestDownloadUrl: String? = null,
    val monetizationTier: String = "FREE",
    val priceDisplay: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppVersionDto(
    @DocumentId val id: String = "",
    val appId: String = "",
    val developerUid: String = "",
    val packageName: String = "",
    val versionName: String = "",
    val versionCode: Long = 1L,
    val releaseNotes: String = "",
    val minAndroidVersion: String = "Android 8.0+",
    val fileSizeLabel: String = "10 MB",
    val fileSizeBytes: Long = 0L,
    val sha256Checksum: String = "",
    val apkStoragePath: String? = null,
    val apkDownloadUrl: String? = null,
    val securityStatus: String = "PENDING",
    val approvedAndPublished: Boolean = false,
    val rejectionReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppReviewDto(
    @DocumentId val id: String = "",
    val appId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val publishedApp: Boolean = true,
    val helpfulCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppReportDto(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appName: String = "",
    val reporterId: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminSettingsDto(
    @DocumentId val id: String = "",
    val maintenanceMode: Boolean = false,
    val requireApkChecksum: Boolean = true,
    val allowDeveloperRegistrations: Boolean = true,
    val monetizationEnabled: Boolean = true,
    val featuredBannerTitle: String = "PLAYHUB Editorial",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogDto(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
