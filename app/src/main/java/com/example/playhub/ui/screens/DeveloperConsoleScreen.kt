package com.example.playhub.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.playhub.data.remote.DeveloperAppDraftInput
import com.example.playhub.data.remote.ImageKitFolder
import com.example.playhub.data.remote.PlayHubRuntimeConfig
import com.example.playhub.domain.model.AppApprovalStatus
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.ui.components.AppIconBadge
import com.example.playhub.ui.state.PlayHubUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperConsoleScreen(
    uiState: PlayHubUiState,
    onBack: () -> Unit,
    onSaveDeveloperProfile: (String, String, String, String, String?) -> Unit,
    onSaveApp: (DeveloperAppDraftInput) -> Unit,
    onInspectApkUri: (Uri) -> Unit,
    onSubmitApkRelease: (MarketplaceApp, Uri?, String, String, Int, String) -> Unit,
    onUploadImage: (Uri, ImageKitFolder, String, (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val devProfile = uiState.developerProfile
    val userProfile = uiState.userProfile
    val metrics = uiState.developerMetrics

    var showProfileEditor by remember(devProfile) { mutableStateOf(devProfile == null) }
    var fullName by remember(devProfile, userProfile) {
        mutableStateOf(devProfile?.fullName ?: userProfile?.displayName.orEmpty())
    }
    var developerName by remember(devProfile) { mutableStateOf(devProfile?.developerName.orEmpty()) }
    var devEmail by remember(devProfile, userProfile) {
        mutableStateOf(devProfile?.email ?: userProfile?.email.orEmpty())
    }
    var contactInfo by remember(devProfile) { mutableStateOf(devProfile?.contactInfo.orEmpty()) }
    var profileImageUrl by remember(devProfile) { mutableStateOf(devProfile?.profileImageUrl.orEmpty()) }

    var editingApp by remember { mutableStateOf<MarketplaceApp?>(null) }
    var showAppEditor by remember { mutableStateOf(false) }
    var apkUploadTargetApp by remember { mutableStateOf<MarketplaceApp?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadImage(uri, ImageKitFolder.DEVELOPER_AVATARS, "dev_avatar") { url ->
                profileImageUrl = url
            }
        }
    }

    val isApprovedDev = devProfile?.approvalStatus == AppApprovalStatus.APPROVED && devProfile.accountActive

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("developer_console_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Developer Console",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = devProfile?.developerName ?: "Studio Registration",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("dev_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isApprovedDev || uiState.isAdmin) {
                        Button(
                            onClick = {
                                editingApp = null
                                showAppEditor = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("dev_new_app_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New App")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.transferProgress.isInProgress) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = uiState.transferProgress.activeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            LinearProgressIndicator(
                                progress = { uiState.transferProgress.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Studio Status & Profile Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (profileImageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = PlayHubRuntimeConfig.buildImageKitTransformUrl(profileImageUrl, 160, 160),
                                        contentDescription = devProfile?.developerName ?: "Studio Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = devProfile?.developerName ?: "Register Developer Studio",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    val statusLabel = devProfile?.approvalStatus?.name ?: "UNREGISTERED"
                                    Text(
                                        text = "Status: $statusLabel • ImageKit Upload: ${if (PlayHubRuntimeConfig.isImageKitUploadReady) "Ready" else "Backend URL Needed"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (devProfile != null) {
                                IconButton(onClick = { showProfileEditor = !showProfileEditor }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Studio Profile")
                                }
                            }
                        }

                        if (devProfile?.approvalStatus == AppApprovalStatus.REJECTED && devProfile.rejectionReason.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "Rejection Reason: ${devProfile.rejectionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (showProfileEditor) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Legal Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("dev_full_name_input")
                            )
                            OutlinedTextField(
                                value = developerName,
                                onValueChange = { developerName = it },
                                label = { Text("Studio / Developer Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("dev_studio_name_input")
                            )
                            OutlinedTextField(
                                value = devEmail,
                                onValueChange = { devEmail = it },
                                label = { Text("Developer Email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactInfo,
                                onValueChange = { contactInfo = it },
                                label = { Text("Support Contact / Website") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("dev_contact_input")
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = PlayHubRuntimeConfig.isImageKitUploadReady && !uiState.isBusyAction,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload Avatar")
                                }
                                Button(
                                    onClick = {
                                        onSaveDeveloperProfile(
                                            fullName,
                                            developerName,
                                            devEmail,
                                            contactInfo,
                                            profileImageUrl.ifBlank { null }
                                        )
                                        showProfileEditor = false
                                    },
                                    enabled = !uiState.isBusyAction && fullName.trim().length >= 2 && developerName.trim().length >= 2 && contactInfo.trim().length >= 3,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).testTag("save_dev_profile_button")
                                ) {
                                    Text(if (devProfile == null) "Submit Registration" else "Update Profile")
                                }
                            }
                        }
                    }
                }
            }

            // Dashboard Analytics
            if (isApprovedDev || uiState.isAdmin) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Developer Analytics",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DevMetricTile("Total", metrics.totalApps.toString(), Modifier.weight(1f))
                            DevMetricTile("Live", metrics.publishedApps.toString(), Modifier.weight(1f))
                            DevMetricTile("Pending", metrics.pendingApps.toString(), Modifier.weight(1f))
                            DevMetricTile("Rejected", metrics.rejectedApps.toString(), Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DevMetricTile("Downloads", metrics.totalDownloads.toString(), Modifier.weight(1f))
                            DevMetricTile("Views", metrics.totalViews.toString(), Modifier.weight(1f))
                            DevMetricTile(
                                "Avg Rating",
                                if (metrics.averageRating > 0f) String.format("%.1f ★", metrics.averageRating) else "—",
                                Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Your Applications (${uiState.developerApps.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (uiState.developerApps.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("No apps created yet", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Tap 'New App' above to publish metadata, upload ImageKit icons & screenshots, and attach signed APK builds.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.developerApps, key = { "devapp_${it.id}" }) { app ->
                        DeveloperAppManageCard(
                            app = app,
                            onEdit = {
                                editingApp = app
                                showAppEditor = true
                            },
                            onUploadApk = { apkUploadTargetApp = app }
                        )
                    }
                }
            }
        }
    }

    if (showAppEditor) {
        DeveloperAppEditorDialog(
            existingApp = editingApp,
            categories = uiState.categories,
            isBusy = uiState.isBusyAction,
            imageKitReady = PlayHubRuntimeConfig.isImageKitUploadReady,
            onUploadImage = onUploadImage,
            onDismiss = { showAppEditor = false },
            onSave = { input ->
                onSaveApp(input)
                showAppEditor = false
            }
        )
    }

    val targetApkApp = apkUploadTargetApp
    if (targetApkApp != null) {
        ApkReleaseUploadDialog(
            app = targetApkApp,
            inspected = uiState.lastInspectedApk,
            isBusy = uiState.isBusyAction,
            backendConfigured = PlayHubRuntimeConfig.isBackendApiConfigured,
            onPickApk = onInspectApkUri,
            onDismiss = { apkUploadTargetApp = null },
            onSubmit = { uri, notes, verName, verCode, sha ->
                onSubmitApkRelease(targetApkApp, uri, notes, verName, verCode, sha)
                apkUploadTargetApp = null
            }
        )
    }
}

@Composable
private fun DevMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeveloperAppManageCard(
    app: MarketplaceApp,
    onEdit: () -> Unit,
    onUploadApk: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconBadge(
                    glyph = app.iconGlyph,
                    accentColorHex = app.accentColorHex,
                    iconUrl = app.iconUrl,
                    contentDescription = app.name,
                    size = 48.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${app.packageName} • v${app.currentVersionName} (${app.currentVersionCode})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Status: ${app.approvalStatus.name} • Published: ${app.isPublished}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (!app.rejectionReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = "Admin Note: ${app.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Metadata")
                }
                Button(
                    onClick = onUploadApk,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Release APK")
                }
            }
        }
    }
}
