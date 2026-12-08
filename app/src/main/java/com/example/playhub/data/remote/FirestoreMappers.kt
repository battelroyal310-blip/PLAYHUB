package com.example.playhub.data.remote

import com.example.playhub.domain.model.AdminSettingsConfig
import com.example.playhub.domain.model.AppApprovalStatus
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppIconGlyph
import com.example.playhub.domain.model.AppReportItem
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.AppVersion
import com.example.playhub.domain.model.AuditLogEntry
import com.example.playhub.domain.model.DeveloperAccountStatus
import com.example.playhub.domain.model.DeveloperProfile
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.MonetizationConfig
import com.example.playhub.domain.model.MonetizationTier
import com.example.playhub.domain.model.ReportStatus
import com.example.playhub.domain.model.SecurityReviewStatus
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole

fun UserProfileDto.toDomain(): UserProfile = UserProfile(
    uid = userId.ifBlank { id },
    displayName = displayName,
    email = email,
    photoUrl = photoUrl,
    role = UserRole.entries.firstOrNull { it.key == role } ?: UserRole.USER,
    preferredLanguageCode = preferredLanguage,
    isSuspended = suspended,
    createdAtMillis = createdAt?.toDate()?.time ?: 0L
)

fun DeveloperProfileDto.toDomain(): DeveloperProfile {
    val parsedAccountStatus = DeveloperAccountStatus.entries.firstOrNull { it.key == accountStatus }
        ?: DeveloperAccountStatus.PENDING
    val parsedApprovalStatus = AppApprovalStatus.entries.firstOrNull { it.name == approvalStatus }
        ?: AppApprovalStatus.PENDING_REVIEW
    return DeveloperProfile(
        id = id.ifBlank { developerId },
        uid = uid,
        fullName = fullName,
        developerName = developerName,
        email = email,
        profileImageUrl = profileImageUrl,
        contactInfo = contactInfo,
        accountStatus = parsedAccountStatus,
        accountActive = parsedAccountStatus == DeveloperAccountStatus.ACTIVE,
        approvalStatus = parsedApprovalStatus,
        rejectionReason = rejectionReason,
        totalViews = totalViews
    )
}

fun AppCategoryDto.toDomain(): AppCategory = AppCategory(
    id = id,
    titleEn = titleEn,
    titleBn = titleBn,
    titleHi = titleHi,
    appType = AppType.entries.firstOrNull { it.name == appType },
    active = active,
    sortOrder = sortOrder.toInt()
)

fun AppVersionDto.toDomain(): AppVersion = AppVersion(
    id = id,
    appId = appId,
    developerUid = developerUid,
    packageName = packageName,
    versionName = versionName,
    versionCode = versionCode.toInt(),
    releaseNotes = releaseNotes,
    minAndroidVersion = minAndroidVersion,
    fileSizeLabel = fileSizeLabel,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
    apkStoragePath = apkStoragePath,
    apkDownloadUrl = apkDownloadUrl,
    securityStatus = SecurityReviewStatus.entries.firstOrNull { it.name == securityStatus }
        ?: SecurityReviewStatus.PENDING,
    isApprovedAndPublished = approvedAndPublished,
    rejectionReason = rejectionReason,
    releasedAtLabel = createdAt?.toDate()?.toString()?.take(10) ?: "Pending"
)

fun MarketplaceAppDto.toDomain(installedVersionCode: Int? = null): MarketplaceApp = MarketplaceApp(
    id = id,
    packageName = packageName,
    name = name,
    developerId = developerId,
    developerUid = developerUid,
    developerName = developerName,
    categoryId = categoryId,
    categoryLabel = categoryLabel,
    appType = AppType.entries.firstOrNull { it.name == appType } ?: AppType.APP,
    shortDescription = shortDescription,
    fullDescription = fullDescription,
    whatsNew = whatsNew,
    ratingAverage = ratingAverage.toFloat(),
    ratingCount = ratingCount.toInt(),
    downloadCountLabel = downloadCountLabel,
    downloadCountNumeric = downloadCountNumeric,
    viewCount = viewCount,
    currentVersionName = currentVersionName,
    currentVersionCode = currentVersionCode.toInt(),
    installedVersionCode = installedVersionCode,
    fileSizeLabel = fileSizeLabel,
    androidCompatibility = androidCompatibility,
    contentRating = contentRating,
    approvalStatus = AppApprovalStatus.entries.firstOrNull { it.name == approvalStatus }
        ?: AppApprovalStatus.APPROVED,
    rejectionReason = rejectionReason,
    isPublished = published,
    isForYou = forYou,
    isRecommended = recommended,
    isTrending = trending,
    isEditorsChoice = editorsChoice,
    isFeatured = featured,
    isRecentlyAdded = recentlyAdded,
    chartRank = chartRank?.toInt(),
    publishedOrderScore = publishedOrderScore,
    accentColorHex = accentColorHex,
    iconGlyph = AppIconGlyph.entries.firstOrNull { it.name == iconGlyph } ?: AppIconGlyph.TASK_FLOW,
    iconUrl = iconUrl,
    featureBannerUrl = featureBannerUrl,
    screenshotUrls = screenshotUrls,
    latestSha256 = latestSha256,
    latestApkStoragePath = latestApkStoragePath,
    latestDownloadUrl = latestDownloadUrl,
    screenshotTitles = if (screenshotUrls.isNotEmpty()) {
        screenshotUrls.indices.map { "Screen ${it + 1}" }
    } else {
        listOf("Overview", "Details", "Activity")
    },
    versions = emptyList(),
    reviews = emptyList(),
    monetization = MonetizationConfig(
        tier = MonetizationTier.entries.firstOrNull { it.name == monetizationTier } ?: MonetizationTier.FREE,
        priceDisplay = priceDisplay,
        paymentGatewayEnabled = false
    )
)

fun AppReportDto.toDomain(): AppReportItem = AppReportItem(
    id = id,
    appId = appId,
    appName = appName,
    reporterId = reporterId,
    reason = reason,
    status = ReportStatus.entries.firstOrNull { it.key == status } ?: ReportStatus.OPEN,
    createdAtLabel = createdAt?.toDate()?.toString()?.take(10) ?: "Recent"
)

fun AdminSettingsDto.toDomain(): AdminSettingsConfig = AdminSettingsConfig(
    id = id.ifBlank { "platform" },
    maintenanceMode = maintenanceMode,
    requireApkChecksum = requireApkChecksum,
    allowDeveloperRegistrations = allowDeveloperRegistrations,
    monetizationEnabled = monetizationEnabled,
    featuredBannerTitle = featuredBannerTitle,
    updatedBy = updatedBy
)

fun AuditLogDto.toDomain(): AuditLogEntry = AuditLogEntry(
    id = id,
    actorUid = actorUid,
    actorRole = actorRole,
    action = action,
    targetCollection = targetCollection,
    targetId = targetId,
    details = details,
    createdAtLabel = createdAt?.toDate()?.toString()?.take(16) ?: "Now"
)
