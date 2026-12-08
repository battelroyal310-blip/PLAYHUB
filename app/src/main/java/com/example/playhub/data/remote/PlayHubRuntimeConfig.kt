package com.example.playhub.data.remote

import com.example.BuildConfig

object PlayHubRuntimeConfig {
    private fun sanitize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("YOUR_", ignoreCase = true)) return ""
        if (trimmed.startsWith("MY_", ignoreCase = true)) return ""
        return trimmed
    }

    val imageKitPublicKey: String
        get() = sanitize(BuildConfig.IMAGEKIT_PUBLIC_KEY)

    val imageKitUrlEndpoint: String
        get() = sanitize(BuildConfig.IMAGEKIT_URL_ENDPOINT).trimEnd('/')

    val apiBaseUrl: String
        get() = sanitize(BuildConfig.PLAYHUB_API_BASE)
            .ifBlank { sanitize(BuildConfig.PLAYHUB_API_BASE_URL) }
            .trimEnd('/')

    val firebaseRtdbUrl: String
        get() = sanitize(BuildConfig.FIREBASE_RTDB_URL).trimEnd('/')

    val isImageKitClientConfigured: Boolean
        get() = imageKitPublicKey.isNotEmpty() && imageKitUrlEndpoint.startsWith("https://")

    val isImageKitUploadReady: Boolean
        get() = isImageKitClientConfigured && isBackendApiConfigured

    val isBackendApiConfigured: Boolean
        get() = apiBaseUrl.startsWith("https://") || apiBaseUrl.startsWith("http://")

    val isRtdbConfigured: Boolean
        get() = firebaseRtdbUrl.startsWith("https://")

    fun buildImageKitTransformUrl(
        rawUrl: String?,
        width: Int = 512,
        height: Int? = null
    ): String? {
        val cleaned = rawUrl?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) return null
        if (!cleaned.contains("ik.imagekit.io", ignoreCase = true)) return cleaned
        val transform = buildString {
            append("w-").append(width)
            if (height != null) append(",h-").append(height)
            append(",c-at_max,f-auto,q-85")
        }
        val sep = if ('?' in cleaned) "&" else "?"
        return if ("tr=" in cleaned) cleaned else "$cleaned${sep}tr=$transform"
    }
}
