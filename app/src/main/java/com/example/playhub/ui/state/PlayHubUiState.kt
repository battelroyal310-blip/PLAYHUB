package com.example.playhub.ui.state

import com.example.playhub.data.remote.LiveActivityEvent
import com.example.playhub.domain.localization.AppLanguage
import com.example.playhub.domain.localization.PlayHubStrings
import com.example.playhub.domain.localization.PlayHubTranslations
import com.example.playhub.domain.model.AdminSettingsConfig
import com.example.playhub.domain.model.ApkInspectionMetadata
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppReportItem
import com.example.playhub.domain.model.AppReview
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.AppVersion
import com.example.playhub.domain.model.AuditLogEntry
import com.example.playhub.domain.model.DeveloperProfile
import com.example.playhub.domain.model.DownloadRecord
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.NotificationItem
import com.example.playhub.domain.model.ServiceStatus
import com.example.playhub.domain.model.SortOrder
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole

data class TransferProgressState(
    val activeLabel: String = "",
    val progress: Float = 0f,
    val isInProgress: Boolean = false
)

data class DeveloperDashboardMetrics(
    val totalApps: Int = 0,
    val publishedApps: Int = 0,
    val pendingApps: Int = 0,
    val rejectedApps: Int = 0,
    val totalDownloads: Long = 0L,
    val totalViews: Long = 0L,
    val averageRating: Float = 0f
)

data class PlayHubUiState(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val strings: PlayHubStrings = PlayHubTranslations.get(AppLanguage.ENGLISH),
    val isAuthenticated: Boolean = false,
    val userProfile: UserProfile? = null,
    val developerProfile: DeveloperProfile? = null,
    val isUsingCloudCatalog: Boolean = false,
    val allApps: List<MarketplaceApp> = emptyList(),
    val developerApps: List<MarketplaceApp> = emptyList(),
    val categories: List<AppCategory> = emptyList(),
    val downloadHistory: List<DownloadRecord> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val serviceStatuses: List<ServiceStatus> = emptyList(),
    val wishlistIds: Set<String> = emptySet(),
    val activeAppReviews: Map<String, List<AppReview>> = emptyMap(),
    val activeAppVersions: Map<String, List<AppVersion>> = emptyMap(),
    val searchQuery: String = "",
    val selectedGamesCategoryId: String? = null,
    val selectedAppsCategoryId: String? = null,
    val selectedSearchCategoryId: String? = null,
    val gamesSortOrder: SortOrder = SortOrder.POPULARITY,
    val appsSortOrder: SortOrder = SortOrder.POPULARITY,
    val searchSortOrder: SortOrder = SortOrder.POPULARITY,
    val onlineUsersCount: Int = 0,
    val isRtdbConnected: Boolean = false,
    val liveActivity: List<LiveActivityEvent> = emptyList(),
    val transferProgress: TransferProgressState = TransferProgressState(),
    val lastInspectedApk: ApkInspectionMetadata? = null,
    val adminUsers: List<UserProfile> = emptyList(),
    val adminDevelopers: List<DeveloperProfile> = emptyList(),
    val adminApps: List<MarketplaceApp> = emptyList(),
    val adminCategories: List<AppCategory> = emptyList(),
    val adminReports: List<AppReportItem> = emptyList(),
    val adminSettings: AdminSettingsConfig = AdminSettingsConfig(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val statusBannerMessage: String? = null,
    val readyToInstallApkPath: String? = null,
    val isBusyAction: Boolean = false
) {
    val forYouApps: List<MarketplaceApp>
        get() = allApps.filter { it.isForYou }

    val recommendedApps: List<MarketplaceApp>
        get() = allApps.filter { it.isRecommended }

    val popularGames: List<MarketplaceApp>
        get() = allApps.filter { it.appType == AppType.GAME }.sortedByDescending { it.downloadCountNumeric }

    val trendingApps: List<MarketplaceApp>
        get() = allApps.filter { it.isTrending }

    val topChartApps: List<MarketplaceApp>
        get() = allApps.filter { it.chartRank != null }.sortedBy { it.chartRank }

    val recentlyAddedApps: List<MarketplaceApp>
        get() = allApps.filter { it.isRecentlyAdded }.sortedByDescending { it.publishedOrderScore }

    val editorsChoiceApps: List<MarketplaceApp>
        get() = allApps.filter { it.isEditorsChoice }

    val featuredApps: List<MarketplaceApp>
        get() = allApps.filter { it.isFeatured }

    val filteredGames: List<MarketplaceApp>
        get() = filterAndSort(
            apps = allApps.filter { it.appType == AppType.GAME },
            categoryId = selectedGamesCategoryId,
            query = "",
            sortOrder = gamesSortOrder
        )

    val filteredApps: List<MarketplaceApp>
        get() = filterAndSort(
            apps = allApps.filter { it.appType == AppType.APP },
            categoryId = selectedAppsCategoryId,
            query = "",
            sortOrder = appsSortOrder
        )

    val searchResults: List<MarketplaceApp>
        get() = filterAndSort(
            apps = allApps,
            categoryId = selectedSearchCategoryId,
            query = searchQuery,
            sortOrder = searchSortOrder
        )

    val wishlistApps: List<MarketplaceApp>
        get() = allApps.filter { it.id in wishlistIds }

    val myInstalledApps: List<MarketplaceApp>
        get() = allApps.filter { it.installedVersionCode != null }

    val unreadNotificationCount: Int
        get() = notifications.count { it.isUnread }

    val isAdmin: Boolean
        get() = userProfile?.role == UserRole.ADMIN ||
            userProfile?.email?.equals("dominuz83@gmail.com", ignoreCase = true) == true

    val canSeedCatalog: Boolean
        get() = isAdmin

    val developerMetrics: DeveloperDashboardMetrics
        get() {
            val rated = developerApps.filter { it.ratingCount > 0 }
            val avg = if (rated.isEmpty()) 0f else rated.map { it.ratingAverage }.average().toFloat()
            return DeveloperDashboardMetrics(
                totalApps = developerApps.size,
                publishedApps = developerApps.count { it.isPublished && it.approvalStatus.name == "APPROVED" },
                pendingApps = developerApps.count { it.approvalStatus.name == "PENDING_REVIEW" },
                rejectedApps = developerApps.count { it.approvalStatus.name == "REJECTED" },
                totalDownloads = developerApps.sumOf { it.downloadCountNumeric },
                totalViews = developerApps.sumOf { it.viewCount },
                averageRating = avg
            )
        }

    fun findAppById(appId: String): MarketplaceApp? =
        allApps.firstOrNull { it.id == appId }
            ?: developerApps.firstOrNull { it.id == appId }
            ?: adminApps.firstOrNull { it.id == appId }

    fun reviewsForApp(app: MarketplaceApp): List<AppReview> {
        val cloud = activeAppReviews[app.id].orEmpty()
        return if (cloud.isNotEmpty()) cloud else app.reviews
    }

    fun versionsForApp(app: MarketplaceApp): List<AppVersion> {
        val cloud = activeAppVersions[app.id].orEmpty()
        return if (cloud.isNotEmpty()) cloud else app.versions
    }

    fun similarAppsFor(app: MarketplaceApp): List<MarketplaceApp> =
        allApps.filter { it.id != app.id && (it.categoryId == app.categoryId || it.appType == app.appType) }
            .take(5)

    private fun filterAndSort(
        apps: List<MarketplaceApp>,
        categoryId: String?,
        query: String,
        sortOrder: SortOrder
    ): List<MarketplaceApp> {
        val trimmed = query.trim()
        val filtered = apps.filter { app ->
            val matchesCategory = categoryId == null || app.categoryId == categoryId
            val matchesQuery = trimmed.isEmpty() ||
                app.name.contains(trimmed, ignoreCase = true) ||
                app.developerName.contains(trimmed, ignoreCase = true) ||
                app.categoryLabel.contains(trimmed, ignoreCase = true)
            matchesCategory && matchesQuery
        }
        return when (sortOrder) {
            SortOrder.POPULARITY -> filtered.sortedByDescending { it.downloadCountNumeric }
            SortOrder.LATEST -> filtered.sortedByDescending { it.publishedOrderScore }
        }
    }
}
