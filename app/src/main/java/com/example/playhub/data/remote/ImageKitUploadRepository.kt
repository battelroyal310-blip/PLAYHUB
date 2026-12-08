package com.example.playhub.data.remote

import android.content.Context
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ImageKitAuthSignature(
    val token: String,
    val expire: Long,
    val signature: String
)

enum class ImageKitFolder(val remoteFolder: String) {
    APP_ICONS("/playhub/icons"),
    SCREENSHOTS("/playhub/screenshots"),
    BANNERS("/playhub/banners"),
    DEVELOPER_AVATARS("/playhub/developers")
}

class ImageKitUploadRepository(
    private val auth: FirebaseAuth = Firebase.auth,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    val isUploadReady: Boolean
        get() = PlayHubRuntimeConfig.isImageKitUploadReady

    suspend fun uploadImageUri(
        context: Context,
        uri: Uri,
        folder: ImageKitFolder,
        fileNamePrefix: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val publicKey = PlayHubRuntimeConfig.imageKitPublicKey
            val apiBase = PlayHubRuntimeConfig.apiBaseUrl
            if (publicKey.isBlank() || PlayHubRuntimeConfig.imageKitUrlEndpoint.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("ImageKit Public Key / URL Endpoint not configured in AI Studio Secrets.")
                )
            }
            if (!PlayHubRuntimeConfig.isBackendApiConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("PLAYHUB Backend API URL not configured for secure ImageKit signing.")
                )
            }

            val currentUser = auth.currentUser
                ?: return@withContext Result.failure(IllegalStateException("Sign in required before uploading images."))
            val idToken = currentUser.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Unable to acquire Firebase ID token."))

            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Unable to read selected image."))
            require(bytes.isNotEmpty() && bytes.size <= 10 * 1024 * 1024) {
                "Image size must be between 1 byte and 10 MB."
            }

            val authSig = fetchBackendAuthSignature(apiBase, idToken, folder.remoteFolder)
            val safeName = "${fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}_${System.currentTimeMillis()}.jpg"
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("publicKey", publicKey)
                .addFormDataPart("token", authSig.token)
                .addFormDataPart("expire", authSig.expire.toString())
                .addFormDataPart("signature", authSig.signature)
                .addFormDataPart("fileName", safeName)
                .addFormDataPart("folder", folder.remoteFolder)
                .addFormDataPart("useUniqueFileName", "true")
                .addFormDataPart(
                    "file",
                    safeName,
                    bytes.toRequestBody(mimeType.toMediaTypeOrNull())
                )
                .build()

            val uploadReq = Request.Builder()
                .url("https://upload.imagekit.io/api/v1/files/upload")
                .post(multipart)
                .build()

            client.newCall(uploadReq).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = runCatching { JSONObject(rawBody).optString("message") }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "ImageKit upload failed (${response.code})"
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val url = JSONObject(rawBody).optString("url")
                if (url.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("ImageKit response missing URL."))
                }
                Result.success(url)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchBackendAuthSignature(
        apiBase: String,
        idToken: String,
        remoteFolder: String
    ): ImageKitAuthSignature {
        val payload = JSONObject().put("folder", remoteFolder).toString()
        val req = Request.Builder()
            .url("$apiBase/api/imagekit/auth")
            .header("Authorization", "Bearer $idToken")
            .post(payload.toRequestBody("application/json".toMediaTypeOrNull()))
            .build()

        client.newCall(req).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching { JSONObject(raw).optString("error") }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Backend ImageKit auth failed (${response.code})"
                throw IllegalStateException(errMsg)
            }
            val json = JSONObject(raw)
            return ImageKitAuthSignature(
                token = json.getString("token"),
                expire = json.getLong("expire"),
                signature = json.getString("signature")
            )
        }
    }
}
