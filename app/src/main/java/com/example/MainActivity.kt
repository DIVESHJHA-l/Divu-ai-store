package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil.Coil
import coil.ImageLoader
import com.example.data.firebase.AuthManager
import com.example.data.firebase.FirestoreMediaFetcher
import com.example.data.firebase.MarketplaceRepository
import com.example.data.firebase.StorageRepository
import com.example.data.local.ApkWorldDatabase
import com.example.data.local.PreferencesManager
import com.example.model.AppCategory
import com.example.model.ApplicationListing
import com.example.model.MarketplaceConstants
import com.example.model.UiState
import com.example.model.UpdateApprovalStatus
import com.example.ui.components.UnknownSourcesDialog
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.ui.screens.admin.AdminReviewScreen
import com.example.ui.screens.admin.AdminUpdateReviewScreen
import com.example.ui.screens.auth.LoginScreen
import com.example.ui.screens.catalog.CategoriesScreen
import com.example.ui.screens.catalog.HomeScreen
import com.example.ui.screens.catalog.SearchScreen
import com.example.ui.screens.catalog.UploaderProfileScreen
import com.example.ui.screens.details.AppDetailsScreen
import com.example.ui.screens.details.RatingsAndReviewsScreen
import com.example.ui.screens.details.ReportApplicationScreen
import com.example.ui.screens.details.ScreenshotViewerScreen
import com.example.ui.screens.downloads.DownloadHistoryScreen
import com.example.ui.screens.downloads.DownloadManagerScreen
import com.example.ui.screens.intro.OnboardingScreen
import com.example.ui.screens.intro.SplashScreen
import com.example.ui.screens.profile.AboutApkWorldScreen
import com.example.ui.screens.profile.EditProfileScreen
import com.example.ui.screens.profile.NotificationsScreen
import com.example.ui.screens.profile.SettingsScreen
import com.example.ui.screens.profile.UserProfileScreen
import com.example.ui.screens.upload.ApkUpdateScreen
import com.example.ui.screens.upload.ApkUploadScreen
import com.example.ui.screens.upload.MyUploadsScreen
import com.example.ui.screens.upload.UploadPreviewScreen
import com.example.ui.screens.upload.UploadProgressScreen
import com.example.ui.theme.ApkWorldTheme
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.util.ApkInstaller
import com.example.util.NotificationHelper
import com.example.viewmodel.AdminApkInspectState
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.MarketplaceEvent
import com.example.viewmodel.MarketplaceViewModel
import com.example.viewmodel.UpdateApkDraft
import com.example.viewmodel.UploadDraft
import com.example.viewmodel.UploadProgressState
import com.example.viewmodel.UserSessionViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.launch

private const val APP_CHECK_TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrBlank()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            }
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                }
            }
        }
    } catch (e: Exception) {
        Log.e(APP_CHECK_TAG, "Failed to initialize Firebase App Check", e)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)
        Coil.setImageLoader {
            ImageLoader.Builder(applicationContext)
                .components {
                    add(FirestoreMediaFetcher.Factory(applicationContext))
                }
                .crossfade(true)
                .build()
        }
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)

        setContent {
            ApkWorldAppRoot()
        }
    }
}

private data class TopLevelNavItem(
    val route: AppRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelNavItem(AppRoute.Home, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelNavItem(AppRoute.Categories, "Categories", Icons.Filled.Category, Icons.Outlined.Category, "nav_categories"),
    TopLevelNavItem(AppRoute.Upload, "Upload", Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload, "nav_upload"),
    TopLevelNavItem(AppRoute.DownloadManager, "Downloads", Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
    TopLevelNavItem(AppRoute.Profile, "Profile", Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, "nav_profile")
)

@Composable
fun ApkWorldAppRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val authManager = remember { AuthManager() }
    val repository = remember { MarketplaceRepository(appContext) }
    val storageRepository = remember { StorageRepository(appContext) }
    val database = remember { ApkWorldDatabase.getInstance(appContext) }
    val downloadDao = remember { database.downloadDao() }
    val preferencesManager = remember { PreferencesManager(appContext) }

    val marketplaceVm: MarketplaceViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                MarketplaceViewModel(
                    repository = repository,
                    storageRepository = storageRepository,
                    downloadDao = downloadDao,
                    preferencesManager = preferencesManager,
                    authManager = authManager
                )
            }
        }
    )

    val currentUser by authManager.observeAuthState()
        .collectAsStateWithLifecycle(initialValue = authManager.currentUser)

    LaunchedEffect(Unit) {
        authManager.attemptAutoSignIn(context = context, scope = scope)
    }

    val user = currentUser
    val activeUid = user?.uid
    val isSignedIn = user != null

    val sessionVm: UserSessionViewModel? = if (user != null) {
        key(user.uid) {
            viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        UserSessionViewModel(
                            firebaseUser = user,
                            repository = repository,
                            storageRepository = storageRepository
                        )
                    }
                }
            )
        }
    } else null

    val adminVm: AdminViewModel? = if (user != null) {
        key(user.uid) {
            viewModel(
                key = "admin_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        AdminViewModel(
                            repository = repository,
                            storageRepository = storageRepository
                        )
                    }
                }
            )
        }
    } else null

    val themeMode by marketplaceVm.themeMode.collectAsStateWithLifecycle()
    val onboardingCompleted by marketplaceVm.onboardingCompleted.collectAsStateWithLifecycle()
    val demoModeEnabled by marketplaceVm.demoModeEnabled.collectAsStateWithLifecycle()
    val notificationsEnabled by marketplaceVm.notificationsEnabled.collectAsStateWithLifecycle()
    val categoriesState by marketplaceVm.categoriesState.collectAsStateWithLifecycle()
    val approvedAppsState by marketplaceVm.approvedAppsState.collectAsStateWithLifecycle()
    val downloads by marketplaceVm.downloads.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showUnknownSourcesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(marketplaceVm) {
        marketplaceVm.events.collect { event ->
            when (event) {
                is MarketplaceEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                MarketplaceEvent.RequestUnknownSourcesPermission -> showUnknownSourcesDialog = true
            }
        }
    }

    LaunchedEffect(sessionVm) {
        sessionVm?.messages?.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(adminVm) {
        adminVm?.messages?.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val userProfileState = sessionVm?.profileState?.collectAsStateWithLifecycle()?.value
    val userProfile = (userProfileState as? UiState.Success)?.data
    val isAdmin = sessionVm?.isAdmin?.collectAsStateWithLifecycle()?.value ?: false
    val myUploadsState = sessionVm?.myUploadsState?.collectAsStateWithLifecycle()?.value ?: UiState.Success(emptyList())
    val myUpdateRequestsState = sessionVm?.myUpdateRequestsState?.collectAsStateWithLifecycle()?.value ?: UiState.Success(emptyList())
    val notificationsState = sessionVm?.notificationsState?.collectAsStateWithLifecycle()?.value ?: UiState.Success(emptyList())
    val cloudDownloadsState = sessionVm?.cloudDownloadsState?.collectAsStateWithLifecycle()?.value ?: UiState.Success(emptyList())
    val notificationsList = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadNotificationsCount = notificationsList.count { !it.read }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isTopLevelRoute = TopLevelDestinations.any { item ->
        currentDestination?.hasRoute(item.route::class) == true
    }

    fun navigateTopLevel(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ApkWorldTheme(themeMode = themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                val navHostContent: @Composable (Modifier) -> Unit = { containerModifier ->
                    val approvedApps = (approvedAppsState as? UiState.Success)?.data ?: emptyList()
                    val categories: List<AppCategory> =
                        (categoriesState as? UiState.Success)?.data ?: MarketplaceConstants.DEFAULT_CATEGORIES

                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.Splash,
                        modifier = containerModifier
                    ) {
                        // 1. Splash Screen
                        composable<AppRoute.Splash> {
                            SplashScreen(
                                onboardingCompleted = onboardingCompleted,
                                onFinished = { goToOnboarding ->
                                    val dest = if (goToOnboarding) AppRoute.Onboarding else AppRoute.Home
                                    navController.navigate(dest) {
                                        popUpTo<AppRoute.Splash> { inclusive = true }
                                    }
                                }
                            )
                        }

                        // 2. Onboarding Screen
                        composable<AppRoute.Onboarding> {
                            OnboardingScreen(
                                onContinueAsGuest = {
                                    marketplaceVm.completeOnboarding()
                                    navController.navigate(AppRoute.Home) {
                                        popUpTo<AppRoute.Onboarding> { inclusive = true }
                                    }
                                },
                                onSignInClick = {
                                    marketplaceVm.completeOnboarding()
                                    navController.navigate(AppRoute.Login)
                                }
                            )
                        }

                        // 3. Google Sign-In & Cloud Profile @username Screen
                        composable<AppRoute.Login> {
                            val authUiState by marketplaceVm.authState.collectAsStateWithLifecycle()
                            val profileSyncError = (userProfileState as? UiState.Error)?.message

                            LoginScreen(
                                isSignedIn = isSignedIn,
                                userProfile = userProfile,
                                profileSyncError = profileSyncError,
                                uiState = authUiState,
                                onFullNameChange = marketplaceVm::setFullNameInput,
                                onUsernameChange = marketplaceVm::setUsernameInput,
                                onGoogleSignInClick = {
                                    marketplaceVm.startGoogleSignIn(context) { completed ->
                                        if (completed) {
                                            if (!navController.popBackStack()) {
                                                navController.navigate(AppRoute.Home) {
                                                    popUpTo<AppRoute.Login> { inclusive = true }
                                                }
                                            }
                                        }
                                    }
                                },
                                onRetryProfileSync = { sessionVm?.retryProfileSync() },
                                onSaveProfileSetup = {
                                    marketplaceVm.saveInitialProfileSetup(
                                        currentUsernameLower = userProfile?.usernameLower ?: ""
                                    ) {
                                        if (!navController.popBackStack()) {
                                            navController.navigate(AppRoute.Home) {
                                                popUpTo<AppRoute.Login> { inclusive = true }
                                            }
                                        }
                                    }
                                },
                                onContinueBrowsing = {
                                    navController.navigate(AppRoute.Home) {
                                        popUpTo<AppRoute.Login> { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 6. Home Screen
                        composable<AppRoute.Home> {
                            HomeScreen(
                                appsState = approvedAppsState,
                                categoriesState = categoriesState,
                                demoModeEnabled = demoModeEnabled,
                                unreadNotificationsCount = unreadNotificationsCount,
                                onToggleDemoMode = { marketplaceVm.setDemoMode(it) },
                                onSearchClick = {
                                    marketplaceVm.setCategoryFilter(null)
                                    navController.navigate(AppRoute.Search())
                                },
                                onCategoryClick = { categoryName ->
                                    navController.navigate(AppRoute.Search(initialCategory = categoryName))
                                },
                                onSeeAllCategories = { navigateTopLevel(AppRoute.Categories) },
                                onAppClick = { appId -> navController.navigate(AppRoute.AppDetails(appId)) },
                                onNotificationsClick = { navController.navigate(AppRoute.Notifications) },
                                onUploadClick = { navigateTopLevel(AppRoute.Upload) }
                            )
                        }

                        // 7. Categories Screen
                        composable<AppRoute.Categories> {
                            CategoriesScreen(
                                categoriesState = categoriesState,
                                appsState = approvedAppsState,
                                onCategorySelected = { categoryName ->
                                    navController.navigate(AppRoute.Search(initialCategory = categoryName))
                                }
                            )
                        }

                        // 8. Search Screen (Apps & @username Creator Search)
                        composable<AppRoute.Search> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.Search>()
                            val query by marketplaceVm.searchQuery.collectAsStateWithLifecycle()
                            val selectedCategory by marketplaceVm.selectedCategory.collectAsStateWithLifecycle()
                            val sortOption by marketplaceVm.sortOption.collectAsStateWithLifecycle()
                            val minRating by marketplaceVm.minRatingFilter.collectAsStateWithLifecycle()
                            val creatorResults by marketplaceVm.filteredCreatorResults.collectAsStateWithLifecycle()
                            val results by marketplaceVm.filteredSearchResults.collectAsStateWithLifecycle()

                            SearchScreen(
                                initialCategory = args.initialCategory,
                                query = query,
                                selectedCategory = selectedCategory,
                                sortOption = sortOption,
                                minRatingFilter = minRating,
                                categories = categories,
                                creatorResults = creatorResults,
                                results = results,
                                onQueryChange = marketplaceVm::setSearchQuery,
                                onCategoryChange = marketplaceVm::setCategoryFilter,
                                onSortChange = marketplaceVm::setSortOption,
                                onMinRatingChange = marketplaceVm::setMinRatingFilter,
                                onCreatorClick = { creator ->
                                    navController.navigate(
                                        AppRoute.UploaderProfile(
                                            userId = creator.userId,
                                            username = creator.username
                                        )
                                    )
                                },
                                onAppClick = { appId -> navController.navigate(AppRoute.AppDetails(appId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 8B. Uploader / Creator Public Profile & Uploaded APKs
                        composable<AppRoute.UploaderProfile> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.UploaderProfile>()
                            val creator by remember(args.userId, args.username) {
                                marketplaceVm.observeCreator(args.userId, args.username)
                            }.collectAsStateWithLifecycle(initialValue = null)
                            val uploaderApps by remember(args.userId, args.username) {
                                marketplaceVm.observeAppsForUploader(args.userId, args.username)
                            }.collectAsStateWithLifecycle(initialValue = emptyList())

                            UploaderProfileScreen(
                                creator = creator,
                                fallbackName = "",
                                fallbackUsername = args.username,
                                apps = uploaderApps,
                                onAppClick = { appId -> navController.navigate(AppRoute.AppDetails(appId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 9. Application Details Screen
                        composable<AppRoute.AppDetails> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.AppDetails>()
                            val app by remember(args.appId) {
                                marketplaceVm.observeAppDetails(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = approvedApps.firstOrNull { it.id == args.appId })
                            val reviewsState by remember(args.appId) {
                                marketplaceVm.observeReviews(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

                            val downloadEntity = downloads.firstOrNull {
                                it.appId == args.appId && (app == null || it.versionCode == app!!.versionCode)
                            }
                            val isSaved = userProfile?.savedAppIds?.contains(args.appId) == true

                            AppDetailsScreen(
                                app = app,
                                downloadEntity = downloadEntity,
                                reviewsState = reviewsState,
                                isSaved = isSaved,
                                isSignedIn = isSignedIn,
                                onToggleSave = {
                                    sessionVm?.toggleSavedApp(
                                        appId = args.appId,
                                        currentSaved = userProfile?.savedAppIds ?: emptyList()
                                    )
                                },
                                onDownloadClick = {
                                    app?.let { marketplaceVm.startDownload(context, it) }
                                },
                                onInstallClick = { entity ->
                                    marketplaceVm.installDownloadedApk(context, entity)
                                },
                                onCancelDownload = { dlId ->
                                    marketplaceVm.cancelDownload(dlId)
                                },
                                onScreenshotClick = { idx ->
                                    navController.navigate(AppRoute.ScreenshotViewer(args.appId, idx))
                                },
                                onOpenReviews = {
                                    navController.navigate(AppRoute.Reviews(args.appId))
                                },
                                onReportClick = {
                                    navController.navigate(AppRoute.ReportApp(args.appId))
                                },
                                onUploaderClick = { uid, uname ->
                                    navController.navigate(AppRoute.UploaderProfile(uid, uname))
                                },
                                onRequireSignIn = { navController.navigate(AppRoute.Login) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 10. Screenshot Viewer Screen
                        composable<AppRoute.ScreenshotViewer> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.ScreenshotViewer>()
                            val app by remember(args.appId) {
                                marketplaceVm.observeAppDetails(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = approvedApps.firstOrNull { it.id == args.appId })

                            ScreenshotViewerScreen(
                                screenshotUrls = app?.screenshotUrls ?: emptyList(),
                                initialIndex = args.initialIndex,
                                onClose = { navController.popBackStack() }
                            )
                        }

                        // 11. APK Upload Screen
                        composable<AppRoute.Upload> {
                            val draft by (sessionVm?.uploadDraft ?: remember {
                                kotlinx.coroutines.flow.MutableStateFlow(UploadDraft())
                            }).collectAsStateWithLifecycle()

                            ApkUploadScreen(
                                isSignedIn = isSignedIn,
                                profile = userProfile,
                                categories = categories,
                                draft = draft,
                                onUpdateDraft = { transform -> sessionVm?.updateDraft(transform) },
                                onPickApkUri = { uri -> sessionVm?.inspectPickedApk(context, uri) },
                                onPickIconUri = { uri -> sessionVm?.pickIconUri(context, uri) },
                                onPickScreenshotUris = { uris -> sessionVm?.pickScreenshotUris(context, uris) },
                                onPreviewClick = { navController.navigate(AppRoute.UploadPreview) },
                                onMyUploadsClick = { navController.navigate(AppRoute.MyUploads) },
                                onSignInClick = { navController.navigate(AppRoute.Login) },
                                onCompleteProfileClick = { navController.navigate(AppRoute.EditProfile) }
                            )
                        }

                        // 12. Upload Preview Screen
                        composable<AppRoute.UploadPreview> {
                            val draft by (sessionVm?.uploadDraft ?: remember {
                                kotlinx.coroutines.flow.MutableStateFlow(UploadDraft())
                            }).collectAsStateWithLifecycle()

                            UploadPreviewScreen(
                                draft = draft,
                                onSubmitForReview = {
                                    sessionVm?.startApkSubmission(context)
                                    navController.navigate(AppRoute.UploadProgress)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 13. Upload Progress Screen
                        composable<AppRoute.UploadProgress> {
                            val progressState by (sessionVm?.uploadProgress ?: remember {
                                kotlinx.coroutines.flow.MutableStateFlow(UploadProgressState())
                            }).collectAsStateWithLifecycle()

                            UploadProgressScreen(
                                progressState = progressState,
                                onCancelUpload = { sessionVm?.cancelUpload() },
                                onRetryUpload = { sessionVm?.startApkSubmission(context) },
                                onViewMyUploads = {
                                    sessionVm?.resetUploadDraft()
                                    navController.navigate(AppRoute.MyUploads) {
                                        popUpTo<AppRoute.Upload> { inclusive = false }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 14. My Uploads Screen
                        composable<AppRoute.MyUploads> {
                            MyUploadsScreen(
                                uploadsState = myUploadsState,
                                updateRequestsState = myUpdateRequestsState,
                                onAppClick = { appId -> navController.navigate(AppRoute.AppDetails(appId)) },
                                onUpdateApkClick = { app ->
                                    sessionVm?.prepareApkUpdate(app, forceReset = true)
                                    navController.navigate(AppRoute.UpdateApk(app.id))
                                },
                                onNewUploadClick = { navigateTopLevel(AppRoute.Upload) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 14B. Uploader APK Update Screen
                        composable<AppRoute.UpdateApk> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.UpdateApk>()
                            val myUploadsList = (myUploadsState as? UiState.Success)?.data ?: emptyList()
                            val observedApp by remember(args.appId) {
                                marketplaceVm.observeAppDetails(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = myUploadsList.firstOrNull { it.id == args.appId })
                            val targetApp = myUploadsList.firstOrNull { it.id == args.appId } ?: observedApp

                            LaunchedEffect(targetApp?.id) {
                                targetApp?.let { sessionVm?.prepareApkUpdate(it, forceReset = false) }
                            }

                            val updateDraft by (sessionVm?.updateDraft ?: remember {
                                kotlinx.coroutines.flow.MutableStateFlow(UpdateApkDraft())
                            }).collectAsStateWithLifecycle()
                            val updateProgress by (sessionVm?.updateProgress ?: remember {
                                kotlinx.coroutines.flow.MutableStateFlow(UploadProgressState())
                            }).collectAsStateWithLifecycle()
                            val myUpdatesList = (myUpdateRequestsState as? UiState.Success)?.data ?: emptyList()
                            val hasPendingUpdate = myUpdatesList.any {
                                it.appId == args.appId && it.approvalStatus == UpdateApprovalStatus.PENDING
                            } || (targetApp?.latestUpdateStatus == UpdateApprovalStatus.PENDING.raw)

                            ApkUpdateScreen(
                                app = targetApp,
                                currentUserId = activeUid,
                                hasPendingUpdate = hasPendingUpdate,
                                draft = updateDraft,
                                progressState = updateProgress,
                                onUpdateDraft = { transform -> sessionVm?.updateUpdateDraft(transform) },
                                onPickApkUri = { uri, app -> sessionVm?.inspectUpdateApkUri(context, uri, app) },
                                onSubmitUpdate = { sessionVm?.submitApkUpdate(context) },
                                onCancelUpload = { sessionVm?.cancelApkUpdate() },
                                onViewMyUploads = {
                                    sessionVm?.resetUpdateDraft()
                                    navController.popBackStack()
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 15. Download Manager Screen
                        composable<AppRoute.DownloadManager> {
                            DownloadManagerScreen(
                                downloads = downloads,
                                onInstallClick = { entity -> marketplaceVm.installDownloadedApk(context, entity) },
                                onCancelClick = marketplaceVm::cancelDownload,
                                onRetryClick = { entity -> marketplaceVm.retryDownload(context, entity, approvedApps) },
                                onDeleteClick = marketplaceVm::deleteDownloadRecord,
                                onOpenHistory = { navController.navigate(AppRoute.DownloadHistory) },
                                onOpenAppDetails = { appId -> navController.navigate(AppRoute.AppDetails(appId)) }
                            )
                        }

                        // 16. Download History Screen
                        composable<AppRoute.DownloadHistory> {
                            DownloadHistoryScreen(
                                downloads = downloads,
                                onInstallClick = { entity -> marketplaceVm.installDownloadedApk(context, entity) },
                                onRetryClick = { entity -> marketplaceVm.retryDownload(context, entity, approvedApps) },
                                onDeleteClick = marketplaceVm::deleteDownloadRecord,
                                onClearHistory = marketplaceVm::clearDownloadHistory,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 17. User Profile Screen
                        composable<AppRoute.Profile> {
                            val savedIds = userProfile?.savedAppIds ?: emptyList()
                            val savedApps = approvedApps.filter { it.id in savedIds }
                            val myUploadsCount = (myUploadsState as? UiState.Success)?.data?.size ?: 0
                            val cloudDownloadsCount = (cloudDownloadsState as? UiState.Success)?.data?.size ?: 0

                            UserProfileScreen(
                                isSignedIn = isSignedIn,
                                profile = userProfile,
                                isAdmin = isAdmin,
                                savedApps = savedApps,
                                uploadedCount = myUploadsCount,
                                downloadHistoryCount = maxOf(downloads.size, cloudDownloadsCount),
                                onSignInClick = { navController.navigate(AppRoute.Login) },
                                onEditProfileClick = { navController.navigate(AppRoute.EditProfile) },
                                onMyUploadsClick = { navController.navigate(AppRoute.MyUploads) },
                                onDownloadHistoryClick = { navController.navigate(AppRoute.DownloadHistory) },
                                onNotificationsClick = { navController.navigate(AppRoute.Notifications) },
                                onAdminDashboardClick = { navController.navigate(AppRoute.AdminDashboard) },
                                onSettingsClick = { navController.navigate(AppRoute.Settings) },
                                onAboutClick = { navController.navigate(AppRoute.About) },
                                onAppClick = { appId -> navController.navigate(AppRoute.AppDetails(appId)) },
                                onLogoutClick = {
                                    scope.launch {
                                        authManager.signOut(context)
                                        snackbarHostState.showSnackbar("Signed out of divu स्टोर्स.")
                                    }
                                }
                            )
                        }

                        // 18. Edit Profile Screen
                        composable<AppRoute.EditProfile> {
                            EditProfileScreen(
                                profile = userProfile,
                                onSave = { displayName, username, bio, avatarUri, previousUsernameLower, onDone ->
                                    sessionVm?.updateProfile(
                                        displayName = displayName,
                                        username = username,
                                        developerBio = bio,
                                        newAvatarUri = avatarUri,
                                        previousUsernameLower = previousUsernameLower,
                                        onDone = onDone
                                    ) ?: onDone(false)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 19. Ratings and Reviews Screen
                        composable<AppRoute.Reviews> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.Reviews>()
                            val app by remember(args.appId) {
                                marketplaceVm.observeAppDetails(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = approvedApps.firstOrNull { it.id == args.appId })
                            val reviewsState by remember(args.appId) {
                                marketplaceVm.observeReviews(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

                            RatingsAndReviewsScreen(
                                app = app,
                                reviewsState = reviewsState,
                                currentUserId = activeUid,
                                onSubmitReview = { rating, comment, onDone ->
                                    sessionVm?.submitReview(args.appId, rating, comment, onDone) ?: onDone(false)
                                },
                                onFlagReview = { review -> sessionVm?.flagReview(review) },
                                onRequireSignIn = { navController.navigate(AppRoute.Login) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 20. Report Application Screen
                        composable<AppRoute.ReportApp> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.ReportApp>()
                            val app by remember(args.appId) {
                                marketplaceVm.observeAppDetails(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = approvedApps.firstOrNull { it.id == args.appId })

                            ReportApplicationScreen(
                                app = app,
                                isSignedIn = isSignedIn,
                                onSubmitReport = { reason, details, onDone ->
                                    sessionVm?.submitReport(
                                        targetType = "app",
                                        targetId = args.appId,
                                        appId = args.appId,
                                        reason = reason,
                                        details = details,
                                        onDone = onDone
                                    ) ?: onDone(false)
                                },
                                onRequireSignIn = { navController.navigate(AppRoute.Login) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 21. Notifications Screen
                        composable<AppRoute.Notifications> {
                            NotificationsScreen(
                                isSignedIn = isSignedIn,
                                notificationsState = notificationsState,
                                onMarkRead = { notifId -> sessionVm?.markNotificationRead(notifId) },
                                onOpenApp = { appId -> navController.navigate(AppRoute.AppDetails(appId)) },
                                onSignInClick = { navController.navigate(AppRoute.Login) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 22. Admin Dashboard Screen
                        composable<AppRoute.AdminDashboard> {
                            val activeAdminVm = if (isAdmin) adminVm else null
                            val allAppsState = activeAdminVm?.allAppsState?.collectAsStateWithLifecycle()?.value
                                ?: UiState.Success(emptyList())
                            val allUpdateRequestsState = activeAdminVm?.allUpdateRequestsState?.collectAsStateWithLifecycle()?.value
                                ?: UiState.Success(emptyList())
                            val allUsersState = activeAdminVm?.allUsersState?.collectAsStateWithLifecycle()?.value
                                ?: UiState.Success(emptyList())
                            val allReportsState = activeAdminVm?.allReportsState?.collectAsStateWithLifecycle()?.value
                                ?: UiState.Success(emptyList())
                            val adminCategoriesState = activeAdminVm?.categoriesState?.collectAsStateWithLifecycle()?.value
                                ?: categoriesState

                            AdminDashboardScreen(
                                isAdmin = isAdmin && activeAdminVm != null,
                                allAppsState = allAppsState,
                                allUpdateRequestsState = allUpdateRequestsState,
                                allUsersState = allUsersState,
                                allReportsState = allReportsState,
                                categoriesState = adminCategoriesState,
                                onReviewApp = { appId -> navController.navigate(AppRoute.AdminReview(appId)) },
                                onReviewUpdateRequest = { reqId -> navController.navigate(AppRoute.AdminUpdateReview(reqId)) },
                                onSeedCategories = { activeAdminVm?.seedDefaultCategories() },
                                onSaveCategory = { cat -> activeAdminVm?.saveCategory(cat) },
                                onDeleteCategory = { catId -> activeAdminVm?.deleteCategory(catId) },
                                onToggleSuspendUser = { target -> activeAdminVm?.toggleUserSuspension(target) },
                                onToggleVerifiedBadge = { target -> activeAdminVm?.toggleUserVerifiedBadge(target) },
                                onResolveReport = { id, status, note -> activeAdminVm?.resolveReport(id, status, note) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 23. Admin Review Screen
                        composable<AppRoute.AdminReview> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.AdminReview>()
                            val app by remember(args.appId) {
                                marketplaceVm.observeAppDetails(args.appId)
                            }.collectAsStateWithLifecycle(initialValue = null)
                            val allUsersState = adminVm?.allUsersState?.collectAsStateWithLifecycle()?.value
                            val users = (allUsersState as? UiState.Success)?.data ?: emptyList()
                            val uploaderEmail = users.firstOrNull { it.userId == app?.uploaderId }?.email ?: ""

                            AdminReviewScreen(
                                app = app,
                                uploaderEmail = uploaderEmail,
                                onEmailUploader = { email, appName ->
                                    if (email.isNotBlank()) {
                                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                                            data = Uri.parse("mailto:$email")
                                            putExtra(Intent.EXTRA_SUBJECT, "Revision Request: $appName on divu स्टोर्स")
                                            putExtra(Intent.EXTRA_TEXT, "Hello,\n\nRegarding your app submission '$appName' on divu स्टोर्स, please make the requested changes and re-submit.\n\nThank you,\ndivu स्टोर्स Administration")
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                },
                                onModerate = { status, reason, featured ->
                                    val target = app ?: return@AdminReviewScreen
                                    adminVm?.moderateApp(target, status, reason, featured) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 23B. Admin APK Update Request Review Screen
                        composable<AppRoute.AdminUpdateReview> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppRoute.AdminUpdateReview>()
                            val updateRequest by remember(args.requestId, adminVm) {
                                adminVm?.observeUpdateRequest(args.requestId)
                                    ?: kotlinx.coroutines.flow.flowOf(null)
                            }.collectAsStateWithLifecycle(initialValue = null)

                            val targetAppId = updateRequest?.appId.orEmpty()
                            val originalApp by remember(targetAppId) {
                                if (targetAppId.isBlank()) kotlinx.coroutines.flow.flowOf(null)
                                else marketplaceVm.observeAppDetails(targetAppId)
                            }.collectAsStateWithLifecycle(initialValue = null)

                            val allUsersState = adminVm?.allUsersState?.collectAsStateWithLifecycle()?.value
                            val users = (allUsersState as? UiState.Success)?.data ?: emptyList()
                            val uploaderEmail = updateRequest?.uploaderEmail?.ifBlank {
                                users.firstOrNull { it.userId == updateRequest?.uploaderId }?.email ?: ""
                            } ?: ""
                            val inspectState by (adminVm?.inspectApkState ?: remember {
                                kotlinx.coroutines.flow.MutableStateFlow(AdminApkInspectState())
                            }).collectAsStateWithLifecycle()

                            AdminUpdateReviewScreen(
                                updateRequest = updateRequest,
                                originalApp = originalApp,
                                uploaderEmail = uploaderEmail,
                                inspectState = inspectState,
                                onEmailUploader = { email, appName ->
                                    if (email.isNotBlank()) {
                                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                                            data = Uri.parse("mailto:$email")
                                            putExtra(Intent.EXTRA_SUBJECT, "APK Update Feedback: $appName on divu स्टोर्स")
                                            putExtra(Intent.EXTRA_TEXT, "Hello,\n\nRegarding your APK update submission for '$appName' on divu स्टोर्स, please review the feedback and upload a corrected update if needed.\n\nThank you,\ndivu स्टोर्स Administration")
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                },
                                onViewOriginalApp = { appId ->
                                    navController.navigate(AppRoute.AdminReview(appId))
                                },
                                onInspectApk = { req ->
                                    adminVm?.inspectSubmittedUpdateApk(context, req)
                                },
                                onModerateUpdate = { approve, reason ->
                                    val req = updateRequest ?: return@AdminUpdateReviewScreen
                                    adminVm?.moderateUpdateRequest(req, approve, reason) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 24. Settings Screen
                        composable<AppRoute.Settings> {
                            SettingsScreen(
                                themeMode = themeMode,
                                demoModeEnabled = demoModeEnabled,
                                notificationsEnabled = notificationsEnabled,
                                onThemeModeChange = marketplaceVm::setThemeMode,
                                onDemoModeChange = marketplaceVm::setDemoMode,
                                onNotificationsChange = marketplaceVm::setNotificationsEnabled,
                                onClearDownloads = {
                                    marketplaceVm.clearDownloadHistory()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Download cache and history cleared.")
                                    }
                                },
                                onOpenAbout = { navController.navigate(AppRoute.About) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // 25. About APK WORLD Screen
                        composable<AppRoute.About> {
                            AboutApkWorldScreen(onBack = { navController.popBackStack() })
                        }
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (isTopLevelRoute && !useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                TopLevelDestinations.forEach { item ->
                                    val selected = currentDestination?.hasRoute(item.route::class) == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        modifier = Modifier.testTag(item.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = VioletGlow,
                                            selectedTextColor = VioletGlow,
                                            indicatorColor = VioletPrimary.copy(alpha = 0.22f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    if (useNavigationRail && isTopLevelRoute) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                TopLevelDestinations.forEach { item ->
                                    val selected = currentDestination?.hasRoute(item.route::class) == true
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        modifier = Modifier.testTag(item.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = VioletGlow,
                                            selectedTextColor = VioletGlow,
                                            indicatorColor = VioletPrimary.copy(alpha = 0.22f)
                                        )
                                    )
                                }
                            }
                            navHostContent(Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .let {
                                    if (isTopLevelRoute && !useNavigationRail) {
                                        it.consumeWindowInsets(WindowInsets.navigationBars)
                                    } else {
                                        it
                                    }
                                }
                        ) {
                            navHostContent(Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }

    if (showUnknownSourcesDialog) {
        UnknownSourcesDialog(
            onOpenSettings = {
                showUnknownSourcesDialog = false
                ApkInstaller.openUnknownSourcesSettings(context)
            },
            onDismiss = { showUnknownSourcesDialog = false }
        )
    }
}
