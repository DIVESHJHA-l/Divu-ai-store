package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MarketplaceRepository
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.model.AppCategory
import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.MarketplaceConstants
import com.example.model.ReportItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: MarketplaceRepository
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    val allAppsState: StateFlow<UiState<List<ApplicationListing>>> =
        repository.observeAllApplicationsForAdmin()
            .map<List<ApplicationListing>, UiState<List<ApplicationListing>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrThrow(error)
                emit(UiState.Error(root.unwrapFirestoreMessage("Admin access required to load all submissions.")))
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
