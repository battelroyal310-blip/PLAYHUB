package com.example.playhub.data.apk

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.playhub.data.remote.PlayHubRuntimeConfig
import com.example.playhub.domain.model.ApkInspectionMetadata
import com.example.playhub.domain.model.AppVersion
import com.example.playhub.domain.model.DownloadRecord
import com.example.playhub.domain.model.MarketplaceApp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object ApkSecurityHelper {
    private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")

    fun isValidPackageName(packageName: String): Boolean =
        packageName.length in 3..140 && PACKAGE_REGEX.matches(packageName)

    fun isZipApkMagic(firstFourBytes: ByteArray): Boolean =
        firstFourBytes.size >= 4 &&
            firstFourBytes[0] == 0x50.toByte() &&
            firstFourBytes[1] == 0x4B.toByte() &&
            firstFourBytes[2] == 0x03.toByte() &&
            firstFourBytes[3] == 0x04.toByte()

    fun computeSha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun computeSha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        var read: Int
        while (input.read(buffer).also { read = it } != -1) {
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun formatBytesLabel(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.1f MB", mb)
    }

    fun verifyChecksumMatch(expectedSha256: String?, actualSha256: String): Boolean {
        val expected = expectedSha256?.trim().orEmpty()
        if (expected.isEmpty()) return true
        return expected.equals(actualSha256.trim(), ignoreCase = true)
    }
}

data class UploadedApkReceipt(
    val apkStoragePath: String,
    val downloadEndpoint: String,
    val sha256Checksum: String,
    val fileSizeBytes: Long
)

data class DownloadedApkResult(
    val appId: String,
    val versionName: String,
    val versionCode: Int,
    val sha256Checksum: String,
    val fileSizeBytes: Long,
    val cachedFile: File,
    val publicDownloadsSaved: Boolean
)

class ApkValidatorAndTransferManager(
    private val auth: FirebaseAuth = Firebase.auth,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()
) {
    suspend fun inspectLocalApk(context: Context, uri: Uri): Result<ApkInspectionMetadata> =
        withContext(Dispatchers.IO) {
            try {
                val tempFile = File(context.cacheDir, "inspect_${System.currentTimeMillis()}.apk")
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { out -> input.copyTo(out) }
                    } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected APK file."))

                    val length = tempFile.length()
                    require(length in 1024L..(150L * 1024L * 1024L)) {
                        "APK size must be between 1 KB and 150 MB."
                    }

                    val header = ByteArray(4)
                    tempFile.inputStream().use { it.read(header) }
                    val isZip = ApkSecurityHelper.isZipApkMagic(header)
                    require(isZip) { "Selected file is not a valid Android APK archive." }

                    val sha256 = tempFile.inputStream().use { ApkSecurityHelper.computeSha256(it) }
                    val pm = context.packageManager
                    @Suppress("DEPRECATION")
                    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageArchiveInfo(
                            tempFile.absolutePath,
                            PackageManager.PackageInfoFlags.of(0L)
                        )
                    } else {
                        pm.getPackageArchiveInfo(tempFile.absolutePath, 0)
                    } ?: return@withContext Result.failure(
                        IllegalStateException("Could not parse AndroidManifest from APK file.")
                    )

                    val minSdk = pkgInfo.applicationInfo?.minSdkVersion ?: 24
                    val vCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
                    val vName = pkgInfo.versionName ?: "1.0.0"

                    Result.success(
                        ApkInspectionMetadata(
                            packageName = pkgInfo.packageName,
                            versionName = vName,
                            versionCode = vCode.coerceAtLeast(1L),
                            minSdkVersion = minSdk,
                            fileSizeBytes = length,
                            fileSizeLabel = ApkSecurityHelper.formatBytesLabel(length),
                            sha256Checksum = sha256,
                            isZipValid = true
                        )
                    )
                } finally {
                    tempFile.delete()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun uploadApkToBackend(
        context: Context,
        uri: Uri,
        appId: String,
        versionId: String,
        metadata: ApkInspectionMetadata,
        onProgress: (Float) -> Unit
    ): Result<UploadedApkReceipt> = withContext(Dispatchers.IO) {
        try {
            val apiBase = PlayHubRuntimeConfig.apiBaseUrl
            if (!PlayHubRuntimeConfig.isBackendApiConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("PLAYHUB_API_BASE_URL not configured. Deploy /backend and set URL in Secrets.")
                )
            }
            val user = auth.currentUser
                ?: return@withContext Result.failure(IllegalStateException("Sign in required before uploading APKs."))
            val idToken = user.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Unable to fetch Firebase ID token."))

            val tempFile = File(context.cacheDir, "upload_${appId}_${versionId}.apk")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { out -> input.copyTo(out) }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to stream selected APK."))

                val progressBody = ProgressFileRequestBody(
                    file = tempFile,
                    contentType = "application/vnd.android.package-archive".toMediaTypeOrNull(),
                    onProgress = onProgress
                )

                val body = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("appId", appId)
                    .addFormDataPart("versionId", versionId)
                    .addFormDataPart("packageName", metadata.packageName)
                    .addFormDataPart("versionName", metadata.versionName)
                    .addFormDataPart("versionCode", metadata.versionCode.toString())
                    .addFormDataPart("expectedSha256", metadata.sha256Checksum)
                    .addFormDataPart("apk", "${metadata.packageName}-${metadata.versionCode}.apk", progressBody)
                    .build()

                val request = Request.Builder()
                    .url("$apiBase/api/apk/upload")
                    .header("Authorization", "Bearer $idToken")
                    .post(body)
                    .build()

                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = runCatching { JSONObject(raw).optString("error") }
                            .getOrNull()?.takeIf { it.isNotBlank() }
                            ?: "APK upload failed (${response.code})"
                        return@withContext Result.failure(IllegalStateException(msg))
                    }
                    val json = JSONObject(raw)
                    Result.success(
                        UploadedApkReceipt(
                            apkStoragePath = json.getString("apkStoragePath"),
                            downloadEndpoint = json.getString("downloadEndpoint"),
                            sha256Checksum = json.getString("sha256Checksum"),
                            fileSizeBytes = json.getLong("fileSizeBytes")
                        )
                    )
                }
            } finally {
                tempFile.delete()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadVerifiedApk(
        context: Context,
        app: MarketplaceApp,
        version: AppVersion?,
        onProgress: (Float) -> Unit
    ): Result<DownloadedApkResult> = withContext(Dispatchers.IO) {
        try {
            val user = auth.currentUser
                ?: return@withContext Result.failure(IllegalStateException("Sign in required to download APKs."))
            val targetVersionId = version?.id ?: "latest"
            val expectedSha = version?.sha256Checksum ?: app.latestSha256
            val rawUrl = version?.apkDownloadUrl ?: app.latestDownloadUrl

            val resolvedDownloadUrl = when {
                PlayHubRuntimeConfig.isBackendApiConfigured && version != null &&
                    (rawUrl.isNullOrBlank() || rawUrl.startsWith("/api/")) -> {
                    val idToken = user.getIdToken(false).await().token
                        ?: return@withContext Result.failure(IllegalStateException("Missing auth token."))
                    val apiBase = PlayHubRuntimeConfig.apiBaseUrl
                    val authReq = Request.Builder()
                        .url("$apiBase/api/apk/download/${app.id}/$targetVersionId")
                        .header("Authorization", "Bearer $idToken")
                        .get()
                        .build()
                    client.newCall(authReq).execute().use { res ->
                        val bodyStr = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            val errMsg = runCatching { JSONObject(bodyStr).optString("error") }
                                .getOrNull()?.takeIf { it.isNotBlank() }
                                ?: "Download authorization failed (${res.code})"
                            return@withContext Result.failure(IllegalStateException(errMsg))
                        }
                        val signedPath = JSONObject(bodyStr).getString("signedUrl")
                        if (signedPath.startsWith("http")) signedPath else "$apiBase$signedPath"
                    }
                }
                !rawUrl.isNullOrBlank() && rawUrl.startsWith("https://") -> rawUrl
                else -> return@withContext Result.failure(
                    IllegalStateException("No verified APK binary URL uploaded for ${app.name} yet.")
                )
            }

            val apkDir = File(context.cacheDir, "apks").apply { mkdirs() }
            val safeFile = "${app.id}_v${version?.versionCode ?: app.currentVersionCode}.apk"
            val outFile = File(apkDir, safeFile)

            val downloadReq = Request.Builder().url(resolvedDownloadUrl).get().build()
            client.newCall(downloadReq).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("APK download failed (${res.code})"))
                }
                val body = res.body ?: return@withContext Result.failure(IllegalStateException("Empty APK response"))
                val total = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    outFile.outputStream().use { output ->
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }

            val actualSha = outFile.inputStream().use { ApkSecurityHelper.computeSha256(it) }
            if (!ApkSecurityHelper.verifyChecksumMatch(expectedSha, actualSha)) {
                outFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Security Error: Downloaded APK SHA-256 checksum mismatch.")
                )
            }

            val savedToDownloads = copyToPublicDownloads(context, outFile, safeFile)
            onProgress(1f)
            Result.success(
                DownloadedApkResult(
                    appId = app.id,
                    versionName = version?.versionName ?: app.currentVersionName,
                    versionCode = version?.versionCode ?: app.currentVersionCode,
                    sha256Checksum = actualSha,
                    fileSizeBytes = outFile.length(),
                    cachedFile = outFile,
                    publicDownloadsSaved = savedToDownloads
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildOpenApkIntent(context: Context, cachedFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cachedFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun copyToPublicDownloads(context: Context, source: File, fileName: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PLAYHUB")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

    companion object {
        fun resolveInstalledVersionCode(
            context: Context,
            packageName: String,
            downloadHistory: List<DownloadRecord>,
            appId: String
        ): Int? {
            val deviceVersion = runCatching {
                val pm = context.packageManager
                @Suppress("DEPRECATION")
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    pm.getPackageInfo(packageName, 0)
                }
                PackageInfoCompat.getLongVersionCode(info).toInt()
            }.getOrNull()
            if (deviceVersion != null) return deviceVersion

            return downloadHistory
                .filter { it.appId == appId }
                .mapNotNull { it.installedVersionCode ?: it.versionCode }
                .maxOrNull()
        }
    }
}

private class ProgressFileRequestBody(
    private val file: File,
    private val contentType: MediaType?,
    private val onProgress: (Float) -> Unit
) : RequestBody() {
    override fun contentType(): MediaType? = contentType
    override fun contentLength(): Long = file.length()
    override fun writeTo(sink: BufferedSink) {
        val total = contentLength().coerceAtLeast(1L)
        var uploaded = 0L
        file.source().use { source ->
            val buffer = okio.Buffer()
            var readCount: Long
            while (source.read(buffer, 16 * 1024).also { readCount = it } != -1L) {
                sink.write(buffer, readCount)
                uploaded += readCount
                onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
            }
        }
    }
}
