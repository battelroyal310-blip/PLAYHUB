package com.example.playhub.data.remote

import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.AppVersion
import com.example.playhub.domain.model.DeveloperProfile
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.MonetizationTier
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class DeveloperAppDraftInput(
    val existingAppId: String? = null,
    val packageName: String,
    val name: String,
    val categoryId: String,
    val categoryLabel: String,
    val appType: AppType,
    val shortDescription: String,
    val fullDescription: String,
    val whatsNew: String,
    val currentVersionName: String,
    val currentVersionCode: Int,
    val fileSizeLabel: String,
    val androidCompatibility: String,
    val contentRating: String,
    val accentColorHex: Long,
    val iconGlyphName: String,
    val iconUrl: String?,
    val featureBannerUrl: String?,
    val screenshotUrls: List<String>,
    val monetizationTier: MonetizationTier,
    val priceDisplay: String?,
    val submitForReview: Boolean
)

class FirestoreDeveloperRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing Developer Console.")

    fun observeOwnDeveloperProfile(userId: String): Flow<DeveloperProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-developer profile listen" }
        val path = "developers/$uid"
        db.collection("developers").document(uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    DeveloperProfileDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain()
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeDeveloperApps(userId: String): Flow<List<MarketplaceApp>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-developer apps listen" }
        val path = "apps"
        db.collection("apps")
            .whereEqualTo("developerUid", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    MarketplaceAppDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toDomain() }
                    .sortedByDescending { it.publishedOrderScore }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeOwnAppVersions(appId: String, developerUid: String): Flow<List<AppVersion>> = flow {
        val uid = requireUserId()
        check(uid == developerUid) { "Refusing cross-developer versions listen" }
        val path = "apps/$appId/versions"
        db.collection("apps").document(appId).collection("versions")
            .whereEqualTo("developerUid", uid)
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

    suspend fun registerOrUpdateDeveloperProfile(
        fullName: String,
        developerName: String,
        email: String,
        contactInfo: String,
        profileImageUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "developers/$uid"
        return try {
            val cleanFull = fullName.trim()
            val cleanDev = developerName.trim()
            val cleanEmail = email.trim()
            val cleanContact = contactInfo.trim()
            require(cleanFull.length in 2..100) { "Full name must be 2..100 characters" }
            require(cleanDev.length in 2..100) { "Developer name must be 2..100 characters" }
            require(cleanEmail.length in 3..254) { "Valid email required" }
            require(cleanContact.length in 3..300) { "Contact information must be 3..300 characters" }

            val docRef = db.collection("developers").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "developerId" to uid,
                    "uid" to uid,
                    "fullName" to cleanFull,
                    "developerName" to cleanDev,
                    "email" to cleanEmail,
                    "profileImageUrl" to profileImageUrl?.take(800),
                    "contactInfo" to cleanContact,
                    "accountStatus" to "PENDING",
                    "approvalStatus" to "PENDING_REVIEW",
                    "rejectionReason" to "",
                    "totalViews" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "fullName" to cleanFull,
                    "developerName" to cleanDev,
                    "email" to cleanEmail,
                    "contactInfo" to cleanContact,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!profileImageUrl.isNullOrBlank()) {
                    updateMap["profileImageUrl"] = profileImageUrl.take(800)
                }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDeveloperApp(
        developerName: String,
        input: DeveloperAppDraftInput
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val appId = input.existingAppId?.takeIf { it.isNotBlank() }
            ?: "app_${uid.take(8)}_${System.currentTimeMillis()}"
        val path = "apps/$appId"
        return try {
            require(input.packageName.trim().length in 3..140) { "Invalid package name" }
            require(input.name.trim().length in 1..120) { "App name must be 1..120 characters" }
            require(input.shortDescription.trim().length in 1..240) { "Short description must be 1..240 characters" }
            require(input.fullDescription.trim().length in 1..4000) { "Full description must be 1..4000 characters" }
            require(input.currentVersionCode >= 1) { "Version code must be >= 1" }

            val docRef = db.collection("apps").document(appId)
            val existingSnap = docRef.get().await()
            val statusStr = if (input.submitForReview) "PENDING_REVIEW" else "DRAFT"
            val score = System.currentTimeMillis() / 1000L

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "packageName" to input.packageName.trim(),
                    "name" to input.name.trim(),
                    "developerId" to uid,
                    "developerUid" to uid,
                    "developerName" to developerName.take(120),
                    "categoryId" to input.categoryId,
                    "categoryLabel" to input.categoryLabel.take(64),
                    "appType" to input.appType.name,
                    "shortDescription" to input.shortDescription.trim(),
                    "fullDescription" to input.fullDescription.trim(),
                    "whatsNew" to input.whatsNew.trim().take(1500),
                    "ratingAverage" to 0.0,
                    "ratingCount" to 0L,
                    "downloadCountLabel" to "0",
                    "downloadCountNumeric" to 0L,
                    "viewCount" to 0L,
                    "currentVersionName" to input.currentVersionName.trim().take(40),
                    "currentVersionCode" to input.currentVersionCode.toLong(),
                    "fileSizeLabel" to input.fileSizeLabel.trim().take(32),
                    "androidCompatibility" to input.androidCompatibility.trim().take(40),
                    "contentRating" to input.contentRating.trim().take(40),
                    "approvalStatus" to statusStr,
                    "published" to false,
                    "forYou" to false,
                    "recommended" to false,
                    "trending" to false,
                    "editorsChoice" to false,
                    "featured" to false,
                    "recentlyAdded" to true,
                    "publishedOrderScore" to score,
                    "accentColorHex" to input.accentColorHex,
                    "iconGlyph" to input.iconGlyphName,
                    "iconUrl" to input.iconUrl?.take(800),
                    "featureBannerUrl" to input.featureBannerUrl?.take(800),
                    "screenshotUrls" to input.screenshotUrls.take(10),
                    "monetizationTier" to input.monetizationTier.name,
                    "priceDisplay" to input.priceDisplay?.take(24),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "packageName" to input.packageName.trim(),
                    "name" to input.name.trim(),
                    "categoryId" to input.categoryId,
                    "categoryLabel" to input.categoryLabel.take(64),
                    "appType" to input.appType.name,
                    "shortDescription" to input.shortDescription.trim(),
                    "fullDescription" to input.fullDescription.trim(),
                    "whatsNew" to input.whatsNew.trim().take(1500),
                    "currentVersionName" to input.currentVersionName.trim().take(40),
                    "currentVersionCode" to input.currentVersionCode.toLong(),
                    "fileSizeLabel" to input.fileSizeLabel.trim().take(32),
                    "androidCompatibility" to input.androidCompatibility.trim().take(40),
                    "contentRating" to input.contentRating.trim().take(40),
                    "approvalStatus" to statusStr,
                    "published" to false,
                    "publishedOrderScore" to score,
                    "accentColorHex" to input.accentColorHex,
                    "iconGlyph" to input.iconGlyphName,
                    "screenshotUrls" to input.screenshotUrls.take(10),
                    "monetizationTier" to input.monetizationTier.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!input.iconUrl.isNullOrBlank()) updates["iconUrl"] = input.iconUrl.take(800)
                if (!input.featureBannerUrl.isNullOrBlank()) updates["featureBannerUrl"] = input.featureBannerUrl.take(800)
                if (!input.priceDisplay.isNullOrBlank()) updates["priceDisplay"] = input.priceDisplay.take(24)
                docRef.update(updates).await()
            }
            Result.success(appId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitApkVersion(
        app: MarketplaceApp,
        versionId: String,
        versionName: String,
        versionCode: Long,
        releaseNotes: String,
        minAndroidVersion: String,
        fileSizeLabel: String,
        fileSizeBytes: Long,
        sha256Checksum: String,
        apkStoragePath: String?,
        apkDownloadUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val versionPath = "apps/${app.id}/versions/$versionId"
        return try {
            require(sha256Checksum.trim().length in 16..128) { "SHA-256 checksum required" }
            require(fileSizeBytes >= 1L) { "File size must be > 0 bytes" }
            require(versionCode >= 1L) { "Version code must be >= 1" }

            val versionRef = db.collection("apps").document(app.id)
                .collection("versions").document(versionId)
            val versionPayload = mapOf(
                "appId" to app.id,
                "developerUid" to uid,
                "packageName" to app.packageName,
                "versionName" to versionName.trim().take(40),
                "versionCode" to versionCode,
                "releaseNotes" to releaseNotes.trim().take(1500),
                "minAndroidVersion" to minAndroidVersion.trim().take(60),
                "fileSizeLabel" to fileSizeLabel.trim().take(32),
                "fileSizeBytes" to fileSizeBytes,
                "sha256Checksum" to sha256Checksum.trim(),
                "apkStoragePath" to apkStoragePath?.take(500),
                "apkDownloadUrl" to apkDownloadUrl?.take(1000),
                "securityStatus" to "PENDING",
                "approvedAndPublished" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val appUpdates = mutableMapOf<String, Any>(
                "currentVersionName" to versionName.trim().take(40),
                "currentVersionCode" to versionCode,
                "whatsNew" to releaseNotes.trim().take(1500),
                "fileSizeLabel" to fileSizeLabel.trim().take(32),
                "androidCompatibility" to minAndroidVersion.trim().take(40),
                "latestSha256" to sha256Checksum.trim(),
                "approvalStatus" to "PENDING_REVIEW",
                "published" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!apkStoragePath.isNullOrBlank()) appUpdates["latestApkStoragePath"] = apkStoragePath.take(500)
            if (!apkDownloadUrl.isNullOrBlank()) appUpdates["latestDownloadUrl"] = apkDownloadUrl.take(1000)

            val batch = db.batch()
            batch.set(versionRef, versionPayload)
            batch.update(db.collection("apps").document(app.id), appUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, versionPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDraftOrRejectedApp(appId: String): Result<Unit> {
        val path = "apps/$appId"
        return try {
            requireUserId()
            db.collection("apps").document(appId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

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
