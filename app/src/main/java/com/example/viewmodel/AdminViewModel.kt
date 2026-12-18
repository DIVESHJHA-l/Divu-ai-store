package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MarketplaceRepository
import com.example.data.firebase.StorageRepository
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.model.ApkUpdateRequest
import com.example.model.AppCategory
import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.MarketplaceConstants
import com.example.model.ParsedApkMetadata
import com.example.model.ReportItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.util.ApkParser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

data class AdminApkInspectState(
    val activeRequestId: String? = null,
    val isLoading: Boolean = false,
    val progress: Float = 0f,
    val downloadedFilePath: String? = null,
    val actualSha256: String? = null,
    val parsedMetadata: ParsedApkMetadata? = null,
    val errorMessage: String? = null
)

class AdminViewModel(
    private val repository: MarketplaceRepository,
    private val storageRepository: StorageRepository? = null
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _inspectApkState = MutableStateFlow(AdminApkInspectState())
    val inspectApkState: StateFlow<AdminApkInspectState> = _inspectApkState.asStateFlow()

    val allAppsState: StateFlow<UiState<List<ApplicationListing>>> =
        repository.observeAllApplicationsForAdmin()
            .map<List<ApplicationListing>, UiState<List<ApplicationListing>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrThrow(error)
                emit(UiState.Error(root.unwrapFirestoreMessage("Admin access required to load all submissions.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allUpdateRequestsState: StateFlow<UiState<List<ApkUpdateRequest>>> =
        repository.observeAllUpdateRequestsForAdmin()
            .map<List<ApkUpdateRequest>, UiState<List<ApkUpdateRequest>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrThrow(error)
                emit(UiState.Error(root.unwrapFirestoreMessage("Failed to load APK update requests.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeAllUsersForAdmin()
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrThrow(error)
                emit(UiState.Error(root.unwrapFirestoreMessage("Failed to load users")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allReportsState: StateFlow<UiState<List<ReportItem>>> =
        repository.observeAllReportsForAdmin()
            .map<List<ReportItem>, UiState<List<ReportItem>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrThrow(error)
                emit(UiState.Error(root.unwrapFirestoreMessage("Failed to load reports")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val categoriesState: StateFlow<UiState<List<AppCategory>>> =
        repository.observeCategories()
            .map<List<AppCategory>, UiState<List<AppCategory>>> { UiState.Success(it) }
            .catch {
                emit(UiState.Success(MarketplaceConstants.DEFAULT_CATEGORIES))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun observeUpdateRequest(requestId: String) =
        repository.observeUpdateRequestById(requestId)
            .catch { error ->
                unwrapOrThrow(error)
                emit(null)
            }

    fun inspectSubmittedUpdateApk(context: Context, request: ApkUpdateRequest) {
        val storage = storageRepository
        if (storage == null) {
            _messages.tryEmit("Storage inspector unavailable.")
            return
        }
        viewModelScope.launch {
            _inspectApkState.value = AdminApkInspectState(
                activeRequestId = request.id,
                isLoading = true,
                progress = 0f
            )
            val dlResult = storage.downloadApkToDisk(
                appId = "admin_inspect_${request.id}",
                fileName = "${request.packageName}_v${request.newVersionCode}",
                downloadUrl = request.apkUrl,
                expectedSha256 = request.apkSha256,
                onProgress = { downloaded, total ->
                    val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    _inspectApkState.value = _inspectApkState.value.copy(progress = frac)
                },
                isCancelled = { false }
            )
            dlResult.fold(
                onSuccess = { verified ->
                    val parsed = ApkParser.parseApkFile(context, verified.file).getOrNull()
                    _inspectApkState.value = AdminApkInspectState(
                        activeRequestId = request.id,
                        isLoading = false,
                        progress = 1f,
                        downloadedFilePath = verified.file.absolutePath,
                        actualSha256 = verified.actualSha256,
                        parsedMetadata = parsed,
                        errorMessage = null
                    )
                    _messages.tryEmit("Submitted APK verified (SHA-256 matched) & ready for inspection.")
                },
                onFailure = { err ->
                    _inspectApkState.value = AdminApkInspectState(
                        activeRequestId = request.id,
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Failed to download submitted APK for inspection."
                    )
                }
            )
        }
    }

    fun moderateUpdateRequest(
        request: ApkUpdateRequest,
        approve: Boolean,
        reason: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.moderateApkUpdateRequest(request, approve, reason).fold(
                onSuccess = {
                    _messages.tryEmit(
                        if (approve) "${request.appName} updated live to v${request.newVersionName}."
                        else "Update ${request.newVersionName} for ${request.appName} rejected."
                    )
                    onDone(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Update moderation failed.")
                    onDone(false)
                }
            )
        }
    }

    fun moderateApp(
        app: ApplicationListing,
        status: AppStatus,
        reason: String = "",
        featured: Boolean = app.featured,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.moderateApplication(app, status, reason, featured).fold(
                onSuccess = {
                    _messages.tryEmit("${app.name} marked as ${status.label}.")
                    onDone(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Moderation action failed.")
                    onDone(false)
                }
            )
        }
    }

    fun seedDefaultCategories() {
        viewModelScope.launch {
            repository.seedDefaultCategories().fold(
                onSuccess = { _messages.tryEmit("All 17 marketplace categories synced to Firestore.") },
                onFailure = { err -> _messages.tryEmit(err.localizedMessage ?: "Failed to seed categories.") }
            )
        }
    }

    fun saveCategory(category: AppCategory) {
        viewModelScope.launch {
            repository.upsertCategory(category).fold(
                onSuccess = { _messages.tryEmit("Category '${category.name}' saved.") },
                onFailure = { err -> _messages.tryEmit(err.localizedMessage ?: "Failed to save category.") }
            )
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId).fold(
                onSuccess = { _messages.tryEmit("Category deleted.") },
                onFailure = { err -> _messages.tryEmit(err.localizedMessage ?: "Failed to delete category.") }
            )
        }
    }

    fun toggleUserSuspension(user: UserProfile) {
        viewModelScope.launch {
            repository.updateUserAccountByAdmin(user.userId, !user.suspended, user.verifiedBadge).fold(
                onSuccess = {
                    _messages.tryEmit(
                        if (!user.suspended) "${user.username} suspended." else "${user.username} reinstated."
                    )
                },
                onFailure = { err -> _messages.tryEmit(err.localizedMessage ?: "User update failed.") }
            )
        }
    }

    fun toggleUserVerifiedBadge(user: UserProfile) {
        viewModelScope.launch {
            repository.updateUserAccountByAdmin(user.userId, user.suspended, !user.verifiedBadge).fold(
                onSuccess = {
                    _messages.tryEmit(
                        if (!user.verifiedBadge) "${user.username} granted Verified badge." else "Verified badge removed."
                    )
                },
                onFailure = { err -> _messages.tryEmit(err.localizedMessage ?: "Badge update failed.") }
            )
        }
    }

    fun resolveReport(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            repository.resolveReport(reportId, status, note).fold(
                onSuccess = { _messages.tryEmit("Report marked $status.") },
                onFailure = { err -> _messages.tryEmit(err.localizedMessage ?: "Failed to update report.") }
            )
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
