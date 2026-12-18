package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MarketplaceRepository
import com.example.data.firebase.StorageRepository
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.model.AppReview
import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.DownloadRecord
import com.example.model.ParsedApkMetadata
import com.example.model.UiState
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.util.ApkParser
import com.example.util.NotificationHelper
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.UploadTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class UploadDraft(
    val appName: String = "",
    val shortDescription: String = "",
    val fullDescription: String = "",
    val category: String = "Tools & Utilities",
    val versionName: String = "",
    val versionCode: String = "1",
    val whatsNew: String = "",
    val developerName: String = "",
    val minAndroidVersion: String = "8.0",
    val minSdk: Int = 26,
    val externalApkUrl: String = "",
    val iconUri: Uri? = null,
    val screenshotUris: List<Uri> = emptyList(),
    val apkFile: File? = null,
    val parsedApk: ParsedApkMetadata? = null,
    val isInspectingApk: Boolean = false,
    val inspectionError: String? = null
) {
    val isReadyForPreview: Boolean
        get() = apkFile != null &&
            parsedApk != null &&
            appName.trim().length >= 2 &&
            shortDescription.trim().length >= 5 &&
            fullDescription.trim().length >= 10 &&
            developerName.trim().length >= 2 &&
            versionName.isNotBlank() &&
            screenshotUris.size in 3..4
}

enum class UploadStage(val label: String) {
    IDLE("Ready"),
    VALIDATING("Validating APK & Metadata"),
    UPLOADING_ICON("Uploading Application Icon"),
    UPLOADING_SCREENSHOTS("Uploading Screenshots"),
    UPLOADING_APK("Uploading APK Package"),
    SUBMITTING("Submitting Listing for Review"),
    COMPLETED("Published"),
    FAILED("Upload Failed"),
    CANCELLED("Upload Cancelled")
}

data class UploadProgressState(
    val stage: UploadStage = UploadStage.IDLE,
    val overallProgress: Float = 0f,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val submittedAppId: String? = null,
    val isPublishedLive: Boolean = false,
    val errorMessage: String? = null
)

class UserSessionViewModel(
    private val firebaseUser: FirebaseUser,
    private val repository: MarketplaceRepository,
    private val storageRepository: StorageRepository
) : ViewModel() {

    private val userId: String = firebaseUser.uid

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(userId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Success(
                UserProfile(
                    userId = userId,
                    displayName = firebaseUser.displayName ?: "Publisher",
                    username = "u_${userId.take(8).lowercase()}",
                    usernameLower = "u_${userId.take(8).lowercase()}",
                    email = firebaseUser.email ?: "user@divustores.app",
                    profileCompleted = false
                )
            )
        }
        .catch { error ->
            val root = unwrapOrThrow(error)
            emit(
                UiState.Success(
                    UserProfile(
                        userId = userId,
                        displayName = firebaseUser.displayName ?: "Publisher",
                        username = "u_${userId.take(8).lowercase()}",
                        usernameLower = "u_${userId.take(8).lowercase()}",
                        email = firebaseUser.email ?: "user@divustores.app",
                        profileCompleted = false
                    )
                )
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myUploadsState: StateFlow<UiState<List<ApplicationListing>>> = repository.observeMyUploads(userId)
        .map<List<ApplicationListing>, UiState<List<ApplicationListing>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapOrThrow(error)
            emit(UiState.Error(root.unwrapFirestoreMessage("Failed to load Cloud uploads")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<UserNotification>>> = repository.observeUserNotifications(userId)
        .map<List<UserNotification>, UiState<List<UserNotification>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapOrThrow(error)
            emit(UiState.Error(root.unwrapFirestoreMessage("Failed to load notifications")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cloudDownloadsState: StateFlow<UiState<List<DownloadRecord>>> = repository.observeUserCloudDownloads(userId)
        .map<List<DownloadRecord>, UiState<List<DownloadRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapOrThrow(error)
            emit(UiState.Error(root.unwrapFirestoreMessage("Failed to load download history")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _uploadDraft = MutableStateFlow(UploadDraft())
    val uploadDraft: StateFlow<UploadDraft> = _uploadDraft.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

    private var activeUploadJob: Job? = null
    private var activeStorageTask: UploadTask? = null

    init {
        retryProfileSync()
    }

    fun retryProfileSync() {
        viewModelScope.launch {
            repository.ensureUserProfileExists(firebaseUser)
            _isAdmin.value = repository.checkAdminPrivilege(firebaseUser)
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        developerBio: String,
        newAvatarUri: Uri?,
        previousUsernameLower: String,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            var avatarUrl: String? = null
            if (newAvatarUri != null) {
                storageRepository.uploadImageUri(
                    storagePath = "avatars/$userId/avatar_${System.currentTimeMillis()}.jpg",
                    uri = newAvatarUri,
                    contentType = "image/jpeg",
                    maxDim = 512
                ).onSuccess {
                    avatarUrl = it
                }.onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Avatar upload skipped; saving profile text.")
                }
            }

            repository.updateUserProfile(
                displayName = displayName,
                username = username,
                developerBio = developerBio,
                photoUrl = avatarUrl,
                previousUsernameLower = previousUsernameLower
            ).fold(
                onSuccess = {
                    _messages.tryEmit("Profile saved to Cloud Firestore.")
                    onDone(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Failed to update profile.")
                    onDone(false)
                }
            )
        }
    }

    fun toggleSavedApp(appId: String, currentSaved: List<String>) {
        viewModelScope.launch {
            repository.toggleSaveApp(appId, currentSaved).onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Failed to update saved apps.")
            }
        }
    }

    // --- APK UPLOAD DRAFT & SUBMISSION ---

    fun updateDraft(transform: (UploadDraft) -> UploadDraft) {
        _uploadDraft.value = transform(_uploadDraft.value)
    }

    fun pickIconUri(context: Context, uri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val cached = copyUriToCache(context, uri, "icon_${System.currentTimeMillis()}.png") ?: uri
            _uploadDraft.value = _uploadDraft.value.copy(iconUri = cached)
        }
    }

    fun pickScreenshotUris(context: Context, uris: List<Uri>) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val cachedList = uris.take(4).mapIndexed { index, uri ->
                copyUriToCache(context, uri, "shot_${System.currentTimeMillis()}_$index.jpg") ?: uri
            }
            _uploadDraft.value = _uploadDraft.value.copy(screenshotUris = cachedList)
        }
    }

    private fun copyUriToCache(context: Context, uri: Uri, fileName: String): Uri? {
        return try {
            val dir = File(context.cacheDir, "upload_media").apply { mkdirs() }
            val dest = File(dir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            Uri.fromFile(dest)
        } catch (_: Exception) {
            null
        }
    }

    fun inspectPickedApk(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uploadDraft.value = _uploadDraft.value.copy(isInspectingApk = true, inspectionError = null)
            ApkParser.inspectApkUri(context, uri).fold(
                onSuccess = { (file, meta) ->
                    val current = _uploadDraft.value
                    _uploadDraft.value = current.copy(
                        apkFile = file,
                        parsedApk = meta,
                        appName = current.appName.ifBlank { meta.appLabel }.take(60),
                        versionName = meta.versionName.take(40),
                        versionCode = meta.versionCode.toString(),
                        minAndroidVersion = meta.minAndroidVersion.take(40),
                        minSdk = meta.minSdk,
                        isInspectingApk = false,
                        inspectionError = null
                    )
                },
                onFailure = { err ->
                    _uploadDraft.value = _uploadDraft.value.copy(
                        isInspectingApk = false,
                        inspectionError = err.localizedMessage ?: "Invalid APK file."
                    )
                }
            )
        }
    }

    fun startApkSubmission(context: Context) {
        val draft = _uploadDraft.value
        val apkFile = draft.apkFile
        val parsed = draft.parsedApk
        if (apkFile == null || parsed == null || !draft.isReadyForPreview) {
            _messages.tryEmit("Please complete all required fields, select a valid APK, and add 3–4 screenshots.")
            return
        }

        val cleanExternalUrl = draft.externalApkUrl.trim()
        if (cleanExternalUrl.isNotBlank() &&
            !cleanExternalUrl.startsWith("https://", ignoreCase = true) &&
            !cleanExternalUrl.startsWith("http://", ignoreCase = true)
        ) {
            _messages.tryEmit("Direct APK URL must start with https:// or http:// (or leave blank).")
            return
        }

        activeUploadJob?.cancel()
        val appId = "app_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        activeUploadJob = viewModelScope.launch {
            try {
                _uploadProgress.value = UploadProgressState(
                    stage = UploadStage.VALIDATING,
                    overallProgress = 0.05f,
                    totalBytes = parsed.fileSizeBytes
                )

                // 1. Upload Icon (Firebase Storage or automatic Cloud Firestore fallback)
                _uploadProgress.value = _uploadProgress.value.copy(
                    stage = UploadStage.UPLOADING_ICON,
                    overallProgress = 0.12f
                )
                val iconPath = "apps/$userId/$appId/icon.png"
                val iconUrl = when {
                    draft.iconUri != null -> {
                        val res = storageRepository.uploadImageUri(
                            storagePath = iconPath,
                            uri = draft.iconUri,
                            contentType = "image/png",
                            maxDim = 512
                        )
                        if (cleanExternalUrl.isNotBlank()) res.getOrDefault("") else res.getOrThrow()
                    }
                    parsed.extractedIconBytes != null -> {
                        val res = storageRepository.uploadImageBytes(
                            storagePath = iconPath,
                            bytes = parsed.extractedIconBytes,
                            contentType = "image/png",
                            maxDim = 512
                        )
                        if (cleanExternalUrl.isNotBlank()) res.getOrDefault("") else res.getOrThrow()
                    }
                    else -> ""
                }

                // 2. Upload Screenshots (3-4)
                _uploadProgress.value = _uploadProgress.value.copy(
                    stage = UploadStage.UPLOADING_SCREENSHOTS,
                    overallProgress = 0.25f
                )
                val screenshotUrls = mutableListOf<String>()
                for ((index, uri) in draft.screenshotUris.withIndex()) {
                    val res = storageRepository.uploadImageUri(
                        storagePath = "apps/$userId/$appId/screenshot_$index.jpg",
                        uri = uri,
                        contentType = "image/jpeg",
                        maxDim = 1080
                    )
                    if (res.isSuccess) {
                        screenshotUrls += res.getOrThrow()
                    } else if (cleanExternalUrl.isBlank()) {
                        res.getOrThrow()
                    }
                    val stepFraction = 0.25f + (0.25f * (index + 1).toFloat() / draft.screenshotUris.size.toFloat())
                    _uploadProgress.value = _uploadProgress.value.copy(overallProgress = stepFraction)
                }

                // 3. Upload APK Binary (Firebase Storage, chunked Cloud Firestore fallback, or Direct APK URL)
                _uploadProgress.value = _uploadProgress.value.copy(
                    stage = UploadStage.UPLOADING_APK,
                    overallProgress = 0.50f
                )
                val apkFileName = "${parsed.packageName}_v${parsed.versionCode}.apk"
                val apkUrl = if (cleanExternalUrl.isNotBlank()) {
                    cleanExternalUrl
                } else {
                    storageRepository.uploadApkPackage(
                        appId = appId,
                        storagePath = "apps/$userId/$appId/$apkFileName",
                        apkFile = apkFile,
                        sha256 = parsed.sha256,
                        onTaskCreated = { task -> activeStorageTask = task },
                        onProgress = { transferred, total ->
                            val frac = if (total > 0L) transferred.toFloat() / total.toFloat() else 0f
                            _uploadProgress.value = _uploadProgress.value.copy(
                                overallProgress = 0.50f + (frac * 0.42f),
                                bytesTransferred = transferred,
                                totalBytes = total
                            )
                        }
                    ).getOrThrow()
                }

                // 4. Write Listing to Cloud Firestore
                _uploadProgress.value = _uploadProgress.value.copy(
                    stage = UploadStage.SUBMITTING,
                    overallProgress = 0.95f
                )
                val profile = (profileState.value as? UiState.Success)?.data
                val listing = ApplicationListing(
                    id = appId,
                    uploaderId = userId,
                    uploaderName = profile?.effectiveName?.ifBlank { "Developer" } ?: "Developer",
                    uploaderUsername = profile?.username ?: "",
                    name = draft.appName.trim(),
                    packageName = parsed.packageName,
                    shortDescription = draft.shortDescription.trim(),
                    fullDescription = draft.fullDescription.trim(),
                    category = draft.category,
                    versionName = draft.versionName.trim().ifBlank { parsed.versionName },
                    versionCode = draft.versionCode.toLongOrNull()?.coerceAtLeast(1L) ?: parsed.versionCode,
                    whatsNew = draft.whatsNew.trim(),
                    developerName = draft.developerName.trim(),
                    appSizeBytes = parsed.fileSizeBytes,
                    minAndroidVersion = draft.minAndroidVersion.ifBlank { parsed.minAndroidVersion },
                    minSdk = draft.minSdk.toLong(),
                    iconUrl = iconUrl,
                    screenshotUrls = screenshotUrls,
                    apkUrl = apkUrl,
                    apkSha256 = parsed.sha256,
                    securityCheckSummary = parsed.securitySummary,
                    status = if (_isAdmin.value) AppStatus.APPROVED.raw else AppStatus.PENDING.raw
                )

                repository.submitApplicationForReview(listing).getOrThrow()

                _uploadProgress.value = UploadProgressState(
                    stage = UploadStage.COMPLETED,
                    overallProgress = 1f,
                    bytesTransferred = parsed.fileSizeBytes,
                    totalBytes = parsed.fileSizeBytes,
                    submittedAppId = appId,
                    isPublishedLive = _isAdmin.value
                )
                NotificationHelper.showNotification(
                    context = context,
                    channelId = NotificationHelper.CHANNEL_MARKETPLACE,
                    notificationId = appId.hashCode(),
                    title = if (_isAdmin.value) "Published Live: ${listing.name}" else "Upload Submitted: ${listing.name}",
                    body = if (_isAdmin.value) "Live in Cloud Firestore under @${listing.uploaderUsername}."
                    else "Your APK is now Pending Review in Cloud Firestore."
                )
            } catch (e: CancellationException) {
                _uploadProgress.value = _uploadProgress.value.copy(
                    stage = UploadStage.CANCELLED,
                    errorMessage = "Upload cancelled."
                )
            } catch (e: Exception) {
                _uploadProgress.value = _uploadProgress.value.copy(
                    stage = UploadStage.FAILED,
                    errorMessage = e.localizedMessage ?: "Upload failed."
                )
            }
        }
    }

    fun cancelUpload() {
        activeStorageTask?.cancel()
        activeUploadJob?.cancel()
        _uploadProgress.value = _uploadProgress.value.copy(
            stage = UploadStage.CANCELLED,
            errorMessage = "Upload cancelled by user."
        )
    }

    fun resetUploadDraft() {
        _uploadDraft.value = UploadDraft()
        _uploadProgress.value = UploadProgressState()
    }

    // --- REVIEWS, REPORTS & NOTIFICATIONS ---

    fun submitReview(appId: String, rating: Int, comment: String, onDone: (Boolean) -> Unit) {
        val profile = (profileState.value as? UiState.Success)?.data
        val username = profile?.username ?: firebaseUser.displayName ?: "User"
        val photo = profile?.photoUrl ?: firebaseUser.photoUrl?.toString() ?: ""
        viewModelScope.launch {
            repository.submitOrUpdateReview(appId, username, photo, rating, comment).fold(
                onSuccess = {
                    _messages.tryEmit("Review published to Cloud Firestore!")
                    onDone(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Failed to submit review.")
                    onDone(false)
                }
            )
        }
    }

    fun flagReview(review: AppReview) {
        viewModelScope.launch {
            repository.flagReview(review).fold(
                onSuccess = { _messages.tryEmit("Review flagged for moderation.") },
                onFailure = { err -> _messages.tryEmit(err.localizedMessage ?: "Unable to flag review.") }
            )
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        appId: String,
        reason: String,
        details: String,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, appId, reason, details).fold(
                onSuccess = {
                    _messages.tryEmit("Report submitted. Thank you for keeping divu स्टोर्स safe.")
                    onDone(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Failed to submit report.")
                    onDone(false)
                }
            )
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(userId, notificationId)
        }
    }

    private fun unwrapOrThrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }
}
