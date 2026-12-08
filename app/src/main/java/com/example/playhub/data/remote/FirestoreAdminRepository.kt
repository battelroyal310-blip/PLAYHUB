package com.example.playhub.data.remote

import com.example.playhub.domain.model.AdminSettingsConfig
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppReportItem
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.AppVersion
import com.example.playhub.domain.model.AuditLogEntry
import com.example.playhub.domain.model.DeveloperProfile
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.ReportStatus
import com.example.playhub.domain.model.SecurityReviewStatus
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole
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

class FirestoreAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireAdminUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Admin session required.")

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireAdminUid()
        db.collection("users").snapshots()
            .map { snap ->
                snap.toObjects(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.toDomain() }
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.LIST, "users", uid)
                throw err
            }
            .collect { emit(it) }
    }

    fun observeAllDevelopers(): Flow<List<DeveloperProfile>> = flow {
        val uid = requireAdminUid()
        db.collection("developers").snapshots()
            .map { snap ->
                snap.toObjects(DeveloperProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.toDomain() }
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.LIST, "developers", uid)
                throw err
            }
            .collect { emit(it) }
    }

    fun observeAllAppsForAdmin(): Flow<List<MarketplaceApp>> = flow {
        val uid = requireAdminUid()
        db.collection("apps").snapshots()
            .map { snap ->
                snap.toObjects(MarketplaceAppDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.toDomain() }
                    .sortedByDescending { it.publishedOrderScore }
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.LIST, "apps", uid)
                throw err
            }
            .collect { emit(it) }
    }

    fun observeAllCategoriesForAdmin(): Flow<List<AppCategory>> = flow {
        val uid = requireAdminUid()
        db.collection("categories").snapshots()
            .map { snap ->
                snap.toObjects(AppCategoryDto::class.java)
                    .sortedBy { it.sortOrder }
                    .map { it.toDomain() }
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.LIST, "categories", uid)
                throw err
            }
            .collect { emit(it) }
    }

    fun observeAllReports(): Flow<List<AppReportItem>> = flow {
        val uid = requireAdminUid()
        db.collection("reports").snapshots()
            .map { snap ->
                snap.toObjects(AppReportDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.toDomain() }
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.LIST, "reports", uid)
                throw err
            }
            .collect { emit(it) }
    }

    fun observePlatformSettings(): Flow<AdminSettingsConfig> = flow {
        val uid = requireAdminUid()
        db.collection("adminSettings").document("platform").snapshots()
            .map { snap ->
                snap.toObject(AdminSettingsDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDomain()
                    ?: AdminSettingsConfig()
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.GET, "adminSettings/platform", uid)
                throw err
            }
            .collect { emit(it) }
    }

    fun observeAuditLogs(): Flow<List<AuditLogEntry>> = flow {
        val uid = requireAdminUid()
        db.collection("auditLogs").snapshots()
            .map { snap ->
                snap.toObjects(AuditLogDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .map { it.toDomain() }
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.LIST, "auditLogs", uid)
                throw err
            }
            .collect { emit(it) }
    }

    fun observeAllVersionsForApp(appId: String): Flow<List<AppVersion>> = flow {
        val uid = requireAdminUid()
        db.collection("apps").document(appId).collection("versions").snapshots()
            .map { snap ->
                snap.toObjects(AppVersionDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.toDomain() }
                    .sortedByDescending { it.versionCode }
            }
            .catch { err ->
                unwrapAndLog(err, OperationType.LIST, "apps/$appId/versions", uid)
                throw err
            }
            .collect { emit(it) }
    }

    suspend fun approveDeveloper(developerUid: String, developerName: String): Result<Unit> =
        executeAdminMutation("developers/$developerUid") { adminUid ->
            val batch = db.batch()
            batch.update(
                db.collection("developers").document(developerUid),
                mapOf(
                    "accountStatus" to "ACTIVE",
                    "approvalStatus" to "APPROVED",
                    "rejectionReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(developerUid),
                mapOf(
                    "role" to UserRole.DEVELOPER.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(developerUid).collection("notifications").document(),
                mapOf(
                    "title" to "Developer Account Approved",
                    "body" to "Your developer studio '$developerName' is now approved to submit apps on PLAYHUB.",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            appendAuditLog(
                batch = batch,
                adminUid = adminUid,
                action = "APPROVE_DEVELOPER",
                targetCollection = "developers",
                targetId = developerUid,
                details = "Approved developer studio $developerName"
            )
            batch.commit().await()
        }

    suspend fun rejectDeveloper(developerUid: String, developerName: String, reason: String): Result<Unit> =
        executeAdminMutation("developers/$developerUid") { adminUid ->
            val cleanReason = reason.trim().take(500)
            require(cleanReason.length >= 3) { "Rejection reason required" }
            val batch = db.batch()
            batch.update(
                db.collection("developers").document(developerUid),
                mapOf(
                    "accountStatus" to "SUSPENDED",
                    "approvalStatus" to "REJECTED",
                    "rejectionReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(developerUid).collection("notifications").document(),
                mapOf(
                    "title" to "Developer Application Rejected",
                    "body" to "$developerName: $cleanReason",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            appendAuditLog(
                batch = batch,
                adminUid = adminUid,
                action = "REJECT_DEVELOPER",
                targetCollection = "developers",
                targetId = developerUid,
                details = "Rejected $developerName: $cleanReason"
            )
            batch.commit().await()
        }

    suspend fun approveAndPublishApp(
        app: MarketplaceApp,
        latestVersionId: String? = null
    ): Result<Unit> = executeAdminMutation("apps/${app.id}") { adminUid ->
        val batch = db.batch()
        batch.update(
            db.collection("apps").document(app.id),
            mapOf(
                "approvalStatus" to "APPROVED",
                "published" to true,
                "rejectionReason" to "",
                "publishedOrderScore" to (System.currentTimeMillis() / 1000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (!latestVersionId.isNullOrBlank()) {
            batch.update(
                db.collection("apps").document(app.id).collection("versions").document(latestVersionId),
                mapOf(
                    "securityStatus" to SecurityReviewStatus.PASSED.name,
                    "approvedAndPublished" to true,
                    "rejectionReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        if (app.developerUid.isNotBlank()) {
            batch.set(
                db.collection("users").document(app.developerUid).collection("notifications").document(),
                mapOf(
                    "title" to "App Approved & Published",
                    "body" to "${app.name} v${app.currentVersionName} is now live on PLAYHUB.",
                    "appId" to app.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        appendAuditLog(
            batch = batch,
            adminUid = adminUid,
            action = "APPROVE_PUBLISH_APP",
            targetCollection = "apps",
            targetId = app.id,
            details = "Approved and published ${app.name} (${app.packageName}) v${app.currentVersionName}"
        )
        batch.commit().await()
    }

    suspend fun rejectApp(
        app: MarketplaceApp,
        reason: String,
        latestVersionId: String? = null
    ): Result<Unit> = executeAdminMutation("apps/${app.id}") { adminUid ->
        val cleanReason = reason.trim().take(500)
        require(cleanReason.length >= 3) { "Rejection reason required" }
        val batch = db.batch()
        batch.update(
            db.collection("apps").document(app.id),
            mapOf(
                "approvalStatus" to "REJECTED",
                "published" to false,
                "rejectionReason" to cleanReason,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (!latestVersionId.isNullOrBlank()) {
            batch.update(
                db.collection("apps").document(app.id).collection("versions").document(latestVersionId),
                mapOf(
                    "securityStatus" to SecurityReviewStatus.FAILED.name,
                    "approvedAndPublished" to false,
                    "rejectionReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        if (app.developerUid.isNotBlank()) {
            batch.set(
                db.collection("users").document(app.developerUid).collection("notifications").document(),
                mapOf(
                    "title" to "App Review Rejected",
                    "body" to "${app.name}: $cleanReason",
                    "appId" to app.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        appendAuditLog(
            batch = batch,
            adminUid = adminUid,
            action = "REJECT_APP",
            targetCollection = "apps",
            targetId = app.id,
            details = "Rejected ${app.name}: $cleanReason"
        )
        batch.commit().await()
    }

    suspend fun setAppPublishedState(app: MarketplaceApp, published: Boolean): Result<Unit> =
        executeAdminMutation("apps/${app.id}") { adminUid ->
            val batch = db.batch()
            batch.update(
                db.collection("apps").document(app.id),
                mapOf(
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            appendAuditLog(
                batch = batch,
                adminUid = adminUid,
                action = if (published) "PUBLISH_APP" else "UNPUBLISH_APP",
                targetCollection = "apps",
                targetId = app.id,
                details = "${if (published) "Published" else "Unpublished"} ${app.name}"
            )
            batch.commit().await()
        }

    suspend fun toggleAppFeaturedAndTrending(
        app: MarketplaceApp,
        featured: Boolean,
        trending: Boolean,
        editorsChoice: Boolean
    ): Result<Unit> = executeAdminMutation("apps/${app.id}") { adminUid ->
        val batch = db.batch()
        batch.update(
            db.collection("apps").document(app.id),
            mapOf(
                "featured" to featured,
                "trending" to trending,
                "editorsChoice" to editorsChoice,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        appendAuditLog(
            batch = batch,
            adminUid = adminUid,
            action = "UPDATE_APP_CURATION",
            targetCollection = "apps",
            targetId = app.id,
            details = "Updated curation flags for ${app.name} (featured=$featured, trending=$trending, editorsChoice=$editorsChoice)"
        )
        batch.commit().await()
    }

    suspend fun deleteApp(app: MarketplaceApp): Result<Unit> =
        executeAdminMutation("apps/${app.id}") { adminUid ->
            val batch = db.batch()
            batch.delete(db.collection("apps").document(app.id))
            appendAuditLog(
                batch = batch,
                adminUid = adminUid,
                action = "DELETE_APP",
                targetCollection = "apps",
                targetId = app.id,
                details = "Deleted app ${app.name} (${app.packageName})"
            )
            batch.commit().await()
        }

    suspend fun updateUserRoleOrSuspension(
        targetUser: UserProfile,
        newRole: UserRole,
        suspended: Boolean
    ): Result<Unit> = executeAdminMutation("users/${targetUser.uid}") { adminUid ->
        val batch = db.batch()
        batch.update(
            db.collection("users").document(targetUser.uid),
            mapOf(
                "role" to newRole.key,
                "suspended" to suspended,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val adminRef = db.collection("admins").document(targetUser.uid)
        if (newRole == UserRole.ADMIN) {
            batch.set(adminRef, mapOf("active" to true))
        } else {
            batch.delete(adminRef)
        }
        appendAuditLog(
            batch = batch,
            adminUid = adminUid,
            action = "UPDATE_USER_ACCESS",
            targetCollection = "users",
            targetId = targetUser.uid,
            details = "Set role=${newRole.key}, suspended=$suspended for ${targetUser.email}"
        )
        batch.commit().await()
    }

    suspend fun upsertCategory(
        id: String,
        titleEn: String,
        titleBn: String,
        titleHi: String,
        appType: AppType,
        active: Boolean,
        sortOrder: Int
    ): Result<Unit> = executeAdminMutation("categories/$id") { adminUid ->
        val batch = db.batch()
        batch.set(
            db.collection("categories").document(id),
            mapOf(
                "titleEn" to titleEn.trim().take(60),
                "titleBn" to titleBn.trim().ifBlank { titleEn.trim() }.take(60),
                "titleHi" to titleHi.trim().ifBlank { titleEn.trim() }.take(60),
                "appType" to appType.name,
                "active" to active,
                "sortOrder" to sortOrder.coerceIn(0, 1000).toLong()
            )
        )
        appendAuditLog(
            batch = batch,
            adminUid = adminUid,
            action = "UPSERT_CATEGORY",
            targetCollection = "categories",
            targetId = id,
            details = "Category $titleEn ($appType, active=$active)"
        )
        batch.commit().await()
    }

    suspend fun updateReportStatus(reportId: String, status: ReportStatus): Result<Unit> =
        executeAdminMutation("reports/$reportId") { adminUid ->
            val batch = db.batch()
            batch.update(
                db.collection("reports").document(reportId),
                mapOf(
                    "status" to status.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            appendAuditLog(
                batch = batch,
                adminUid = adminUid,
                action = "MODERATE_REPORT",
                targetCollection = "reports",
                targetId = reportId,
                details = "Marked report as ${status.key}"
            )
            batch.commit().await()
        }

    suspend fun sendNotificationToUser(
        targetUserId: String,
        title: String,
        body: String,
        appId: String? = null
    ): Result<Unit> = executeAdminMutation("users/$targetUserId/notifications") { adminUid ->
        val batch = db.batch()
        val notifRef = db.collection("users").document(targetUserId).collection("notifications").document()
        batch.set(
            notifRef,
            mapOf(
                "title" to title.trim().take(160),
                "body" to body.trim().take(500),
                "appId" to appId?.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
        )
        appendAuditLog(
            batch = batch,
            adminUid = adminUid,
            action = "SEND_NOTIFICATION",
            targetCollection = "notifications",
            targetId = targetUserId,
            details = "Sent '${title.take(60)}' to $targetUserId"
        )
        batch.commit().await()
    }

    suspend fun savePlatformSettings(settings: AdminSettingsConfig): Result<Unit> =
        executeAdminMutation("adminSettings/platform") { adminUid ->
            val batch = db.batch()
            batch.set(
                db.collection("adminSettings").document("platform"),
                mapOf(
                    "maintenanceMode" to settings.maintenanceMode,
                    "requireApkChecksum" to settings.requireApkChecksum,
                    "allowDeveloperRegistrations" to settings.allowDeveloperRegistrations,
                    "monetizationEnabled" to settings.monetizationEnabled,
                    "featuredBannerTitle" to settings.featuredBannerTitle.trim().take(120),
                    "updatedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            appendAuditLog(
                batch = batch,
                adminUid = adminUid,
                action = "UPDATE_PLATFORM_SETTINGS",
                targetCollection = "adminSettings",
                targetId = "platform",
                details = "maintenance=${settings.maintenanceMode}, checksumRequired=${settings.requireApkChecksum}, monetization=${settings.monetizationEnabled}"
            )
            batch.commit().await()
        }

    private fun appendAuditLog(
        batch: com.google.firebase.firestore.WriteBatch,
        adminUid: String,
        action: String,
        targetCollection: String,
        targetId: String,
        details: String
    ) {
        val logRef = db.collection("auditLogs").document()
        batch.set(
            logRef,
            mapOf(
                "actorUid" to adminUid,
                "actorRole" to "admin",
                "action" to action.take(80),
                "targetCollection" to targetCollection.take(64),
                "targetId" to targetId.take(128),
                "details" to details.take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }

    private suspend inline fun executeAdminMutation(
        path: String,
        crossinline block: suspend (adminUid: String) -> Unit
    ): Result<Unit> {
        return try {
            val uid = requireAdminUid()
            block(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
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
