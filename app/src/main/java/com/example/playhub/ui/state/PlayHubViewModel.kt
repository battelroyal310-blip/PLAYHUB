package com.example.playhub.ui.state

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.playhub.data.apk.ApkValidatorAndTransferManager
import com.example.playhub.data.remote.DeveloperAppDraftInput
import com.example.playhub.data.remote.FirestoreAdminRepository
import com.example.playhub.data.remote.FirestoreDeveloperRepository
import com.example.playhub.data.remote.FirestoreMarketplaceRepository
import com.example.playhub.data.remote.ImageKitFolder
import com.example.playhub.data.remote.ImageKitUploadRepository
import com.example.playhub.data.remote.LiveActivityEvent
import com.example.playhub.data.remote.RealtimePresenceRepository
import com.example.playhub.data.repository.Phase1PreviewCatalogRepository
import com.example.playhub.domain.localization.AppLanguage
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
import com.example.playhub.domain.model.ReportStatus
import com.example.playhub.domain.model.ServiceStatus
import com.example.playhub.domain.model.SortOrder
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole
import com.example.playhub.domain.repository.MarketplaceRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class FilterPrefs(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val wishlistIds: Set<String> = emptySet(),
    val searchQuery: String = "",
    val selectedGamesCategoryId: String? = null,
    val selectedAppsCategoryId: String? = null,
    val selectedSearchCategoryId: String? = null,
    val gamesSortOrder: SortOrder = SortOrder.POPULARITY,
    val appsSortOrder: SortOrder = SortOrder.POPULARITY,
    val searchSortOrder: SortOrder = SortOrder.POPULARITY,
    val statusBannerMessage: String? = null,
    val transferProgress: TransferProgressState = TransferProgressState(),
    val lastInspectedApk: ApkInspectionMetadata? = null,
    val readyToInstallApkPath: String? = null,
    val isBusyAction: Boolean = false
)

private data class StorefrontCloudSnapshot(
    val userProfile: UserProfile? = null,
    val developerProfile: DeveloperProfile? = null,
    val remoteApps: List<MarketplaceApp> = emptyList(),
    val developerApps: List<MarketplaceApp> = emptyList(),
    val remoteCategories: List<AppCategory> = emptyList(),
    val remoteWishlistIds: Set<String>? = null,
    val remoteDownloads: List<DownloadRecord>? = null,
    val remoteNotifications: List<NotificationItem>? = null,
    val reviewsByApp: Map<String, List<AppReview>> = emptyMap(),
    val versionsByApp: Map<String, List<AppVersion>> = emptyMap(),
    val onlineUsersCount: Int = 0,
    val liveActivity: List<LiveActivityEvent> = emptyList()
)

private data class AdminCloudSnapshot(
    val users: List<UserProfile> = emptyList(),
    val developers: List<DeveloperProfile> = emptyList(),
    val apps: List<MarketplaceApp> = emptyList(),
    val categories: List<AppCategory> = emptyList(),
    val reports: List<AppReportItem> = emptyList(),
    val settings: AdminSettingsConfig = AdminSettingsConfig(),
    val auditLogs: List<AuditLogEntry> = emptyList()
)

class PlayHubViewModel(
    private val previewRepository: MarketplaceRepository = Phase1PreviewCatalogRepository(),
    private val firestoreRepository: FirestoreMarketplaceRepository? = null,
    private val developerRepository: FirestoreDeveloperRepository? = null,
    private val adminRepository: FirestoreAdminRepository? = null,
    private val rtdbRepository: RealtimePresenceRepository? = null,
    private val imageKitRepository: ImageKitUploadRepository? = null,
    private val apkTransferManager: ApkValidatorAndTransferManager? = null,
    private val appContext: Context? = null,
    private val currentUser: FirebaseUser? = null,
    initialLanguage: AppLanguage = AppLanguage.ENGLISH
) : ViewModel() {

    private val prefs = MutableStateFlow(FilterPrefs(language = initialLanguage))
    private val cloudState = MutableStateFlow(StorefrontCloudSnapshot())
    private val adminState = MutableStateFlow(AdminCloudSnapshot())
    private var appDetailObserverJob: Job? = null
    private var adminObserverJob: Job? = null

    init {
        val repo = firestoreRepository
        val user = currentUser
        if (repo != null && user != null) {
            startCloudSync(repo, user, initialLanguage.code)
        }
    }

    val uiState: StateFlow<PlayHubUiState> = combine(
        previewRepository.observePublishedApps(),
        previewRepository.observeCategories(),
        previewRepository.observeDownloadHistory(),
        previewRepository.observeNotifications(),
        previewRepository.observeServiceStatuses(),
        prefs,
        cloudState,
        adminState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val previewApps = values[0] as List<MarketplaceApp>
        @Suppress("UNCHECKED_CAST")
        val previewCategories = values[1] as List<AppCategory>
        @Suppress("UNCHECKED_CAST")
        val previewDownloads = values[2] as List<DownloadRecord>
        @Suppress("UNCHECKED_CAST")
        val previewNotifications = values[3] as List<NotificationItem>
        @Suppress("UNCHECKED_CAST")
        val previewStatuses = values[4] as List<ServiceStatus>
        val p = values[5] as FilterPrefs
        val cloud = values[6] as StorefrontCloudSnapshot
        val admin = values[7] as AdminCloudSnapshot

        val usingCloudCatalog = cloud.remoteApps.isNotEmpty()
        val rawApps = if (usingCloudCatalog) cloud.remoteApps else previewApps
        val activeDownloads = cloud.remoteDownloads ?: previewDownloads
        val activeApps = if (appContext != null) {
            rawApps.map { app ->
                val detected = ApkValidatorAndTransferManager.resolveInstalledVersionCode(
                    context = appContext,
                    packageName = app.packageName,
                    downloadHistory = activeDownloads,
                    appId = app.id
                )
                if (detected != null) app.copy(installedVersionCode = detected) else app
            }
        } else {
            rawApps
        }

        val activeCategories = if (cloud.remoteCategories.isNotEmpty()) cloud.remoteCategories else previewCategories
        val activeWishlist = cloud.remoteWishlistIds ?: p.wishlistIds
        val activeNotifications = cloud.remoteNotifications ?: previewNotifications
        val activeStatuses = firestoreRepository?.getRuntimeServiceStatuses() ?: previewStatuses

        PlayHubUiState(
            language = p.language,
            strings = PlayHubTranslations.get(p.language),
            isAuthenticated = currentUser != null && firestoreRepository != null,
            userProfile = cloud.userProfile,
            developerProfile = cloud.developerProfile,
            isUsingCloudCatalog = usingCloudCatalog,
            allApps = activeApps,
            developerApps = cloud.developerApps,
            categories = activeCategories,
            downloadHistory = activeDownloads,
            notifications = activeNotifications,
            serviceStatuses = activeStatuses,
            wishlistIds = activeWishlist,
            activeAppReviews = cloud.reviewsByApp,
            activeAppVersions = cloud.versionsByApp,
            searchQuery = p.searchQuery,
            selectedGamesCategoryId = p.selectedGamesCategoryId,
            selectedAppsCategoryId = p.selectedAppsCategoryId,
            selectedSearchCategoryId = p.selectedSearchCategoryId,
            gamesSortOrder = p.gamesSortOrder,
            appsSortOrder = p.appsSortOrder,
            searchSortOrder = p.searchSortOrder,
            onlineUsersCount = cloud.onlineUsersCount,
            isRtdbConnected = rtdbRepository?.isConfigured == true,
            liveActivity = cloud.liveActivity,
            transferProgress = p.transferProgress,
            lastInspectedApk = p.lastInspectedApk,
            adminUsers = admin.users,
            adminDevelopers = admin.developers,
            adminApps = admin.apps,
            adminCategories = admin.categories,
            adminReports = admin.reports,
            adminSettings = admin.settings,
            auditLogs = admin.auditLogs,
            statusBannerMessage = p.statusBannerMessage,
            readyToInstallApkPath = p.readyToInstallApkPath,
            isBusyAction = p.isBusyAction
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlayHubUiState(
            language = initialLanguage,
            strings = PlayHubTranslations.get(initialLanguage),
            isAuthenticated = currentUser != null && firestoreRepository != null
        )
    )

    private fun startCloudSync(
        repo: FirestoreMarketplaceRepository,
        user: FirebaseUser,
        fallbackLangCode: String
    ) {
        val uid = user.uid
        viewModelScope.launch {
            repo.ensureUserProfile(user, fallbackLangCode)
                .onSuccess { profile ->
                    cloudState.update { it.copy(userProfile = profile) }
                    val lang = AppLanguage.entries.firstOrNull { it.code == profile.preferredLanguageCode }
                    if (lang != null) prefs.update { it.copy(language = lang) }
                    rtdbRepository?.attachPresence(uid, profile.displayName, profile.role.key)
                    if (profile.role == UserRole.ADMIN || profile.email.equals("dominuz83@gmail.com", ignoreCase = true)) {
                        startAdminStreamsIfAuthorized()
                    }
                }
                .onFailure { err ->
                    prefs.update { it.copy(statusBannerMessage = err.localizedMessage ?: "Failed to sync profile") }
                }
        }

        viewModelScope.launch {
            repo.observeUserProfile(uid)
                .catch { handleStreamFailure("profile", it) }
                .collect { profile ->
                    if (profile != null) {
                        cloudState.update { it.copy(userProfile = profile) }
                        if (profile.role == UserRole.ADMIN || profile.email.equals("dominuz83@gmail.com", ignoreCase = true)) {
                            startAdminStreamsIfAuthorized()
                        }
                    }
                }
        }

        viewModelScope.launch {
            repo.observeWishlistIds(uid)
                .catch { handleStreamFailure("wishlist", it) }
                .collect { ids -> cloudState.update { it.copy(remoteWishlistIds = ids) } }
        }

        viewModelScope.launch {
            repo.observeDownloadHistory(uid)
                .catch { handleStreamFailure("downloads", it) }
                .collect { items -> cloudState.update { it.copy(remoteDownloads = items) } }
        }

        viewModelScope.launch {
            repo.observeUserNotifications(uid)
                .catch { handleStreamFailure("notifications", it) }
                .collect { items -> cloudState.update { it.copy(remoteNotifications = items) } }
        }

        viewModelScope.launch {
            repo.observePublishedApps()
                .catch { handleStreamFailure("apps", it) }
                .collect { apps -> cloudState.update { it.copy(remoteApps = apps) } }
        }

        viewModelScope.launch {
            repo.observeCategories()
                .catch { handleStreamFailure("categories", it) }
                .collect { cats -> cloudState.update { it.copy(remoteCategories = cats) } }
        }

        developerRepository?.let { devRepo ->
            viewModelScope.launch {
                devRepo.observeOwnDeveloperProfile(uid)
                    .catch { Log.w(TAG, "Developer profile stream skipped: ${it.message}") }
                    .collect { dev -> cloudState.update { it.copy(developerProfile = dev) } }
            }
            viewModelScope.launch {
                devRepo.observeDeveloperApps(uid)
                    .catch { handleStreamFailure("developerApps", it) }
                    .collect { apps -> cloudState.update { it.copy(developerApps = apps) } }
            }
        }

        rtdbRepository?.let { rtdb ->
            if (rtdb.isConfigured) {
                viewModelScope.launch {
                    rtdb.observeOnlineUsersCount()
                        .collect { count -> cloudState.update { it.copy(onlineUsersCount = count) } }
                }
                viewModelScope.launch {
                    rtdb.observeLiveActivity()
                        .collect { events -> cloudState.update { it.copy(liveActivity = events) } }
                }
            }
        }
    }

    fun startAdminStreamsIfAuthorized() {
        val repo = adminRepository ?: return
        if (adminObserverJob != null) return
        adminObserverJob = viewModelScope.launch {
            launch { repo.observeAllUsers().catch { handleStreamFailure("adminUsers", it) }.collect { u -> adminState.update { it.copy(users = u) } } }
            launch { repo.observeAllDevelopers().catch { handleStreamFailure("adminDevs", it) }.collect { d -> adminState.update { it.copy(developers = d) } } }
            launch { repo.observeAllAppsForAdmin().catch { handleStreamFailure("adminApps", it) }.collect { a -> adminState.update { it.copy(apps = a) } } }
            launch { repo.observeAllCategoriesForAdmin().catch { handleStreamFailure("adminCats", it) }.collect { c -> adminState.update { it.copy(categories = c) } } }
            launch { repo.observeAllReports().catch { handleStreamFailure("adminReports", it) }.collect { r -> adminState.update { it.copy(reports = r) } } }
            launch { repo.observePlatformSettings().catch { handleStreamFailure("adminSettings", it) }.collect { s -> adminState.update { it.copy(settings = s) } } }
            launch { repo.observeAuditLogs().catch { handleStreamFailure("auditLogs", it) }.collect { l -> adminState.update { it.copy(auditLogs = l) } } }
        }
    }

    fun observeAppDetails(appId: String) {
        val repo = firestoreRepository ?: return
        if (currentUser == null) return
        val appObj = uiState.value.findAppById(appId)
        val isDevOwner = appObj?.developerUid == currentUser.uid
        val isAdminUser = uiState.value.isAdmin
        appDetailObserverJob?.cancel()
        appDetailObserverJob = viewModelScope.launch {
            launch {
                repo.observeAppReviews(appId)
                    .catch { handleStreamFailure("reviews", it) }
                    .collect { reviews ->
                        cloudState.update { it.copy(reviewsByApp = it.reviewsByApp + (appId to reviews)) }
                    }
            }
            launch {
                val versionFlow = when {
                    isAdminUser && adminRepository != null -> adminRepository.observeAllVersionsForApp(appId)
                    isDevOwner && developerRepository != null -> developerRepository.observeOwnAppVersions(appId, currentUser.uid)
                    else -> repo.observePublishedVersions(appId)
                }
                versionFlow
                    .catch { handleStreamFailure("versions", it) }
                    .collect { versions ->
                        cloudState.update { it.copy(versionsByApp = it.versionsByApp + (appId to versions)) }
                    }
            }
        }
    }

    // Legacy compatibility alias
    fun observeReviewsForApp(appId: String) = observeAppDetails(appId)

    // User Actions
    fun setLanguage(language: AppLanguage) {
        prefs.update { it.copy(language = language) }
        val repo = firestoreRepository
        val uid = currentUser?.uid
        if (repo != null && uid != null) {
            viewModelScope.launch {
                repo.updatePreferredLanguage(uid, language.code)
                    .onFailure { err -> prefs.update { it.copy(statusBannerMessage = err.localizedMessage) } }
            }
        }
    }

    fun updateSearchQuery(query: String) { prefs.update { it.copy(searchQuery = query) } }
    fun selectGamesCategory(categoryId: String?) { prefs.update { it.copy(selectedGamesCategoryId = categoryId) } }
    fun selectAppsCategory(categoryId: String?) { prefs.update { it.copy(selectedAppsCategoryId = categoryId) } }
    fun selectSearchCategory(categoryId: String?) { prefs.update { it.copy(selectedSearchCategoryId = categoryId) } }
    fun setGamesSortOrder(sortOrder: SortOrder) { prefs.update { it.copy(gamesSortOrder = sortOrder) } }
    fun setAppsSortOrder(sortOrder: SortOrder) { prefs.update { it.copy(appsSortOrder = sortOrder) } }
    fun setSearchSortOrder(sortOrder: SortOrder) { prefs.update { it.copy(searchSortOrder = sortOrder) } }

    fun toggleWishlist(appId: String) {
        val repo = firestoreRepository
        val uid = currentUser?.uid
        val app = uiState.value.findAppById(appId)
        val currentlyWishlisted = appId in uiState.value.wishlistIds

        if (repo != null && uid != null && app != null) {
            viewModelScope.launch {
                repo.toggleWishlist(uid, app, currentlyWishlisted)
                    .onFailure { err -> prefs.update { it.copy(statusBannerMessage = err.localizedMessage ?: "Failed to update wishlist") } }
            }
        } else {
            prefs.update { current ->
                val updated = if (appId in current.wishlistIds) current.wishlistIds - appId else current.wishlistIds + appId
                current.copy(wishlistIds = updated)
            }
        }
    }

    fun submitReview(appId: String, rating: Int, comment: String) {
        val repo = firestoreRepository ?: return
        val uid = currentUser?.uid ?: return
        val author = uiState.value.userProfile?.displayName ?: currentUser.displayName ?: "PLAYHUB User"
        val strings = uiState.value.strings
        viewModelScope.launch {
            prefs.update { it.copy(isBusyAction = true) }
            repo.submitReview(uid, author, appId, rating, comment)
                .onSuccess { prefs.update { it.copy(isBusyAction = false, statusBannerMessage = strings.reviewSubmittedCloud) } }
                .onFailure { err -> prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "Review failed") } }
        }
    }

    fun submitReport(appId: String, appName: String, reason: String) {
        val repo = firestoreRepository
        val uid = currentUser?.uid
        val strings = uiState.value.strings
        if (repo != null && uid != null) {
            viewModelScope.launch {
                prefs.update { it.copy(isBusyAction = true) }
                repo.submitReport(uid, appId, appName, reason)
                    .onSuccess { prefs.update { it.copy(isBusyAction = false, statusBannerMessage = strings.reportSubmittedCloud) } }
                    .onFailure { err -> prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "Report failed") } }
            }
        } else {
            prefs.update { it.copy(statusBannerMessage = strings.reportQueuedLocal) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        val repo = firestoreRepository ?: return
        val uid = currentUser?.uid ?: return
        viewModelScope.launch { repo.markNotificationRead(uid, notificationId) }
    }

    fun downloadAndVerifyAppApk(context: Context, app: MarketplaceApp) {
        val manager = apkTransferManager ?: return
        val repo = firestoreRepository ?: return
        val uid = currentUser?.uid ?: return
        val latestVersion = uiState.value.versionsForApp(app).firstOrNull { it.isApprovedAndPublished }
            ?: uiState.value.versionsForApp(app).firstOrNull()

        viewModelScope.launch {
            prefs.update {
                it.copy(
                    isBusyAction = true,
                    readyToInstallApkPath = null,
                    transferProgress = TransferProgressState("Downloading ${app.name}...", 0.05f, true)
                )
            }
            manager.downloadVerifiedApk(context, app, latestVersion) { progress ->
                prefs.update { it.copy(transferProgress = TransferProgressState("Downloading ${app.name} (${(progress * 100).toInt()}%)", progress, true)) }
            }.onSuccess { result ->
                repo.recordDownload(uid, app, result.versionName, result.versionCode, result.versionCode, result.sha256Checksum)
                rtdbRepository?.pushLiveActivity(uid, uiState.value.userProfile?.displayName ?: "User", "Downloaded verified ${app.name} v${result.versionName}", app.id)
                prefs.update {
                    it.copy(
                        isBusyAction = false,
                        readyToInstallApkPath = result.cachedFile.absolutePath,
                        transferProgress = TransferProgressState(),
                        statusBannerMessage = "SHA-256 verified! Ready to confirm Android installation for ${app.name}."
                    )
                }
            }.onFailure { err ->
                prefs.update {
                    it.copy(
                        isBusyAction = false,
                        transferProgress = TransferProgressState(),
                        statusBannerMessage = err.localizedMessage ?: "APK download failed"
                    )
                }
            }
        }
    }

    fun clearReadyApkPath() { prefs.update { it.copy(readyToInstallApkPath = null) } }

    // Developer Actions (Phase B & F)
    fun registerOrUpdateDeveloper(
        fullName: String,
        developerName: String,
        email: String,
        contactInfo: String,
        profileImageUrl: String?
    ) {
        val repo = developerRepository ?: return
        viewModelScope.launch {
            prefs.update { it.copy(isBusyAction = true) }
            repo.registerOrUpdateDeveloperProfile(fullName, developerName, email, contactInfo, profileImageUrl)
                .onSuccess {
                    prefs.update { it.copy(isBusyAction = false, statusBannerMessage = "Developer profile saved and synced to Firestore.") }
                }
                .onFailure { err ->
                    prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "Developer registration failed") }
                }
        }
    }

    fun saveDeveloperApp(input: DeveloperAppDraftInput, onSaved: (String) -> Unit = {}) {
        val repo = developerRepository ?: return
        val devName = uiState.value.developerProfile?.developerName
            ?: uiState.value.userProfile?.displayName
            ?: "PLAYHUB Developer"
        viewModelScope.launch {
            prefs.update { it.copy(isBusyAction = true) }
            repo.saveDeveloperApp(devName, input)
                .onSuccess { appId ->
                    val statusMsg = if (input.submitForReview) "App submitted for Admin review." else "App draft saved to Firestore."
                    prefs.update { it.copy(isBusyAction = false, statusBannerMessage = statusMsg) }
                    onSaved(appId)
                }
                .onFailure { err ->
                    prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "Failed to save app") }
                }
        }
    }

    fun inspectLocalApkUri(context: Context, uri: Uri) {
        val manager = apkTransferManager ?: return
        viewModelScope.launch {
            prefs.update { it.copy(isBusyAction = true) }
            manager.inspectLocalApk(context, uri)
                .onSuccess { meta ->
                    prefs.update {
                        it.copy(
                            isBusyAction = false,
                            lastInspectedApk = meta,
                            statusBannerMessage = "APK inspected: ${meta.packageName} v${meta.versionName} (${meta.fileSizeLabel})"
                        )
                    }
                }
                .onFailure { err ->
                    prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "APK inspection failed") }
                }
        }
    }

    fun uploadAndSubmitApkRelease(
        context: Context,
        app: MarketplaceApp,
        apkUri: Uri?,
        releaseNotes: String,
        manualVersionName: String,
        manualVersionCode: Int,
        manualSha256: String
    ) {
        val devRepo = developerRepository ?: return
        val manager = apkTransferManager ?: return
        viewModelScope.launch {
            prefs.update { it.copy(isBusyAction = true) }
            val inspected = if (apkUri != null) {
                manager.inspectLocalApk(context, apkUri).getOrElse { err ->
                    prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "Invalid APK file") }
                    return@launch
                }
            } else null

            val versionName = inspected?.versionName ?: manualVersionName.trim()
            val versionCode = inspected?.versionCode ?: manualVersionCode.toLong()
            val sha256 = inspected?.sha256Checksum ?: manualSha256.trim()
            val sizeBytes = inspected?.fileSizeBytes ?: 1_048_576L
            val sizeLabel = inspected?.fileSizeLabel ?: app.fileSizeLabel
            val minCompat = if (inspected != null) "API ${inspected.minSdkVersion}+" else app.androidCompatibility
            val versionId = "v_${versionCode}_${System.currentTimeMillis()}"

            if (inspected != null && inspected.packageName != app.packageName) {
                prefs.update {
                    it.copy(
                        isBusyAction = false,
                        statusBannerMessage = "Package mismatch: APK is ${inspected.packageName}, expected ${app.packageName}"
                    )
                }
                return@launch
            }

            var storagePath: String? = null
            var downloadEndpoint: String? = null
            if (apkUri != null && inspected != null && com.example.playhub.data.remote.PlayHubRuntimeConfig.isBackendApiConfigured) {
                prefs.update { it.copy(transferProgress = TransferProgressState("Uploading APK binary...", 0.05f, true)) }
                val uploadRes = manager.uploadApkToBackend(context, apkUri, app.id, versionId, inspected) { p ->
                    prefs.update { it.copy(transferProgress = TransferProgressState("Uploading APK (${(p * 100).toInt()}%)", p, true)) }
                }
                uploadRes.onSuccess { receipt ->
                    storagePath = receipt.apkStoragePath
                    downloadEndpoint = receipt.downloadEndpoint
                }.onFailure { err ->
                    prefs.update {
                        it.copy(
                            isBusyAction = false,
                            transferProgress = TransferProgressState(),
                            statusBannerMessage = err.localizedMessage ?: "Backend APK upload failed"
                        )
                    }
                    return@launch
                }
            }

            devRepo.submitApkVersion(
                app = app,
                versionId = versionId,
                versionName = versionName,
                versionCode = versionCode,
                releaseNotes = releaseNotes,
                minAndroidVersion = minCompat,
                fileSizeLabel = sizeLabel,
                fileSizeBytes = sizeBytes,
                sha256Checksum = sha256,
                apkStoragePath = storagePath,
                apkDownloadUrl = downloadEndpoint
            ).onSuccess {
                prefs.update {
                    it.copy(
                        isBusyAction = false,
                        transferProgress = TransferProgressState(),
                        lastInspectedApk = null,
                        statusBannerMessage = "Release v$versionName submitted for Admin review."
                    )
                }
            }.onFailure { err ->
                prefs.update {
                    it.copy(
                        isBusyAction = false,
                        transferProgress = TransferProgressState(),
                        statusBannerMessage = err.localizedMessage ?: "Failed to record release"
                    )
                }
            }
        }
    }

    fun uploadImageToImageKit(
        context: Context,
        uri: Uri,
        folder: ImageKitFolder,
        fileNamePrefix: String,
        onUploadedUrl: (String) -> Unit
    ) {
        val repo = imageKitRepository ?: return
        viewModelScope.launch {
            prefs.update {
                it.copy(
                    isBusyAction = true,
                    transferProgress = TransferProgressState("Uploading image to ImageKit...", 0.5f, true)
                )
            }
            repo.uploadImageUri(context, uri, folder, fileNamePrefix)
                .onSuccess { url ->
                    prefs.update {
                        it.copy(
                            isBusyAction = false,
                            transferProgress = TransferProgressState(),
                            statusBannerMessage = "Image uploaded to ImageKit CDN."
                        )
                    }
                    onUploadedUrl(url)
                }
                .onFailure { err ->
                    prefs.update {
                        it.copy(
                            isBusyAction = false,
                            transferProgress = TransferProgressState(),
                            statusBannerMessage = err.localizedMessage ?: "ImageKit upload failed"
                        )
                    }
                }
        }
    }

    // Admin Actions (Phase C)
    fun seedCatalogAsAdmin() {
        val repo = firestoreRepository ?: return
        viewModelScope.launch {
            prefs.update { it.copy(isBusyAction = true) }
            repo.seedCatalogIfAdmin()
                .onSuccess { count -> prefs.update { it.copy(isBusyAction = false, statusBannerMessage = "Published $count catalog apps to Cloud Firestore.") } }
                .onFailure { err -> prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "Admin permission required") } }
        }
    }

    fun adminApproveDeveloper(dev: DeveloperProfile) {
        val repo = adminRepository ?: return
        runAdminCall("Approved developer ${dev.developerName}") { repo.approveDeveloper(dev.uid, dev.developerName) }
    }

    fun adminRejectDeveloper(dev: DeveloperProfile, reason: String) {
        val repo = adminRepository ?: return
        runAdminCall("Rejected developer ${dev.developerName}") { repo.rejectDeveloper(dev.uid, dev.developerName, reason) }
    }

    fun adminApproveAndPublishApp(app: MarketplaceApp) {
        val repo = adminRepository ?: return
        val latestVerId = uiState.value.versionsForApp(app).firstOrNull()?.id
        runAdminCall("Approved & published ${app.name}") { repo.approveAndPublishApp(app, latestVerId) }
    }

    fun adminRejectApp(app: MarketplaceApp, reason: String) {
        val repo = adminRepository ?: return
        val latestVerId = uiState.value.versionsForApp(app).firstOrNull()?.id
        runAdminCall("Rejected ${app.name}") { repo.rejectApp(app, reason, latestVerId) }
    }

    fun adminSetAppPublished(app: MarketplaceApp, published: Boolean) {
        val repo = adminRepository ?: return
        runAdminCall(if (published) "Published ${app.name}" else "Unpublished ${app.name}") {
            repo.setAppPublishedState(app, published)
        }
    }

    fun adminToggleCuration(app: MarketplaceApp, featured: Boolean, trending: Boolean, editorsChoice: Boolean) {
        val repo = adminRepository ?: return
        runAdminCall("Updated curation for ${app.name}") {
            repo.toggleAppFeaturedAndTrending(app, featured, trending, editorsChoice)
        }
    }

    fun adminDeleteApp(app: MarketplaceApp) {
        val repo = adminRepository ?: return
        runAdminCall("Deleted ${app.name}") { repo.deleteApp(app) }
    }

    fun adminUpdateUserRole(target: UserProfile, role: UserRole, suspended: Boolean) {
        val repo = adminRepository ?: return
        runAdminCall("Updated ${target.displayName} (${role.key})") { repo.updateUserRoleOrSuspension(target, role, suspended) }
    }

    fun adminUpsertCategory(id: String, titleEn: String, titleBn: String, titleHi: String, appType: AppType, active: Boolean, sortOrder: Int) {
        val repo = adminRepository ?: return
        runAdminCall("Saved category $titleEn") { repo.upsertCategory(id, titleEn, titleBn, titleHi, appType, active, sortOrder) }
    }

    fun adminUpdateReportStatus(reportId: String, status: ReportStatus) {
        val repo = adminRepository ?: return
        runAdminCall("Report marked ${status.key}") { repo.updateReportStatus(reportId, status) }
    }

    fun adminSendNotification(targetUid: String, title: String, body: String) {
        val repo = adminRepository ?: return
        runAdminCall("Notification sent") { repo.sendNotificationToUser(targetUid, title, body) }
    }

    fun adminSavePlatformSettings(settings: AdminSettingsConfig) {
        val repo = adminRepository ?: return
        runAdminCall("Platform settings updated") { repo.savePlatformSettings(settings) }
    }

    private fun runAdminCall(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            prefs.update { it.copy(isBusyAction = true) }
            block()
                .onSuccess { prefs.update { it.copy(isBusyAction = false, statusBannerMessage = successMessage) } }
                .onFailure { err -> prefs.update { it.copy(isBusyAction = false, statusBannerMessage = err.localizedMessage ?: "Admin action failed") } }
        }
    }

    fun showStatusMessage(message: String) { prefs.update { it.copy(statusBannerMessage = message) } }
    fun clearStatusMessage() { prefs.update { it.copy(statusBannerMessage = null) } }

    private fun handleStreamFailure(streamName: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream $streamName failed: ${rootError.message}", rootError)
        prefs.update { it.copy(statusBannerMessage = rootError.message ?: "Failed to sync $streamName") }
    }

    private companion object {
        const val TAG = "PlayHubVM"
    }
}
