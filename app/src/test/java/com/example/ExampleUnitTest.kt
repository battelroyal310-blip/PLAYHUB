package com.example

import com.example.playhub.data.apk.ApkSecurityHelper
import com.example.playhub.data.remote.PlayHubRuntimeConfig
import com.example.playhub.data.repository.Phase1PreviewCatalogRepository
import com.example.playhub.domain.localization.AppLanguage
import com.example.playhub.domain.localization.PlayHubTranslations
import com.example.playhub.domain.model.AppApprovalStatus
import com.example.playhub.domain.model.AppIconGlyph
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.SortOrder
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole
import com.example.playhub.ui.state.PlayHubUiState
import com.example.playhub.ui.state.PlayHubViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExampleUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun catalogOnlyExposesApprovedAndPublishedApps() = runTest {
        val repo = Phase1PreviewCatalogRepository()
        val apps = repo.observePublishedApps().first()
        assertTrue(apps.isNotEmpty())
        assertTrue(apps.all { it.isPublished && it.approvalStatus == AppApprovalStatus.APPROVED })
        assertTrue(apps.any { it.hasUpdateAvailable })
        assertTrue(apps.any { it.appType == AppType.GAME })
        assertTrue(apps.any { it.appType == AppType.APP })
    }

    @Test
    fun translationsSupportEnglishBengaliAndHindi() {
        val en = PlayHubTranslations.get(AppLanguage.ENGLISH)
        val bn = PlayHubTranslations.get(AppLanguage.BENGALI)
        val hi = PlayHubTranslations.get(AppLanguage.HINDI)
        assertEquals("PLAYHUB", en.appName)
        assertEquals("হোম", bn.navHome)
        assertEquals("होम", hi.navHome)
        assertTrue(bn.apkInstallNoticeBody.isNotBlank())
        assertTrue(hi.apkInstallNoticeBody.isNotBlank())
    }

    @Test
    fun viewModelSearchCategorySortAndWishlistWork() = runTest {
        val vm = PlayHubViewModel()
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Search by developer name
        vm.updateSearchQuery("Verdant Labs")
        advanceUntilIdle()
        val devResults = vm.uiState.value.searchResults
        assertEquals(2, devResults.size)
        assertTrue(devResults.all { it.developerName == "Verdant Labs" })

        // Filter by category and sort by latest
        vm.updateSearchQuery("")
        vm.selectSearchCategory("puzzle")
        vm.setSearchSortOrder(SortOrder.LATEST)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.searchResults.all { it.categoryId == "puzzle" })

        // Toggle wishlist
        val targetId = "app_taskflow"
        assertFalse(targetId in vm.uiState.value.wishlistIds)
        vm.toggleWishlist(targetId)
        advanceUntilIdle()
        assertTrue(targetId in vm.uiState.value.wishlistIds)
        vm.toggleWishlist(targetId)
        advanceUntilIdle()
        assertFalse(targetId in vm.uiState.value.wishlistIds)

        // Switch language
        vm.setLanguage(AppLanguage.BENGALI)
        advanceUntilIdle()
        assertEquals("গেমস", vm.uiState.value.strings.navGames)

        collectJob.cancel()
    }

    @Test
    fun apkSecurityHelperValidatesPackageMagicAndSha256() {
        assertTrue(ApkSecurityHelper.isValidPackageName("com.playhub.demo.app1"))
        assertFalse(ApkSecurityHelper.isValidPackageName("badpackage"))
        assertFalse(ApkSecurityHelper.isValidPackageName("../evil.pkg"))

        val zipHeader = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        assertTrue(ApkSecurityHelper.isZipApkMagic(zipHeader))
        assertFalse(ApkSecurityHelper.isZipApkMagic(byteArrayOf(0x7F, 0x45, 0x4C, 0x46)))

        val sha = ApkSecurityHelper.computeSha256("playhub-apk".toByteArray())
        assertEquals(64, sha.length)
        assertTrue(ApkSecurityHelper.verifyChecksumMatch(sha.uppercase(), sha))
        assertFalse(ApkSecurityHelper.verifyChecksumMatch("deadbeef", sha))
        assertEquals("2.0 MB", ApkSecurityHelper.formatBytesLabel(2L * 1024L * 1024L))
    }

    @Test
    fun imageKitTransformUrlFormatsTransformsProperly() {
        val raw = "https://ik.imagekit.io/usj1b6x24/apps/icons/taskflow.png"
        val transformed = PlayHubRuntimeConfig.buildImageKitTransformUrl(raw, width = 256, height = 256)
        assertTrue(transformed?.contains("tr=w-256,h-256,c-at_max,f-auto,q-85") == true)

        val thirdParty = "https://lh3.googleusercontent.com/avatar.png"
        assertEquals(thirdParty, PlayHubRuntimeConfig.buildImageKitTransformUrl(thirdParty, 128, 128))
    }

    @Test
    fun uiStateComputesDeveloperMetricsAdminPrivilegesAndUpdateFlags() {
        val sampleApp1 = sampleMarketplaceApp("a1", currentCode = 12, installedCode = 10, approval = AppApprovalStatus.APPROVED, published = true, downloads = 500, views = 1200, rating = 4.5f, ratingCount = 10)
        val sampleApp2 = sampleMarketplaceApp("a2", currentCode = 3, installedCode = 3, approval = AppApprovalStatus.PENDING_REVIEW, published = false, downloads = 20, views = 80, rating = 0f, ratingCount = 0)
        val sampleApp3 = sampleMarketplaceApp("a3", currentCode = 1, installedCode = null, approval = AppApprovalStatus.REJECTED, published = false, downloads = 0, views = 15, rating = 0f, ratingCount = 0)

        assertTrue(sampleApp1.hasUpdateAvailable)
        assertFalse(sampleApp2.hasUpdateAvailable)

        val state = PlayHubUiState(
            userProfile = UserProfile(uid = "u1", email = "dev@example.com", role = UserRole.DEVELOPER),
            developerApps = listOf(sampleApp1, sampleApp2, sampleApp3)
        )
        assertFalse(state.isAdmin)
        assertEquals(3, state.developerMetrics.totalApps)
        assertEquals(1, state.developerMetrics.publishedApps)
        assertEquals(1, state.developerMetrics.pendingApps)
        assertEquals(1, state.developerMetrics.rejectedApps)
        assertEquals(520L, state.developerMetrics.totalDownloads)
        assertEquals(1295L, state.developerMetrics.totalViews)
        assertEquals(4.5f, state.developerMetrics.averageRating, 0.01f)

        val adminState = state.copy(
            userProfile = UserProfile(uid = "u2", email = "dominuz83@gmail.com", role = UserRole.USER)
        )
        assertTrue(adminState.isAdmin)
    }

    private fun sampleMarketplaceApp(
        id: String,
        currentCode: Int,
        installedCode: Int?,
        approval: AppApprovalStatus,
        published: Boolean,
        downloads: Long,
        views: Long,
        rating: Float,
        ratingCount: Int
    ) = MarketplaceApp(
        id = id,
        packageName = "com.playhub.$id",
        name = "App $id",
        developerId = "dev1",
        developerUid = "u1",
        developerName = "Play Studio",
        categoryId = "tools",
        categoryLabel = "Tools",
        appType = AppType.APP,
        shortDescription = "Short",
        fullDescription = "Full",
        whatsNew = "Notes",
        ratingAverage = rating,
        ratingCount = ratingCount,
        downloadCountLabel = "$downloads",
        downloadCountNumeric = downloads,
        viewCount = views,
        currentVersionName = "1.0.$currentCode",
        currentVersionCode = currentCode,
        installedVersionCode = installedCode,
        fileSizeLabel = "4.0 MB",
        androidCompatibility = "API 24+",
        contentRating = "Everyone",
        approvalStatus = approval,
        isPublished = published,
        publishedOrderScore = 100L,
        accentColorHex = 0xFF16834C,
        iconGlyph = AppIconGlyph.TASK_FLOW,
        screenshotTitles = emptyList(),
        versions = emptyList(),
        reviews = emptyList()
    )
}
