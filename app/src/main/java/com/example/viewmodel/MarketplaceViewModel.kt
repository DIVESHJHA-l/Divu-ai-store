package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AuthManager
import com.example.data.firebase.MarketplaceRepository
import com.example.data.firebase.StorageRepository
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.PreferencesManager
import com.example.model.AdminSettings
import com.example.model.AppCategory
import com.example.model.AppReview
import com.example.model.ApplicationListing
import com.example.model.MarketplaceConstants
import com.example.model.PublicCreator
import com.example.model.SortOption
import com.example.model.UiState
import com.example.ui.theme.ThemeMode
import com.example.util.ApkInstaller
import com.example.util.DemoCatalog
import com.example.util.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

sealed interface MarketplaceEvent {
    data class ShowMessage(val message: String) : MarketplaceEvent
    data object RequestUnknownSourcesPermission : MarketplaceEvent
}

data class AuthUiState(
    val fullNameInput: String = "",
    val usernameInput: String = "",
    val isSubmitting: Boolean = false,
    val usernameChecking: Boolean = false,
    val usernameAvailable: Boolean? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    private val storageRepository: StorageRepository,
    private val downloadDao: DownloadDao,
    private val preferencesManager: PreferencesManager,
    private val authManager: AuthManager = AuthManager()
) : ViewModel() {

    private val _events = MutableSharedFlow<MarketplaceEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private var usernameCheckJob: Job? = null

    fun setFullNameInput(name: String) {
        _authState.value = _authState.value.copy(
            fullNameInput = name.take(60),
            errorMessage = null
        )
    }

    fun setUsernameInput(username: String) {
        val sanitized = username.replace(" ", "").removePrefix("@").take(30)
        _authState.value = _authState.value.copy(
            usernameInput = sanitized,
            usernameAvailable = null,
            usernameChecking = false,
            errorMessage = null
        )
        usernameCheckJob?.cancel()
        if (repository.isValidUsernameFormat(sanitized)) {
            usernameCheckJob = viewModelScope.launch {
                kotlinx.coroutines.delay(350L)
                _authState.value = _authState.value.copy(usernameChecking = true)
                val remoteAvailable = repository.isUsernameAvailable(sanitized).getOrNull() ?: true
                if (_authState.value.usernameInput == sanitized) {
                    _authState.value = _authState.value.copy(
                        usernameChecking = false,
                        usernameAvailable = remoteAvailable
                    )
                }
            }
        }
    }

    fun startGoogleSignIn(
        context: Context,
        onSignedInAndComplete: (profileCompleted: Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(
                isSubmitting = true,
                errorMessage = null,
                statusMessage = null
            )
            authManager.signInWithGoogle(context).fold(
                onSuccess = { firebaseUser ->
                    val profileRes = repository.ensureUserProfileExists(firebaseUser)
                    val profile = profileRes.getOrNull()
                    val isComplete = profile?.profileCompleted == true
                    _authState.value = _authState.value.copy(
                        isSubmitting = false,
                        fullNameInput = profile?.displayName ?: firebaseUser.displayName ?: "",
                        usernameInput = if (isComplete) profile.username else "",
                        errorMessage = if (profileRes.isFailure) {
                            profileRes.exceptionOrNull()?.localizedMessage ?: "Cloud profile sync failed. Please retry."
                        } else null,
                        statusMessage = if (isComplete) "Signed in and synced from Cloud Database!" else null
                    )
                    _events.tryEmit(
                        MarketplaceEvent.ShowMessage(
                            "Signed in as ${firebaseUser.email ?: firebaseUser.displayName ?: "Creator"}"
                        )
                    )
                    onSignedInAndComplete(isComplete)
                },
                onFailure = { err ->
                    if (err is AuthManager.GoogleSignInCancelledException) {
                        _authState.value = _authState.value.copy(isSubmitting = false)
                    } else {
                        _authState.value = _authState.value.copy(
                            isSubmitting = false,
                            errorMessage = err.localizedMessage ?: "Google Sign-In failed."
                        )
                    }
                }
            )
        }
    }

    fun saveInitialProfileSetup(
        currentUsernameLower: String,
        onSuccess: () -> Unit = {}
    ) {
        val state = _authState.value
        val name = state.fullNameInput.trim()
        val username = repository.normalizeUsername(state.usernameInput)

        if (name.length < 2) {
            _authState.value = state.copy(errorMessage = "Please enter your full name (min 2 characters).")
            return
        }
        if (!repository.isValidUsernameFormat(username)) {
            _authState.value = state.copy(
                errorMessage = "Username must be 3–30 chars (letters, numbers, or _ only)."
            )
            return
        }

        viewModelScope.launch {
            _authState.value = _authState.value.copy(isSubmitting = true, errorMessage = null, statusMessage = null)
            val newLower = username.lowercase()
            if (newLower != currentUsernameLower.trim().lowercase()) {
                val free = repository.isUsernameAvailable(username).getOrNull() ?: true
                if (!free) {
                    _authState.value = _authState.value.copy(
                        isSubmitting = false,
                        usernameAvailable = false,
                        errorMessage = "Username @$username is already taken. Please choose another."
                    )
                    return@launch
                }
            }

            repository.updateUserProfile(
                displayName = name,
                username = username,
                developerBio = "",
                photoUrl = null,
                previousUsernameLower = currentUsernameLower
            ).fold(
                onSuccess = {
                    _authState.value = _authState.value.copy(
                        isSubmitting = false,
                        statusMessage = "Profile @$username saved to Cloud Firestore!"
                    )
                    _events.tryEmit(MarketplaceEvent.ShowMessage("Cloud profile ready as @$username!"))
                    onSuccess()
                },
                onFailure = { err ->
                    _authState.value = _authState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Failed to save profile."
                    )
                }
            )
        }
    }

    val themeMode: StateFlow<ThemeMode> = preferencesManager.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.DARK)

    val onboardingCompleted: StateFlow<Boolean> = preferencesManager.onboardingCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val demoModeEnabled: StateFlow<Boolean> = preferencesManager.demoModeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val notificationsEnabled: StateFlow<Boolean> = preferencesManager.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val globalSettings: StateFlow<AdminSettings> = repository.observeGlobalSettings()
        .catch { error ->
            unwrapOrThrow(error)
            emit(AdminSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminSettings())

    val categoriesState: StateFlow<UiState<List<AppCategory>>> = repository.observeCategories()
        .map<List<AppCategory>, UiState<List<AppCategory>>> { cats ->
            UiState.Success(cats.filter { it.active })
        }
        .catch { error ->
            val msg = unwrapOrThrow(error).unwrapFirestoreMessage("Failed to load categories")
            Log.w(TAG, "Categories error: $msg")
            emit(UiState.Success(MarketplaceConstants.DEFAULT_CATEGORIES))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private sealed interface RemoteCatalogEvent {
        data class Loaded(val apps: List<ApplicationListing>) : RemoteCatalogEvent
        data class Failed(val message: String) : RemoteCatalogEvent
    }

    private val remoteCatalogFlow: Flow<RemoteCatalogEvent> =
        repository.observeApprovedApplications(limitCount = 80L)
            .map<List<ApplicationListing>, RemoteCatalogEvent> { RemoteCatalogEvent.Loaded(it) }
            .catch { error ->
                val root = unwrapOrThrow(error)
                Log.w(TAG, "Remote approved apps error", root)
                emit(RemoteCatalogEvent.Failed(root.unwrapFirestoreMessage("Unable to load marketplace catalog")))
            }

    val approvedAppsState: StateFlow<UiState<List<ApplicationListing>>> =
        combine(remoteCatalogFlow, demoModeEnabled) { event, demoOn ->
            when (event) {
                is RemoteCatalogEvent.Loaded -> {
                    val merged = if (demoOn) {
                        (event.apps + DemoCatalog.sampleApps).distinctBy { it.id }
                    } else {
                        event.apps
                    }
                    UiState.Success(merged)
                }
                is RemoteCatalogEvent.Failed -> {
                    if (demoOn) {
                        UiState.Success(DemoCatalog.sampleApps)
                    } else {
                        UiState.Error(event.message)
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val downloads: StateFlow<List<DownloadEntity>> = downloadDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Search & filter controls
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.TRENDING)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _minRatingFilter = MutableStateFlow(0f)
    val minRatingFilter: StateFlow<Float> = _minRatingFilter.asStateFlow()

    private val publicCreatorsState: StateFlow<List<PublicCreator>> =
        repository.observePublicCreators()
            .catch { error ->
                unwrapOrThrow(error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredCreatorResults: StateFlow<List<PublicCreator>> =
        combine(publicCreatorsState, _searchQuery) { creators, query ->
            val q = query.trim().removePrefix("@").lowercase()
            if (q.isBlank()) {
                emptyList()
            } else {
                creators.filter { creator ->
                    creator.usernameLower.contains(q) ||
                        creator.username.lowercase().contains(q) ||
                        creator.displayName.lowercase().contains(q)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredSearchResults: StateFlow<List<ApplicationListing>> =
        combine(
            approvedAppsState,
            _searchQuery,
            _selectedCategory,
            _sortOption,
            _minRatingFilter
        ) { state, query, category, sort, minRating ->
            val apps = (state as? UiState.Success)?.data ?: emptyList()
            val rawQ = query.trim().lowercase()
            val handleQ = rawQ.removePrefix("@")
            apps.filter { app ->
                val matchesQuery = rawQ.isBlank() ||
                    app.name.lowercase().contains(rawQ) ||
                    app.developerName.lowercase().contains(rawQ) ||
                    app.uploaderName.lowercase().contains(rawQ) ||
                    app.uploaderUsername.lowercase().contains(handleQ) ||
                    app.packageName.lowercase().contains(rawQ) ||
                    app.category.lowercase().contains(rawQ)
                val matchesCategory = category == null || app.category.equals(category, ignoreCase = true)
                val matchesRating = minRating <= 0f || app.averageRating >= minRating
                matchesQuery && matchesCategory && matchesRating
            }.let { filtered ->
                when (sort) {
                    SortOption.TRENDING -> filtered.sortedByDescending { it.trendingScore }
                    SortOption.MOST_DOWNLOADED -> filtered.sortedByDescending { it.downloadCount }
                    SortOption.RECENTLY_ADDED -> filtered.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    SortOption.HIGHEST_RATED -> filtered.sortedByDescending { it.averageRating }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val activeDownloadJobs = ConcurrentHashMap<String, Job>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(category: String?) {
        _selectedCategory.value = category
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun setMinRatingFilter(rating: Float) {
        _minRatingFilter.value = rating
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesManager.setOnboardingCompleted(true) }
    }

    fun setDemoMode(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDemoModeEnabled(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setNotificationsEnabled(enabled) }
    }

    fun observeCreator(userId: String, username: String = ""): Flow<PublicCreator?> =
        repository.observePublicCreator(userId, username)
            .catch { error ->
                unwrapOrThrow(error)
                emit(null)
            }

    fun observeAppsForUploader(userId: String, username: String = ""): Flow<List<ApplicationListing>> {
        val cleanHandle = username.trim().removePrefix("@")
        return approvedAppsState.map { state ->
            val apps = (state as? UiState.Success)?.data ?: emptyList()
            apps.filter { app ->
                (userId.isNotBlank() && app.uploaderId == userId) ||
                    (cleanHandle.isNotBlank() && app.uploaderUsername.equals(cleanHandle, ignoreCase = true))
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    fun observeAppDetails(appId: String): Flow<ApplicationListing?> {
        if (appId.startsWith("demo_")) {
            return kotlinx.coroutines.flow.flowOf(
                DemoCatalog.sampleApps.firstOrNull { it.id == appId }
            )
        }
        return repository.observeApplicationById(appId)
            .catch { error ->
                unwrapOrThrow(error)
                emit(null)
            }
    }

    fun observeReviews(appId: String): Flow<UiState<List<AppReview>>> {
        if (appId.startsWith("demo_")) {
            return kotlinx.coroutines.flow.flowOf(UiState.Success(emptyList()))
        }
        return repository.observeReviewsForApp(appId)
            .map<List<AppReview>, UiState<List<AppReview>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrThrow(error)
                emit(UiState.Error(root.unwrapFirestoreMessage("Failed to load reviews")))
            }
    }

    fun startDownload(context: Context, app: ApplicationListing) {
        if (app.demoListing || app.apkUrl.isBlank()) {
            _events.tryEmit(
                MarketplaceEvent.ShowMessage(
                    if (app.demoListing) "Demo Mode listings do not contain real APK binaries. Upload or approve a real APK to test download & install."
                    else "This listing does not have an APK binary URL configured."
                )
            )
            return
        }

        val downloadId = "${app.id}_v${app.versionCode}"
        cancelledIds.remove(downloadId)
        activeDownloadJobs[downloadId]?.cancel()

        val job = viewModelScope.launch {
            val now = System.currentTimeMillis()
            var entity = DownloadEntity(
                id = downloadId,
                appId = app.id,
                appName = app.name,
                packageName = app.packageName,
                developerName = app.developerName,
                iconUrl = app.iconUrl,
                versionName = app.versionName,
                versionCode = app.versionCode,
                downloadUrl = app.apkUrl,
                expectedSha256 = app.apkSha256,
                actualSha256 = "",
                sha256Verified = false,
                metadataVerified = false,
                totalBytes = app.appSizeBytes.coerceAtLeast(1L),
                downloadedBytes = 0L,
                status = DownloadStatus.DOWNLOADING.name,
                localFilePath = "",
                errorMessage = "",
                createdAtMillis = now,
                updatedAtMillis = now
            )
            downloadDao.upsert(entity)

            var lastDbUpdate = 0L
            val result = storageRepository.downloadApkToDisk(
                appId = app.id,
                fileName = "${app.packageName}_${app.versionName}",
                downloadUrl = app.apkUrl,
                expectedSha256 = app.apkSha256,
                onProgress = { downloaded, total ->
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastDbUpdate >= 250L) {
                        lastDbUpdate = currentTime
                        entity = entity.copy(
                            downloadedBytes = downloaded,
                            totalBytes = if (total > 0L) total else entity.totalBytes,
                            status = DownloadStatus.DOWNLOADING.name,
                            updatedAtMillis = currentTime
                        )
                        viewModelScope.launch { downloadDao.upsert(entity) }
                    }
                },
                isCancelled = { cancelledIds.contains(downloadId) }
            )

            result.fold(
                onSuccess = { verified ->
                    val completed = entity.copy(
                        downloadedBytes = verified.totalBytes,
                        totalBytes = verified.totalBytes,
                        actualSha256 = verified.actualSha256,
                        sha256Verified = verified.sha256Verified,
                        metadataVerified = verified.metadataVerified,
                        localFilePath = verified.file.absolutePath,
                        status = DownloadStatus.COMPLETED.name,
                        errorMessage = "",
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    downloadDao.upsert(completed)
                    if (authManager.currentUser != null) {
                        repository.recordDownloadToCloud(
                            app = app,
                            sha256 = verified.actualSha256,
                            verified = verified.sha256Verified,
                            localFilePath = verified.file.absolutePath
                        )
                    }
                    NotificationHelper.showNotification(
                        context = context,
                        channelId = NotificationHelper.CHANNEL_DOWNLOADS,
                        notificationId = downloadId.hashCode(),
                        title = "${app.name} downloaded",
                        body = "SHA-256 verified. Tap Downloads to install."
                    )
                    _events.tryEmit(MarketplaceEvent.ShowMessage("${app.name} ready to install (SHA-256 verified)."))
                },
                onFailure = { err ->
                    if (err is CancellationException || cancelledIds.contains(downloadId)) {
                        downloadDao.upsert(
                            entity.copy(
                                status = DownloadStatus.CANCELLED.name,
                                errorMessage = "Cancelled by user",
                                updatedAtMillis = System.currentTimeMillis()
                            )
                        )
                    } else {
                        downloadDao.upsert(
                            entity.copy(
                                status = DownloadStatus.FAILED.name,
                                errorMessage = err.localizedMessage ?: "Download failed",
                                updatedAtMillis = System.currentTimeMillis()
                            )
                        )
                        _events.tryEmit(MarketplaceEvent.ShowMessage(err.localizedMessage ?: "Download failed"))
                    }
                }
            )
            activeDownloadJobs.remove(downloadId)
        }
        activeDownloadJobs[downloadId] = job
    }

    fun cancelDownload(downloadId: String) {
        cancelledIds.add(downloadId)
        activeDownloadJobs[downloadId]?.cancel()
    }

    fun retryDownload(context: Context, entity: DownloadEntity, availableApps: List<ApplicationListing>) {
        val matchingApp = availableApps.firstOrNull { it.id == entity.appId }
            ?: ApplicationListing(
                id = entity.appId,
                name = entity.appName,
                packageName = entity.packageName,
                developerName = entity.developerName,
                iconUrl = entity.iconUrl,
                versionName = entity.versionName,
                versionCode = entity.versionCode,
                appSizeBytes = entity.totalBytes,
                apkUrl = entity.downloadUrl,
                apkSha256 = entity.expectedSha256
            )
        startDownload(context, matchingApp)
    }

    fun installDownloadedApk(context: Context, entity: DownloadEntity) {
        if (!entity.sha256Verified || !entity.metadataVerified) {
            _events.tryEmit(MarketplaceEvent.ShowMessage("APK verification incomplete. Re-download before installing."))
            return
        }
        val file = File(entity.localFilePath)
        val result = ApkInstaller.launchSystemApkInstaller(context, file)
        result.onFailure { err ->
            if (err is ApkInstaller.UnknownSourcesPermissionRequiredException) {
                _events.tryEmit(MarketplaceEvent.RequestUnknownSourcesPermission)
            } else {
                _events.tryEmit(MarketplaceEvent.ShowMessage(err.localizedMessage ?: "Unable to launch Android installer."))
            }
        }
    }

    fun deleteDownloadRecord(entity: DownloadEntity) {
        viewModelScope.launch {
            if (entity.localFilePath.isNotBlank()) {
                runCatching { File(entity.localFilePath).delete() }
            }
            downloadDao.deleteById(entity.id)
        }
    }

    fun clearDownloadHistory() {
        viewModelScope.launch {
            val current = downloads.value
            current.filter {
                it.downloadStatus == DownloadStatus.COMPLETED ||
                    it.downloadStatus == DownloadStatus.FAILED ||
                    it.downloadStatus == DownloadStatus.CANCELLED
            }.forEach { item ->
                if (item.localFilePath.isNotBlank()) {
                    runCatching { File(item.localFilePath).delete() }
                }
            }
            downloadDao.clearCompleted()
        }
    }

    private fun unwrapOrThrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "MarketplaceVM"
    }
}
