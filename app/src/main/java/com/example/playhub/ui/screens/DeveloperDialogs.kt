package com.example.playhub.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.playhub.data.remote.DeveloperAppDraftInput
import com.example.playhub.data.remote.ImageKitFolder
import com.example.playhub.domain.model.ApkInspectionMetadata
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.MonetizationTier

@Composable
fun DeveloperAppEditorDialog(
    existingApp: MarketplaceApp?,
    categories: List<AppCategory>,
    isBusy: Boolean,
    imageKitReady: Boolean,
    onUploadImage: (Uri, ImageKitFolder, String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (DeveloperAppDraftInput) -> Unit
) {
    var name by remember { mutableStateOf(existingApp?.name.orEmpty()) }
    var packageName by remember { mutableStateOf(existingApp?.packageName ?: "com.studio.app") }
    var appType by remember { mutableStateOf(existingApp?.appType ?: AppType.APP) }
    val matchingCategories = categories.filter { it.appType == null || it.appType == appType }
    var selectedCategory by remember {
        mutableStateOf(
            matchingCategories.firstOrNull { it.id == existingApp?.categoryId }
                ?: matchingCategories.firstOrNull()
        )
    }
    var shortDesc by remember { mutableStateOf(existingApp?.shortDescription.orEmpty()) }
    var fullDesc by remember { mutableStateOf(existingApp?.fullDescription.orEmpty()) }
    var whatsNew by remember { mutableStateOf(existingApp?.whatsNew ?: "Initial release") }
    var versionName by remember { mutableStateOf(existingApp?.currentVersionName ?: "1.0.0") }
    var versionCodeStr by remember { mutableStateOf((existingApp?.currentVersionCode ?: 1).toString()) }
    var iconUrl by remember { mutableStateOf(existingApp?.iconUrl.orEmpty()) }
    var bannerUrl by remember { mutableStateOf(existingApp?.featureBannerUrl.orEmpty()) }
    var screenshotUrls by remember { mutableStateOf(existingApp?.screenshotUrls.orEmpty()) }

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadImage(uri, ImageKitFolder.APP_ICONS, "icon_${name.take(12)}") { iconUrl = it }
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadImage(uri, ImageKitFolder.BANNERS, "banner_${name.take(12)}") { bannerUrl = it }
    }
    val screenshotPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onUploadImage(uri, ImageKitFolder.SCREENSHOTS, "screen_${name.take(12)}") { url ->
                screenshotUrls = (screenshotUrls + url).take(8)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingApp == null) "Create App Listing" else "Edit ${existingApp.name}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("App Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Android Package Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppType.entries.forEach { t ->
                        FilterChip(
                            selected = appType == t,
                            onClick = {
                                appType = t
                                selectedCategory = categories.firstOrNull { it.appType == t }
                            },
                            label = { Text(t.name) }
                        )
                    }
                }
                if (matchingCategories.isNotEmpty()) {
                    Text(
                        text = "Category: ${selectedCategory?.titleEn ?: matchingCategories.first().titleEn}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        matchingCategories.take(4).forEach { cat ->
                            FilterChip(
                                selected = selectedCategory?.id == cat.id,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.titleEn) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = shortDesc,
                    onValueChange = { shortDesc = it },
                    label = { Text("Short Summary (max 240 chars)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fullDesc,
                    onValueChange = { fullDesc = it },
                    label = { Text("Full Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = whatsNew,
                    onValueChange = { whatsNew = it },
                    label = { Text("Release Notes / What's New") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it },
                        label = { Text("Version Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = versionCodeStr,
                        onValueChange = { versionCodeStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Code") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                Text(
                    text = if (imageKitReady) "ImageKit Media Uploads Ready" else "ImageKit upload requires PLAYHUB_API_BASE_URL + Secrets",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = imageKitReady && !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (iconUrl.isBlank()) "Icon" else "Icon ✓") }
                    OutlinedButton(
                        onClick = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = imageKitReady && !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (bannerUrl.isBlank()) "Banner" else "Banner ✓") }
                    OutlinedButton(
                        onClick = { screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = imageKitReady && !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Shot (${screenshotUrls.size})") }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    enabled = !isBusy && name.isNotBlank() && shortDesc.isNotBlank() && fullDesc.isNotBlank(),
                    onClick = {
                        val cat = selectedCategory ?: categories.firstOrNull()
                        onSave(
                            DeveloperAppDraftInput(
                                existingAppId = existingApp?.id,
                                packageName = packageName,
                                name = name,
                                categoryId = cat?.id ?: "tools",
                                categoryLabel = cat?.titleEn ?: "Tools",
                                appType = appType,
                                shortDescription = shortDesc,
                                fullDescription = fullDesc,
                                whatsNew = whatsNew,
                                currentVersionName = versionName,
                                currentVersionCode = versionCodeStr.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                fileSizeLabel = existingApp?.fileSizeLabel ?: "Pending APK",
                                androidCompatibility = existingApp?.androidCompatibility ?: "Android 8.0+",
                                contentRating = existingApp?.contentRating ?: "Everyone",
                                accentColorHex = existingApp?.accentColorHex ?: 0xFF16834CL,
                                iconGlyphName = existingApp?.iconGlyph?.name ?: "TASK_FLOW",
                                iconUrl = iconUrl.ifBlank { null },
                                featureBannerUrl = bannerUrl.ifBlank { null },
                                screenshotUrls = screenshotUrls,
                                monetizationTier = existingApp?.monetization?.tier ?: MonetizationTier.FREE,
                                priceDisplay = existingApp?.monetization?.priceDisplay,
                                submitForReview = false
                            )
                        )
                    }
                ) { Text("Save Draft") }
                Button(
                    enabled = !isBusy && name.isNotBlank() && shortDesc.isNotBlank() && fullDesc.isNotBlank(),
                    onClick = {
                        val cat = selectedCategory ?: categories.firstOrNull()
                        onSave(
                            DeveloperAppDraftInput(
                                existingAppId = existingApp?.id,
                                packageName = packageName,
                                name = name,
                                categoryId = cat?.id ?: "tools",
                                categoryLabel = cat?.titleEn ?: "Tools",
                                appType = appType,
                                shortDescription = shortDesc,
                                fullDescription = fullDesc,
                                whatsNew = whatsNew,
                                currentVersionName = versionName,
                                currentVersionCode = versionCodeStr.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                fileSizeLabel = existingApp?.fileSizeLabel ?: "Pending APK",
                                androidCompatibility = existingApp?.androidCompatibility ?: "Android 8.0+",
                                contentRating = existingApp?.contentRating ?: "Everyone",
                                accentColorHex = existingApp?.accentColorHex ?: 0xFF16834CL,
                                iconGlyphName = existingApp?.iconGlyph?.name ?: "TASK_FLOW",
                                iconUrl = iconUrl.ifBlank { null },
                                featureBannerUrl = bannerUrl.ifBlank { null },
                                screenshotUrls = screenshotUrls,
                                monetizationTier = existingApp?.monetization?.tier ?: MonetizationTier.FREE,
                                priceDisplay = existingApp?.monetization?.priceDisplay,
                                submitForReview = true
                            )
                        )
                    }
                ) { Text("Submit") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ApkReleaseUploadDialog(
    app: MarketplaceApp,
    inspected: ApkInspectionMetadata?,
    isBusy: Boolean,
    backendConfigured: Boolean,
    onPickApk: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (Uri?, String, String, Int, String) -> Unit
) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var releaseNotes by remember { mutableStateOf(app.whatsNew) }
    var versionName by remember(inspected) { mutableStateOf(inspected?.versionName ?: app.currentVersionName) }
    var versionCodeStr by remember(inspected) {
        mutableStateOf((inspected?.versionCode ?: (app.currentVersionCode + 1)).toString())
    }
    var sha256 by remember(inspected) { mutableStateOf(inspected?.sha256Checksum.orEmpty()) }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            onPickApk(uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload APK Release • ${app.name}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (selectedUri == null) "Select .APK File (SAF)" else "APK Selected • Change File")
                }

                if (inspected != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Package: ${inspected.packageName}", style = MaterialTheme.typography.labelMedium)
                            Text("Version: v${inspected.versionName} (${inspected.versionCode}) • ${inspected.fileSizeLabel}", style = MaterialTheme.typography.bodySmall)
                            Text("SHA-256: ${inspected.sha256Checksum.take(24)}…", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else {
                    Text(
                        text = if (backendConfigured) {
                            "Pick an .apk to extract manifest version, size & SHA-256 and upload to backend."
                        } else {
                            "Backend API URL not configured yet. Selecting an .apk still verifies ZIP/SHA-256 locally; binary upload activates once backend URL is set."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = versionName,
                    onValueChange = { versionName = it },
                    label = { Text("Version Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = versionCodeStr,
                    onValueChange = { versionCodeStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Version Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sha256,
                    onValueChange = { sha256 = it },
                    label = { Text("SHA-256 Checksum") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = releaseNotes,
                    onValueChange = { releaseNotes = it },
                    label = { Text("Release Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && sha256.trim().length >= 16 && versionName.isNotBlank(),
                onClick = {
                    onSubmit(
                        selectedUri,
                        releaseNotes,
                        versionName,
                        versionCodeStr.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        sha256
                    )
                }
            ) {
                Text("Submit Release")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
