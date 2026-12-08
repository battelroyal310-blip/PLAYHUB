package com.example.playhub.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.playhub.domain.model.AdminSettingsConfig
import com.example.playhub.domain.model.AppApprovalStatus
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.DeveloperProfile
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.ReportStatus
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole
import com.example.playhub.ui.components.AppIconBadge
import com.example.playhub.ui.state.PlayHubUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminConsoleScreen(
    uiState: PlayHubUiState,
    onBack: () -> Unit,
    onStartAdminSync: () -> Unit,
    onSeedCatalog: () -> Unit,
    onApproveDeveloper: (DeveloperProfile) -> Unit,
    onRejectDeveloper: (DeveloperProfile, String) -> Unit,
    onApproveAndPublishApp: (MarketplaceApp) -> Unit,
    onRejectApp: (MarketplaceApp, String) -> Unit,
    onSetAppPublished: (MarketplaceApp, Boolean) -> Unit,
    onToggleCuration: (MarketplaceApp, Boolean, Boolean, Boolean) -> Unit,
    onDeleteApp: (MarketplaceApp) -> Unit,
    onUpdateUserRole: (UserProfile, UserRole, Boolean) -> Unit,
    onUpsertCategory: (String, String, String, String, AppType, Boolean, Int) -> Unit,
    onUpdateReportStatus: (String, ReportStatus) -> Unit,
    onSendNotification: (String, String, String) -> Unit,
    onSaveSettings: (AdminSettingsConfig) -> Unit,
    onOpenAppDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(uiState.isAdmin) {
        if (uiState.isAdmin) {
            onStartAdminSync()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Review Queue", "Catalog", "Users & Safety")

    var rejectDevTarget by remember { mutableStateOf<DeveloperProfile?>(null) }
    var rejectAppTarget by remember { mutableStateOf<MarketplaceApp?>(null) }
    var deleteAppTarget by remember { mutableStateOf<MarketplaceApp?>(null) }
    var editUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var notifyUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var showCategoryEditor by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<AppCategory?>(null) }

    var settingsDraft by remember(uiState.adminSettings) { mutableStateOf(uiState.adminSettings) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_console_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Super Admin Panel", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (uiState.isRtdbConnected) {
                                "${uiState.onlineUsersCount} users online • RBAC Active"
                            } else {
                                "Firebase RBAC & Audit Console"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        if (!uiState.isAdmin) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Admin privileges required",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Text(
                    text = "Only authorized Super Admin accounts stored in Firestore /admins/{uid} may access moderation controls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        val pendingDevs = uiState.adminDevelopers.count { it.approvalStatus == AppApprovalStatus.PENDING_REVIEW }
                        val pendingApps = uiState.adminApps.count { it.approvalStatus == AppApprovalStatus.PENDING_REVIEW }
                        val openReports = uiState.adminReports.count { it.status == ReportStatus.OPEN }
                        val totalDownloads = uiState.adminApps.sumOf { it.downloadCountNumeric }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminKpiTile("Users", uiState.adminUsers.size.toString(), Modifier.weight(1f))
                                AdminKpiTile("Apps", uiState.adminApps.size.toString(), Modifier.weight(1f))
                                AdminKpiTile("Downloads", totalDownloads.toString(), Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminKpiTile("Pending Devs", pendingDevs.toString(), Modifier.weight(1f))
                                AdminKpiTile("Pending Apps", pendingApps.toString(), Modifier.weight(1f))
                                AdminKpiTile("Open Reports", openReports.toString(), Modifier.weight(1f))
                            }
                        }

                        item {
                            Button(
                                onClick = onSeedCatalog,
                                enabled = !uiState.isBusyAction,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("admin_seed_catalog_button")
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Seed Initial Marketplace Catalog to Firestore")
                            }
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Platform & Security Settings", style = MaterialTheme.typography.titleMedium)
                                    AdminToggleRow(
                                        label = "Require APK SHA-256 Checksum",
                                        checked = settingsDraft.requireApkChecksum,
                                        onCheckedChange = { settingsDraft = settingsDraft.copy(requireApkChecksum = it) }
                                    )
                                    AdminToggleRow(
                                        label = "Allow Developer Registrations",
                                        checked = settingsDraft.allowDeveloperRegistrations,
                                        onCheckedChange = { settingsDraft = settingsDraft.copy(allowDeveloperRegistrations = it) }
                                    )
                                    AdminToggleRow(
                                        label = "Monetization Enabled",
                                        checked = settingsDraft.monetizationEnabled,
                                        onCheckedChange = { settingsDraft = settingsDraft.copy(monetizationEnabled = it) }
                                    )
                                    AdminToggleRow(
                                        label = "Maintenance Mode",
                                        checked = settingsDraft.maintenanceMode,
                                        onCheckedChange = { settingsDraft = settingsDraft.copy(maintenanceMode = it) }
                                    )
                                    OutlinedTextField(
                                        value = settingsDraft.featuredBannerTitle,
                                        onValueChange = { settingsDraft = settingsDraft.copy(featuredBannerTitle = it) },
                                        label = { Text("Featured Banner Title") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = { onSaveSettings(settingsDraft) },
                                        enabled = !uiState.isBusyAction,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Save Platform Settings")
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val devsToReview = uiState.adminDevelopers.filter {
                            it.approvalStatus == AppApprovalStatus.PENDING_REVIEW || !it.accountActive
                        }
                        item {
                            Text("Developer Applications (${devsToReview.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        if (devsToReview.isEmpty()) {
                            item {
                                Text(
                                    "No pending developer applications.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(devsToReview, key = { "revdev_${it.uid}" }) { dev ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(dev.developerName, style = MaterialTheme.typography.titleSmall)
                                        Text("${dev.fullName} • ${dev.email} • ${dev.contactInfo}", style = MaterialTheme.typography.bodySmall)
                                        Text("Status: ${dev.approvalStatus.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onApproveDeveloper(dev) },
                                                enabled = !uiState.isBusyAction,
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Approve") }
                                            OutlinedButton(
                                                onClick = { rejectDevTarget = dev },
                                                enabled = !uiState.isBusyAction,
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }

                        val appsToReview = uiState.adminApps.filter {
                            it.approvalStatus == AppApprovalStatus.PENDING_REVIEW || !it.isPublished
                        }
                        item {
                            Text("App Review Queue (${appsToReview.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        if (appsToReview.isEmpty()) {
                            item {
                                Text(
                                    "No apps waiting in review queue.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(appsToReview, key = { "revapp_${it.id}" }) { app ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            AppIconBadge(
                                                glyph = app.iconGlyph,
                                                accentColorHex = app.accentColorHex,
                                                iconUrl = app.iconUrl,
                                                contentDescription = app.name,
                                                size = 44.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(app.name, style = MaterialTheme.typography.titleSmall)
                                                Text("${app.packageName} • v${app.currentVersionName}", style = MaterialTheme.typography.bodySmall)
                                                Text(
                                                    "SHA-256: ${app.latestSha256?.take(16) ?: "Not attached"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onApproveAndPublishApp(app) },
                                                enabled = !uiState.isBusyAction,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve & Publish")
                                            }
                                            OutlinedButton(
                                                onClick = { rejectAppTarget = app },
                                                enabled = !uiState.isBusyAction,
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Categories (${uiState.adminCategories.size})", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(
                                    onClick = {
                                        editingCategory = null
                                        showCategoryEditor = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Category")
                                }
                            }
                        }
                        items(uiState.adminCategories, key = { "cat_${it.id}" }) { cat ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${cat.titleEn} (${cat.id})", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${cat.appType?.name ?: "ALL"} • Active: ${cat.active} • Order: ${cat.sortOrder}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingCategory = cat
                                        showCategoryEditor = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Category")
                                    }
                                }
                            }
                        }

                        item {
                            Text("All Marketplace Apps (${uiState.adminApps.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(uiState.adminApps, key = { "admapps_${it.id}" }) { app ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAppDetail(app.id) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(app.name, style = MaterialTheme.typography.titleSmall)
                                            Text("${app.developerName} • ${app.approvalStatus.name}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Switch(
                                            checked = app.isPublished,
                                            onCheckedChange = { onSetAppPublished(app, it) }
                                        )
                                        IconButton(onClick = { deleteAppTarget = app }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete App", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = app.isFeatured,
                                            onClick = { onToggleCuration(app, !app.isFeatured, app.isTrending, app.isEditorsChoice) },
                                            label = { Text("Featured") },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                                        )
                                        FilterChip(
                                            selected = app.isTrending,
                                            onClick = { onToggleCuration(app, app.isFeatured, !app.isTrending, app.isEditorsChoice) },
                                            label = { Text("Trending") },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                                        )
                                        FilterChip(
                                            selected = app.isEditorsChoice,
                                            onClick = { onToggleCuration(app, app.isFeatured, app.isTrending, !app.isEditorsChoice) },
                                            label = { Text("Editor") },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        item {
                            Text("Users & Roles (${uiState.adminUsers.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(uiState.adminUsers, key = { "usr_${it.uid}" }) { u ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${u.displayName} (${u.role.key.uppercase()})", style = MaterialTheme.typography.titleSmall)
                                        Text(u.email, style = MaterialTheme.typography.bodySmall)
                                        if (u.isSuspended) {
                                            Text("SUSPENDED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    IconButton(onClick = { notifyUserTarget = u }) {
                                        Icon(Icons.Rounded.NotificationsActive, contentDescription = "Send Notification")
                                    }
                                    IconButton(onClick = { editUserTarget = u }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Manage Role")
                                    }
                                }
                            }
                        }

                        item {
                            Text("App Reports (${uiState.adminReports.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(uiState.adminReports, key = { "rep_${it.id}" }) { rep ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("${rep.appName} • ${rep.status.key}", style = MaterialTheme.typography.titleSmall)
                                    Text(rep.reason, style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(ReportStatus.IN_REVIEW, ReportStatus.RESOLVED, ReportStatus.DISMISSED).forEach { st ->
                                            FilterChip(
                                                selected = rep.status == st,
                                                onClick = { onUpdateReportStatus(rep.id, st) },
                                                label = { Text(st.key) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text("Immutable Security Audit Logs", style = MaterialTheme.typography.titleMedium)
                        }
                        items(uiState.auditLogs.take(25), key = { "log_${it.id}" }) { log ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${log.action} • ${log.targetCollection}/${log.targetId}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "${log.details} (${log.createdAtLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }
        }
    }

    rejectDevTarget?.let { dev ->
        AdminReasonDialog(
            title = "Reject Developer",
            subtitle = "Provide rejection feedback for ${dev.developerName}.",
            confirmLabel = "Reject Developer",
            onDismiss = { rejectDevTarget = null },
            onConfirm = { reason ->
                onRejectDeveloper(dev, reason)
                rejectDevTarget = null
            }
        )
    }

    rejectAppTarget?.let { app ->
        AdminReasonDialog(
            title = "Reject Application",
            subtitle = "Provide rejection details for ${app.name}.",
            confirmLabel = "Reject App",
            onDismiss = { rejectAppTarget = null },
            onConfirm = { reason ->
                onRejectApp(app, reason)
                rejectAppTarget = null
            }
        )
    }

    deleteAppTarget?.let { app ->
        AlertDialog(
            onDismissRequest = { deleteAppTarget = null },
            title = { Text("Delete ${app.name}?") },
            text = { Text("This removes the app document from Firestore catalog.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteApp(app)
                        deleteAppTarget = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteAppTarget = null }) { Text("Cancel") }
            }
        )
    }

    editUserTarget?.let { target ->
        AdminUserRoleDialog(
            user = target,
            onDismiss = { editUserTarget = null },
            onSave = { role, suspended ->
                onUpdateUserRole(target, role, suspended)
                editUserTarget = null
            }
        )
    }

    notifyUserTarget?.let { target ->
        AdminSendNotificationDialog(
            targetUser = target,
            onDismiss = { notifyUserTarget = null },
            onSend = { uid, title, body ->
                onSendNotification(uid, title, body)
                notifyUserTarget = null
            }
        )
    }

    if (showCategoryEditor) {
        AdminCategoryEditorDialog(
            existing = editingCategory,
            onDismiss = { showCategoryEditor = false },
            onSave = { id, en, bn, hi, type, active, order ->
                onUpsertCategory(id, en, bn, hi, type, active, order)
                showCategoryEditor = false
            }
        )
    }
}

@Composable
private fun AdminKpiTile(label: String, value: String, modifier: Modifier = Modifier) {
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
private fun AdminToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
