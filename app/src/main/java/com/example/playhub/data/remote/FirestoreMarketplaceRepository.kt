package com.example.playhub.data.remote

import android.content.Context
import com.example.R
import com.example.playhub.data.repository.Phase1PreviewCatalogRepository
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppReview
import com.example.playhub.domain.model.AppVersion
import com.example.playhub.domain.model.DownloadRecord
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.NotificationItem
import com.example.playhub.domain.model.ServiceConfigState
import com.example.playhub.domain.model.ServiceStatus
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreMarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val previewCatalog = Phase1PreviewCatalogRepository()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun ensureUserProfile(
        user: FirebaseUser,
        preferredLanguage: String = "en"
    ): Result<UserProfile> = try {
        val uid = requireUserId()
        check(uid == user.uid) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(uid)
        val snapshot = docRef.get().await()
        if (!snapshot.exists()) {
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "PLAYHUB User").take(80)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to user.email?.take(254),
                "photoUrl" to user.photoUrl?.toString()?.take(500),
                "role" to UserRole.USER.key,
                "preferredLanguage" to preferredLanguage,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    uid = uid,
                    displayName = displayName,
                    email = user.email.orEmpty(),
                    photoUrl = user.photoUrl?.toString().orEmpty(),
                    role = UserRole.USER,
                    preferredLanguageCode = preferredLanguage
                )
            )
        } else {
            val dto = snapshot.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(
                dto?.toDomain() ?: UserProfile(
                    uid = uid,
                    displayName = user.displayName ?: "PLAYHUB User",
                    email = user.email.orEmpty(),
                    photoUrl = user.photoUrl?.toString().orEmpty(),
                    role = UserRole.USER,
                    preferredLanguageCode = preferredLanguage
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${user.uid}")
        Result.failure(e)
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile read" }
        val docRef = db.collection("users").document(uid)
        docRef.snapshots()
            .map { snapshot ->
                snapshot.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDomain()
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "users/$uid", uid)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun updatePreferredLanguage(userId: String, languageCode: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user language update" }
            require(languageCode in listOf("en", "bn", "hi")) { "Unsupported language code" }
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguage" to languageCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeWishlistIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user wishlist read" }
        val path = "users/$uid/wishlist"
        db.collection("users").document(uid).collection("wishlist")
            .snapshots()
            .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun toggleWishlist(
        userId: String,
        app: MarketplaceApp,
        currentlyWishlisted: Boolean
    ): Result<Unit> {
        val path = "users/$userId/wishlist/${app.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user wishlist write" }
            val docRef = db.collection("users").document(uid)
                .collection("wishlist").document(app.id)
            if (currentlyWishlisted) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "appId" to app.id,
                    "appName" to app.name.take(120),
                    "developerName" to app.developerName.take(120),
                    "addedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDownloadHistory(userId: String): Flow<List<DownloadRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user downloads read" }
        val path = "users/$uid/downloads"
        db.collection("users").document(uid).collection("downloads")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(DownloadRecordDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.downloadedAt?.seconds ?: 0L }
                    .map { dto ->
                        DownloadRecord(
                            id = dto.id,
                            appId = dto.appId,
                            appName = dto.appName,
                            versionName = dto.versionName,
                            versionCode = dto.versionCode.toInt(),
                            downloadedAtLabel = dto.downloadedAt?.toDate()?.toString()?.take(10) ?: "Recent",
                            installedVersionCode = dto.installedVersionCode?.toInt(),
                            sha256Checksum = dto.sha256Checksum
                        )
                    }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun recordDownload(
        userId: String,
        app: MarketplaceApp,
        versionName: String,
        versionCode: Int,
        installedVersionCode: Int?,
        sha256Checksum: String?
    ): Result<Unit> {
        val path = "users/$userId/downloads"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user download write" }
            val docRef = db.collection("users").document(uid).collection("downloads").document()
            val payload = mapOf(
                "appId" to app.id,
                "appName" to app.name.take(120),
                "versionName" to versionName.take(40),
                "versionCode" to versionCode.toLong(),
                "installedVersionCode" to (installedVersionCode ?: versionCode).toLong(),
                "sha256Checksum" to sha256Checksum?.take(128),
                "downloadedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user notifications read" }
        val path = "users/$uid/notifications"
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserNotificationDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .map { dto ->
                        NotificationItem(
                            id = dto.id,
                            titleEn = dto.title,
                            titleBn = dto.title,
                            titleHi = dto.title,
                            bodyEn = dto.body,
                            bodyBn = dto.body,
                            bodyHi = dto.body,
                            appId = dto.appId,
                            timeLabel = dto.createdAt?.toDate()?.toString()?.take(10) ?: "Live",
                            isUnread = !dto.read
                        )
                    }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user notification update" }
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePublishedApps(): Flow<List<MarketplaceApp>> = flow {
        val uid = requireUserId()
        val path = "apps"
        db.collection("apps")
            .whereEqualTo("published", true)
            .whereEqualTo("approvalStatus", "APPROVED")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    MarketplaceAppDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { dto -> dto.toDomain() }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observePublishedVersions(appId: String): Flow<List<AppVersion>> = flow {
        val uid = requireUserId()
        val path = "apps/$appId/versions"
        db.collection("apps").document(appId).collection("versions")
            .whereEqualTo("approvedAndPublished", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AppVersionDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toDomain() }
                    .sortedByDescending { it.versionCode }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeCategories(): Flow<List<AppCategory>> = flow {
        val uid = requireUserId()
        val path = "categories"
        db.collection("categories")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AppCategoryDto::class.java)
                    .sortedBy { it.sortOrder }
                    .map { it.toDomain() }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeAppReviews(appId: String): Flow<List<AppReview>> = flow {
        val uid = requireUserId()
        val path = "apps/$appId/reviews"
        db.collection("apps").document(appId).collection("reviews")
            .whereEqualTo("publishedApp", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AppReviewDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .map { dto ->
                        AppReview(
                            id = dto.id,
                            appId = dto.appId,
                            authorName = dto.authorName,
                            rating = dto.rating.toInt().coerceIn(1, 5),
                            comment = dto.comment,
                            createdAtLabel = dto.createdAt?.toDate()?.toString()?.take(10) ?: "Just now",
                            helpfulCount = dto.helpfulCount.toInt()
                        )
                    }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun submitReview(
        userId: String,
        authorName: String,
        appId: String,
        rating: Int,
        comment: String
    ): Result<Unit> {
        val path = "apps/$appId/reviews"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing review write for mismatched UID" }
            val trimmed = comment.trim()
            require(trimmed.length in 2..1000) { "Review comment must be 2..1000 characters" }
            require(rating in 1..5) { "Rating must be 1..5" }
            val docRef = db.collection("apps").document(appId).collection("reviews").document()
            val payload = mapOf(
                "appId" to appId,
                "userId" to uid,
                "authorName" to authorName.ifBlank { "PLAYHUB User" }.take(80),
                "rating" to rating,
                "comment" to trimmed,
                "publishedApp" to true,
                "helpfulCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        userId: String,
        appId: String,
        appName: String,
        reason: String
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing report write for mismatched UID" }
            val trimmed = reason.trim()
            require(trimmed.length in 5..1000) { "Report reason must be 5..1000 characters" }
            val docRef = db.collection("reports").document()
            val payload = mapOf(
                "appId" to appId,
                "appName" to appName.take(120),
                "reporterId" to uid,
                "reason" to trimmed,
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedCatalogIfAdmin(): Result<Int> {
        return try {
            val uid = requireUserId()
            val categories = previewCatalog.observeCategories().first()
            val apps = previewCatalog.observePublishedApps().first()
            val batch = db.batch()

            categories.forEachIndexed { index, cat ->
                val catRef = db.collection("categories").document(cat.id)
                batch.set(
                    catRef,
                    mapOf(
                        "titleEn" to cat.titleEn,
                        "titleBn" to cat.titleBn,
                        "titleHi" to cat.titleHi,
                        "appType" to (cat.appType?.name ?: "APP"),
                        "active" to true,
                        "sortOrder" to index
                    )
                )
            }

            apps.forEach { app ->
                val appRef = db.collection("apps").document(app.id)
                val appPayload = mapOf(
                    "packageName" to app.packageName,
                    "name" to app.name,
                    "developerId" to app.developerId,
                    "developerUid" to uid,
                    "developerName" to app.developerName,
                    "categoryId" to app.categoryId,
                    "categoryLabel" to app.categoryLabel,
                    "appType" to app.appType.name,
                    "shortDescription" to app.shortDescription,
                    "fullDescription" to app.fullDescription,
                    "whatsNew" to app.whatsNew,
                    "ratingAverage" to app.ratingAverage.toDouble(),
                    "ratingCount" to app.ratingCount.toLong(),
                    "downloadCountLabel" to app.downloadCountLabel,
                    "downloadCountNumeric" to app.downloadCountNumeric,
                    "viewCount" to 0L,
                    "currentVersionName" to app.currentVersionName,
                    "currentVersionCode" to app.currentVersionCode.toLong(),
                    "fileSizeLabel" to app.fileSizeLabel,
                    "androidCompatibility" to app.androidCompatibility,
                    "contentRating" to app.contentRating,
                    "approvalStatus" to "APPROVED",
                    "published" to true,
                    "forYou" to app.isForYou,
                    "recommended" to app.isRecommended,
                    "trending" to app.isTrending,
                    "editorsChoice" to app.isEditorsChoice,
                    "featured" to app.isFeatured,
                    "recentlyAdded" to app.isRecentlyAdded,
                    "chartRank" to app.chartRank?.toLong(),
                    "publishedOrderScore" to app.publishedOrderScore,
                    "accentColorHex" to app.accentColorHex,
                    "iconGlyph" to app.iconGlyph.name,
                    "monetizationTier" to app.monetization.tier.name,
                    "priceDisplay" to app.monetization.priceDisplay,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(appRef, appPayload)

                app.versions.forEach { ver ->
                    val verRef = appRef.collection("versions").document(ver.id)
                    batch.set(
                        verRef,
                        mapOf(
                            "appId" to app.id,
                            "developerUid" to uid,
                            "packageName" to app.packageName,
                            "versionName" to ver.versionName,
                            "versionCode" to ver.versionCode.toLong(),
                            "releaseNotes" to ver.releaseNotes,
                            "minAndroidVersion" to ver.minAndroidVersion,
                            "fileSizeLabel" to ver.fileSizeLabel,
                            "fileSizeBytes" to ver.fileSizeBytes,
                            "sha256Checksum" to ver.sha256Checksum,
                            "securityStatus" to ver.securityStatus.name,
                            "approvedAndPublished" to ver.isApprovedAndPublished,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(apps.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "apps")
            Result.failure(e)
        }
    }

    fun getRuntimeServiceStatuses(): List<ServiceStatus> = listOf(
        ServiceStatus(
            "Firebase Authentication (Google Sign-In)",
            "Phase A",
            ServiceConfigState.CONFIGURED
        ),
        ServiceStatus(
            "Cloud Firestore Database & Security Rules",
            "Phase A",
            ServiceConfigState.CONFIGURED
        ),
        ServiceStatus(
            "Firebase Realtime Database (Presence & Alerts)",
            "Phase A",
            if (PlayHubRuntimeConfig.isRtdbConfigured) ServiceConfigState.CONFIGURED else ServiceConfigState.NOT_CONFIGURED
        ),
        ServiceStatus(
            "Backend APK Validation & Signed Download API",
            "Phase E",
            if (PlayHubRuntimeConfig.isBackendApiConfigured) ServiceConfigState.CONFIGURED else ServiceConfigState.NOT_CONFIGURED
        ),
        ServiceStatus(
            "ImageKit.io Media CDN & Signed Uploads",
            "Phase F",
            if (PlayHubRuntimeConfig.isImageKitUploadReady) ServiceConfigState.CONFIGURED else ServiceConfigState.NOT_CONFIGURED
        )
    )

    private fun unwrapAndLog(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
