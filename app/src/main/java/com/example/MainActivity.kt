package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.playhub.data.apk.ApkValidatorAndTransferManager
import com.example.playhub.data.auth.authStateFlow
import com.example.playhub.data.auth.signOutWithCleanup
import com.example.playhub.data.remote.FirestoreAdminRepository
import com.example.playhub.data.remote.FirestoreDeveloperRepository
import com.example.playhub.data.remote.FirestoreMarketplaceRepository
import com.example.playhub.data.remote.ImageKitUploadRepository
import com.example.playhub.data.remote.RealtimePresenceRepository
import com.example.playhub.data.repository.Phase1PreviewCatalogRepository
import com.example.playhub.domain.localization.AppLanguage
import com.example.playhub.domain.model.AppType
import com.example.playhub.ui.components.PlayHubTopHeader
import com.example.playhub.ui.screens.AdminConsoleScreen
import com.example.playhub.ui.screens.AppDetailScreen
import com.example.playhub.ui.screens.CatalogTabScreen
import com.example.playhub.ui.screens.DeveloperConsoleScreen
import com.example.playhub.ui.screens.HomeScreen
import com.example.playhub.ui.screens.PlayHubAuthScreen
import com.example.playhub.ui.screens.ProfileScreen
import com.example.playhub.ui.screens.SearchScreen
import com.example.playhub.ui.state.PlayHubViewModel
import com.example.ui.theme.PlayHubTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File

private object PlayHubRoutes {
    const val HOME = "home"
    const val GAMES = "games"
    const val APPS = "apps"
    const val SEARCH = "search"
    const val PROFILE = "profile"
    const val APP_DETAIL = "app_detail/{appId}"
    const val DEVELOPER_CONSOLE = "developer_console"
    const val ADMIN_CONSOLE = "admin_console"

    fun appDetail(appId: String) = "app_detail/$appId"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlayHubTheme {
                PlayHubRoot()
            }
        }
    }
}

@Composable
fun PlayHubRoot(
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var selectedLanguage by remember { mutableStateOf(AppLanguage.ENGLISH) }
    val user = currentUser

    if (user == null) {
        PlayHubAuthScreen(
            selectedLanguage = selectedLanguage,
            onLanguageSelected = { selectedLanguage = it },
            onAuthSuccess = {}
        )
    } else {
        key(user.uid) {
            AuthenticatedPlayHubApp(
                user = user,
                initialLanguage = selectedLanguage
            )
        }
    }
}

@Composable
private fun AuthenticatedPlayHubApp(
    user: FirebaseUser,
    initialLanguage: AppLanguage
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PlayHubViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val firestoreRepo = FirestoreMarketplaceRepository(db)
                val devRepo = FirestoreDeveloperRepository(db)
                val adminRepo = FirestoreAdminRepository(db)
                val rtdbRepo = RealtimePresenceRepository()
                val imageKitRepo = ImageKitUploadRepository()
                val apkManager = ApkValidatorAndTransferManager()
                PlayHubViewModel(
                    previewRepository = Phase1PreviewCatalogRepository(),
                    firestoreRepository = firestoreRepo,
                    developerRepository = devRepo,
                    adminRepository = adminRepo,
                    rtdbRepository = rtdbRepo,
                    imageKitRepository = imageKitRepo,
                    apkTransferManager = apkManager,
                    appContext = app.applicationContext,
                    currentUser = user,
                    initialLanguage = initialLanguage
                )
            }
        }
    )

    PlayHubApp(
        viewModel = viewModel,
        onSignOut = {
            signOutWithCleanup(
                credentialManager = credentialManager,
                scope = scope
            )
        }
    )
}

@Composable
fun PlayHubApp(
    viewModel: PlayHubViewModel = viewModel(),
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val apkInstallerHelper = remember { ApkValidatorAndTransferManager() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = uiState.strings
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PlayHubRoutes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusBannerMessage) {
        val message = uiState.statusBannerMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    val navTabs = listOf(
        NavTabItem(
            route = PlayHubRoutes.HOME,
            label = strings.navHome,
            selectedIcon = Icons.Rounded.Home,
            unselectedIcon = Icons.Outlined.Home,
            testTag = "nav_home"
        ),
        NavTabItem(
            route = PlayHubRoutes.GAMES,
            label = strings.navGames,
            selectedIcon = Icons.Rounded.SportsEsports,
            unselectedIcon = Icons.Outlined.SportsEsports,
            testTag = "nav_games"
        ),
        NavTabItem(
            route = PlayHubRoutes.APPS,
            label = strings.navApps,
            selectedIcon = Icons.Rounded.Apps,
            unselectedIcon = Icons.Outlined.Apps,
            testTag = "nav_apps"
        ),
        NavTabItem(
            route = PlayHubRoutes.SEARCH,
            label = strings.navSearch,
            selectedIcon = Icons.Rounded.Search,
            unselectedIcon = Icons.Outlined.Search,
            testTag = "nav_search"
        ),
        NavTabItem(
            route = PlayHubRoutes.PROFILE,
            label = strings.navProfile,
            selectedIcon = Icons.Rounded.Person,
            unselectedIcon = Icons.Outlined.Person,
            testTag = "nav_profile"
        )
    )

    val isTopLevelRoute = currentRoute in navTabs.map { it.route }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(PlayHubRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val cycleLanguage: () -> Unit = {
        val all = AppLanguage.entries
        val next = all[(all.indexOf(uiState.language) + 1) % all.size]
        viewModel.setLanguage(next)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && isTopLevelRoute) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.background,
                            tonalElevation = 0.dp
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevelRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 960.dp)
                    ) {
                        if (isTopLevelRoute) {
                            PlayHubTopHeader(
                                strings = strings,
                                currentLanguage = uiState.language,
                                unreadNotifications = uiState.unreadNotificationCount,
                                onLanguageCycle = cycleLanguage,
                                onNotificationsClick = { showNotificationsDialog = true },
                                modifier = Modifier.statusBarsPadding()
                            )
                        }

                        NavHost(
                            navController = navController,
                            startDestination = PlayHubRoutes.HOME,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(PlayHubRoutes.HOME) {
                                HomeScreen(
                                    uiState = uiState,
                                    onOpenSearch = { navigateToTab(PlayHubRoutes.SEARCH) },
                                    onOpenGames = { navigateToTab(PlayHubRoutes.GAMES) },
                                    onOpenApps = { navigateToTab(PlayHubRoutes.APPS) },
                                    onAppClick = { appId ->
                                        navController.navigate(PlayHubRoutes.appDetail(appId))
                                    }
                                )
                            }

                            composable(PlayHubRoutes.GAMES) {
                                CatalogTabScreen(
                                    appType = AppType.GAME,
                                    uiState = uiState,
                                    onSelectCategory = viewModel::selectGamesCategory,
                                    onSelectSort = viewModel::setGamesSortOrder,
                                    onAppClick = { appId ->
                                        navController.navigate(PlayHubRoutes.appDetail(appId))
                                    }
                                )
                            }

                            composable(PlayHubRoutes.APPS) {
                                CatalogTabScreen(
                                    appType = AppType.APP,
                                    uiState = uiState,
                                    onSelectCategory = viewModel::selectAppsCategory,
                                    onSelectSort = viewModel::setAppsSortOrder,
                                    onAppClick = { appId ->
                                        navController.navigate(PlayHubRoutes.appDetail(appId))
                                    }
                                )
                            }

                            composable(PlayHubRoutes.SEARCH) {
                                SearchScreen(
                                    uiState = uiState,
                                    onQueryChange = viewModel::updateSearchQuery,
                                    onSelectCategory = viewModel::selectSearchCategory,
                                    onSelectSort = viewModel::setSearchSortOrder,
                                    onAppClick = { appId ->
                                        navController.navigate(PlayHubRoutes.appDetail(appId))
                                    }
                                )
                            }

                            composable(PlayHubRoutes.PROFILE) {
                                ProfileScreen(
                                    uiState = uiState,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onAppClick = { appId ->
                                        navController.navigate(PlayHubRoutes.appDetail(appId))
                                    },
                                    onSignOutClick = onSignOut,
                                    onSeedCatalogClick = viewModel::seedCatalogAsAdmin,
                                    onAuthInfoClick = {
                                        viewModel.showStatusMessage(strings.authNotConfiguredSubtitle)
                                    },
                                    onOpenDeveloperConsole = {
                                        navController.navigate(PlayHubRoutes.DEVELOPER_CONSOLE)
                                    },
                                    onOpenAdminConsole = {
                                        navController.navigate(PlayHubRoutes.ADMIN_CONSOLE)
                                    },
                                    onNotificationClick = { notifId, appId ->
                                        viewModel.markNotificationRead(notifId)
                                        if (!appId.isNullOrBlank()) {
                                            navController.navigate(PlayHubRoutes.appDetail(appId))
                                        }
                                    }
                                )
                            }

                            composable(PlayHubRoutes.DEVELOPER_CONSOLE) {
                                DeveloperConsoleScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onSaveDeveloperProfile = viewModel::registerOrUpdateDeveloper,
                                    onSaveApp = { input -> viewModel.saveDeveloperApp(input) },
                                    onInspectApkUri = { uri -> viewModel.inspectLocalApkUri(context, uri) },
                                    onSubmitApkRelease = { targetApp, uri, notes, verName, verCode, sha ->
                                        viewModel.uploadAndSubmitApkRelease(context, targetApp, uri, notes, verName, verCode, sha)
                                    },
                                    onUploadImage = { uri, folder, prefix, onUrl ->
                                        viewModel.uploadImageToImageKit(context, uri, folder, prefix, onUrl)
                                    }
                                )
                            }

                            composable(PlayHubRoutes.ADMIN_CONSOLE) {
                                AdminConsoleScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onStartAdminSync = viewModel::startAdminStreamsIfAuthorized,
                                    onSeedCatalog = viewModel::seedCatalogAsAdmin,
                                    onApproveDeveloper = viewModel::adminApproveDeveloper,
                                    onRejectDeveloper = viewModel::adminRejectDeveloper,
                                    onApproveAndPublishApp = viewModel::adminApproveAndPublishApp,
                                    onRejectApp = viewModel::adminRejectApp,
                                    onSetAppPublished = viewModel::adminSetAppPublished,
                                    onToggleCuration = viewModel::adminToggleCuration,
                                    onDeleteApp = viewModel::adminDeleteApp,
                                    onUpdateUserRole = viewModel::adminUpdateUserRole,
                                    onUpsertCategory = viewModel::adminUpsertCategory,
                                    onUpdateReportStatus = viewModel::adminUpdateReportStatus,
                                    onSendNotification = viewModel::adminSendNotification,
                                    onSaveSettings = viewModel::adminSavePlatformSettings,
                                    onOpenAppDetail = { appId ->
                                        navController.navigate(PlayHubRoutes.appDetail(appId))
                                    }
                                )
                            }

                            composable(
                                route = PlayHubRoutes.APP_DETAIL,
                                arguments = listOf(navArgument("appId") { type = NavType.StringType })
                            ) { entry ->
                                val appId = entry.arguments?.getString("appId").orEmpty()
                                val app = uiState.findAppById(appId)
                                if (app != null) {
                                    AppDetailScreen(
                                        app = app,
                                        uiState = uiState,
                                        onBack = { navController.popBackStack() },
                                        onToggleWishlist = { viewModel.toggleWishlist(app.id) },
                                        onDeveloperClick = { devName ->
                                            viewModel.updateSearchQuery(devName)
                                            navController.popBackStack()
                                            navigateToTab(PlayHubRoutes.SEARCH)
                                        },
                                        onSimilarAppClick = { simId ->
                                            navController.navigate(PlayHubRoutes.appDetail(simId))
                                        },
                                        onObserveReviews = viewModel::observeAppDetails,
                                        onSubmitReview = { rating, comment ->
                                            viewModel.submitReview(app.id, rating, comment)
                                        },
                                        onReportSubmitted = { reason ->
                                            viewModel.submitReport(app.id, app.name, reason)
                                        },
                                        onDownloadApk = { target ->
                                            viewModel.downloadAndVerifyAppApk(context, target)
                                        },
                                        onLaunchInstaller = { apkPath ->
                                            runCatching {
                                                val intent = apkInstallerHelper.buildOpenApkIntent(context, File(apkPath))
                                                context.startActivity(intent)
                                            }.onFailure { err ->
                                                viewModel.showStatusMessage(err.localizedMessage ?: "Unable to launch package installer")
                                            }
                                        },
                                        onClearReadyApk = viewModel::clearReadyApkPath
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text(strings.notificationsTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uiState.notifications.forEach { notif ->
                        val title = when (uiState.language) {
                            AppLanguage.ENGLISH -> notif.titleEn
                            AppLanguage.BENGALI -> notif.titleBn
                            AppLanguage.HINDI -> notif.titleHi
                        }
                        val body = when (uiState.language) {
                            AppLanguage.ENGLISH -> notif.bodyEn
                            AppLanguage.BENGALI -> notif.bodyBn
                            AppLanguage.HINDI -> notif.bodyHi
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) {
                    Text(strings.closeLabel)
                }
            }
        )
    }
}
