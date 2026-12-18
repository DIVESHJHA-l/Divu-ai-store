package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.model.AdminSettings
import com.example.model.ApkUpdateRequest
import com.example.model.AppCategory
import com.example.model.AppReview
import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.DownloadRecord
import com.example.model.MarketplaceConstants
import com.example.model.NotificationType
import com.example.model.PublicCreator
import com.example.model.ReportItem
import com.example.model.UpdateApprovalStatus
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val profileMutex = Mutex()
    private val registrationInProgress = MutableStateFlow(false)

    fun setRegistrationInProgress(inProgress: Boolean) {
        registrationInProgress.value = inProgress
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please log in to continue.")

    // --- PUBLIC MARKETPLACE STREAMS (No PII; aligned with status == 'approved') ---

    fun observeApprovedApplications(limitCount: Long = 50L): Flow<List<ApplicationListing>> =
        db.collection("applications")
            .whereEqualTo("status", AppStatus.APPROVED.raw)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ApplicationListing::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "applications")
            }

    fun observeApplicationById(appId: String): Flow<ApplicationListing?> =
        db.collection("applications").document(appId)
            .snapshots()
            .map { snap ->
                snap.toObject(
                    ApplicationListing::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.GET, "applications/$appId")
            }

    fun observeCategories(): Flow<List<AppCategory>> =
        db.collection("categories")
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(
                    AppCategory::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (list.isEmpty()) MarketplaceConstants.DEFAULT_CATEGORIES else list
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "categories")
            }

    fun observeReviewsForApp(appId: String): Flow<List<AppReview>> =
        db.collection("reviews")
            .whereEqualTo("appId", appId)
            .whereEqualTo("status", "visible")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AppReview::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "reviews")
            }

    fun observeGlobalSettings(): Flow<AdminSettings> =
        db.collection("admin_settings").document("global")
            .snapshots()
            .map { snap ->
                snap.toObject(
                    AdminSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: AdminSettings()
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.GET, "admin_settings/global")
            }

    fun observePublicCreators(limitCount: Long = 150L): Flow<List<PublicCreator>> =
        db.collection("usernames")
            .whereEqualTo("suspended", false)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PublicCreator::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.uploadedCount }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "usernames")
            }

    fun observePublicCreator(userId: String, username: String = ""): Flow<PublicCreator?> {
        val cleanLower = username.trim().removePrefix("@").lowercase()
        return if (cleanLower.matches(USERNAME_LOWER_REGEX)) {
            db.collection("usernames").document(cleanLower)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        PublicCreator::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logAndRethrowIfNeeded(error, OperationType.GET, "usernames/$cleanLower")
                }
        } else {
            db.collection("usernames")
                .whereEqualTo("userId", userId)
                .limit(1)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicCreator::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).firstOrNull()
                }
                .catch { error ->
                    logAndRethrowIfNeeded(error, OperationType.LIST, "usernames")
                }
        }
    }

    // --- AUTH-GATED USER STREAMS ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (auth.currentUser?.uid == userId) {
                    logAndRethrowIfNeeded(error, OperationType.GET, "users/$userId")
                } else {
                    throw error
                }
            }

    fun observeMyUploads(userId: String): Flow<List<ApplicationListing>> =
        db.collection("applications")
            .whereEqualTo("uploaderId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ApplicationListing::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (auth.currentUser?.uid == userId) {
                    logAndRethrowIfNeeded(error, OperationType.LIST, "applications")
                } else {
                    throw error
                }
            }

    fun observeUserNotifications(userId: String): Flow<List<UserNotification>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (auth.currentUser?.uid == userId) {
                    logAndRethrowIfNeeded(error, OperationType.LIST, "users/$userId/notifications")
                } else {
                    throw error
                }
            }

    fun observeUserCloudDownloads(userId: String): Flow<List<DownloadRecord>> =
        db.collection("users").document(userId).collection("downloads")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    DownloadRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (auth.currentUser?.uid == userId) {
                    logAndRethrowIfNeeded(error, OperationType.LIST, "users/$userId/downloads")
                } else {
                    throw error
                }
            }

    // --- ADMIN STREAMS ---

    fun observeAllApplicationsForAdmin(): Flow<List<ApplicationListing>> =
        db.collection("applications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ApplicationListing::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "applications")
            }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "users")
            }

    fun observeAllReportsForAdmin(): Flow<List<ReportItem>> =
        db.collection("reports")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ReportItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "reports")
            }

    fun observeMyUpdateRequests(userId: String): Flow<List<ApkUpdateRequest>> =
        db.collection("apk_update_requests")
            .whereEqualTo("uploaderId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ApkUpdateRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (auth.currentUser?.uid == userId) {
                    logAndRethrowIfNeeded(error, OperationType.LIST, "apk_update_requests")
                } else {
                    throw error
                }
            }

    fun observeAllUpdateRequestsForAdmin(): Flow<List<ApkUpdateRequest>> =
        db.collection("apk_update_requests")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ApkUpdateRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareBy<ApkUpdateRequest> {
                        if (it.approvalStatus == UpdateApprovalStatus.PENDING) 0 else 1
                    }.thenByDescending { it.createdAt?.seconds ?: 0L }
                )
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "apk_update_requests")
            }

    fun observeUpdateRequestById(requestId: String): Flow<ApkUpdateRequest?> =
        db.collection("apk_update_requests").document(requestId)
            .snapshots()
            .map { snap ->
                snap.toObject(
                    ApkUpdateRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.GET, "apk_update_requests/$requestId")
            }

    // --- AUTH & PROFILE MUTATIONS ---

    fun normalizeUsername(raw: String): String =
        raw.trim().removePrefix("@")

    fun isValidUsernameFormat(raw: String): Boolean =
        normalizeUsername(raw).matches(USERNAME_REGEX)

    suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> {
        val clean = normalizeUsername(rawUsername)
        val lower = clean.lowercase()
        if (!lower.matches(USERNAME_LOWER_REGEX)) {
            return Result.failure(
                IllegalArgumentException("Username must be 3–30 chars (letters, numbers, underscore).")
            )
        }
        return try {
            val exists = db.collection("usernames").document(lower).get().await().exists()
            Result.success(!exists)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$lower")
            Result.failure(e)
        }
    }

    suspend fun createProfileWithUniqueUsername(
        firebaseUser: FirebaseUser,
        displayName: String,
        username: String,
        profileCompleted: Boolean = true
    ): Result<UserProfile> {
        val uid = firebaseUser.uid
        val cleanName = displayName.trim()
        val cleanUsername = normalizeUsername(username)
        val usernameLower = cleanUsername.lowercase()
        val userDocRef = db.collection("users").document(uid)
        val usernameDocRef = db.collection("usernames").document(usernameLower)

        return try {
            require(cleanName.length in 2..60) { "Name must be 2 to 60 characters." }
            require(cleanUsername.matches(USERNAME_REGEX)) {
                "Username must be 3–30 chars using letters, numbers, or _."
            }
            val email = firebaseUser.email ?: ""
            require(email.length >= 3) { "Valid email address is required." }

            profileMutex.withLock {
                db.runTransaction { tx ->
                    // All reads MUST precede all writes in Firestore transactions
                    val existingUser = tx.get(userDocRef)
                    val existingHandle = tx.get(usernameDocRef)
                    if (existingHandle.exists() && existingHandle.getString("userId") != uid) {
                        throw IllegalStateException("Username @$cleanUsername is already taken. Please choose another.")
                    }

                    val existingVerified = existingUser.getBoolean("verifiedBadge") ?: false
                    val existingSuspended = existingUser.getBoolean("suspended") ?: false
                    val existingUploads = existingUser.getLong("uploadedCount") ?: 0L
                    val photoUrl = (firebaseUser.photoUrl?.toString() ?: "")
                        .ifBlank { existingUser.getString("photoUrl") ?: "" }

                    if (existingUser.exists()) {
                        tx.update(
                            userDocRef,
                            mapOf(
                                "displayName" to cleanName,
                                "username" to cleanUsername,
                                "usernameLower" to usernameLower,
                                "profileCompleted" to profileCompleted,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val userPayload = mapOf(
                            "userId" to uid,
                            "displayName" to cleanName,
                            "username" to cleanUsername,
                            "usernameLower" to usernameLower,
                            "email" to email,
                            "photoUrl" to photoUrl,
                            "developerBio" to "",
                            "profileCompleted" to profileCompleted,
                            "verifiedBadge" to false,
                            "suspended" to false,
                            "role" to "user",
                            "savedAppIds" to emptyList<String>(),
                            "totalDownloads" to 0L,
                            "uploadedCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.set(userDocRef, userPayload)
                    }

                    if (existingHandle.exists()) {
                        tx.update(
                            usernameDocRef,
                            mapOf(
                                "username" to cleanUsername,
                                "displayName" to cleanName,
                                "photoUrl" to photoUrl,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val creatorPayload = mapOf(
                            "userId" to uid,
                            "username" to cleanUsername,
                            "usernameLower" to usernameLower,
                            "displayName" to cleanName,
                            "photoUrl" to photoUrl,
                            "developerBio" to "",
                            "verifiedBadge" to existingVerified,
                            "suspended" to existingSuspended,
                            "uploadedCount" to existingUploads,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.set(usernameDocRef, creatorPayload)
                    }
                    null
                }.await()
            }

            val created = userDocRef.get().await().toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(
                userId = uid,
                displayName = cleanName,
                username = cleanUsername,
                usernameLower = usernameLower,
                email = email,
                profileCompleted = profileCompleted
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfileExists(firebaseUser: FirebaseUser): Result<UserProfile> {
        val uid = firebaseUser.uid
        val fallbackDisplayName = firebaseUser.displayName?.trim()?.take(60)?.takeIf { it.length >= 2 }
            ?: firebaseUser.email?.substringBefore('@')?.trim()?.take(30)?.takeIf { it.length >= 2 }
            ?: "Publisher"
        val emailSlug = (firebaseUser.email?.substringBefore('@') ?: "user")
            .lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .take(18)
            .trim('_')
            .ifBlank { "user" }
        val fallbackUsername = "${emailSlug}_${uid.take(6).lowercase()}".take(30)
        val resolvedEmail = firebaseUser.email?.trim()?.takeIf { it.length >= 3 }
            ?: firebaseUser.providerData.firstNotNullOfOrNull { it.email?.trim()?.takeIf { e -> e.length >= 3 } }
            ?: "${uid.take(12)}@users.divustores.app"
        val photoUrl = firebaseUser.photoUrl?.toString()?.take(1000) ?: ""

        val userDocRef = db.collection("users").document(uid)

        return try {
            val existing = userDocRef.get().await()
            if (existing.exists()) {
                val profile = existing.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (profile != null) return Result.success(profile)
            }

            val usernameLower = fallbackUsername.lowercase()
            val usernameDocRef = db.collection("usernames").document(usernameLower)

            runCatching {
                db.runTransaction { tx ->
                    val existingUserTx = tx.get(userDocRef)
                    if (existingUserTx.exists()) return@runTransaction null
                    val existingHandle = tx.get(usernameDocRef)
                    val safeUsername = if (existingHandle.exists() && existingHandle.getString("userId") != uid) {
                        "u_${uid.take(16).lowercase()}"
                    } else {
                        fallbackUsername
                    }
                    val safeLower = safeUsername.lowercase()
                    val targetHandleRef = db.collection("usernames").document(safeLower)

                    tx.set(
                        userDocRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to fallbackDisplayName,
                            "username" to safeUsername,
                            "usernameLower" to safeLower,
                            "email" to resolvedEmail,
                            "photoUrl" to photoUrl,
                            "developerBio" to "",
                            "profileCompleted" to false,
                            "verifiedBadge" to false,
                            "suspended" to false,
                            "role" to "user",
                            "savedAppIds" to emptyList<String>(),
                            "totalDownloads" to 0L,
                            "uploadedCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (!existingHandle.exists() || safeUsername != fallbackUsername) {
                        tx.set(
                            targetHandleRef,
                            mapOf(
                                "userId" to uid,
                                "username" to safeUsername,
                                "usernameLower" to safeLower,
                                "displayName" to fallbackDisplayName,
                                "photoUrl" to photoUrl,
                                "developerBio" to "",
                                "verifiedBadge" to false,
                                "suspended" to false,
                                "uploadedCount" to 0L,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            }

            val freshSnap = userDocRef.get().await()
            val profile = freshSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    userId = uid,
                    displayName = fallbackDisplayName,
                    username = fallbackUsername,
                    usernameLower = usernameLower,
                    email = resolvedEmail,
                    photoUrl = photoUrl,
                    profileCompleted = false
                )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.success(
                UserProfile(
                    userId = uid,
                    displayName = fallbackDisplayName,
                    username = fallbackUsername,
                    usernameLower = fallbackUsername.lowercase(),
                    email = resolvedEmail,
                    photoUrl = photoUrl,
                    profileCompleted = false
                )
            )
        }
    }

    suspend fun checkAdminPrivilege(firebaseUser: FirebaseUser?): Boolean {
        if (firebaseUser == null) return false
        if (firebaseUser.isEmailVerified &&
            firebaseUser.email.equals(MarketplaceConstants.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
        ) {
            return true
        }
        return try {
            db.collection("admins").document(firebaseUser.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        username: String,
        developerBio: String,
        photoUrl: String?,
        previousUsernameLower: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val docPath = "users/${uid ?: "unauth"}"
        return try {
            val authedUid = requireUserId()
            val cleanName = displayName.trim()
            val cleanUsername = normalizeUsername(username)
            val newLower = cleanUsername.lowercase()
            val oldLower = previousUsernameLower.trim().lowercase()

            require(cleanName.length in 2..60) { "Name must be 2 to 60 characters." }
            require(cleanUsername.matches(USERNAME_REGEX)) {
                "Username must be 3–30 chars (letters, numbers, or _)."
            }
            require(developerBio.trim().length <= 300) { "Bio cannot exceed 300 characters." }

            val userRef = db.collection("users").document(authedUid)
            val newCreatorRef = db.collection("usernames").document(newLower)
            val oldCreatorRef = if (oldLower.isNotBlank() && oldLower != newLower) {
                db.collection("usernames").document(oldLower)
            } else null

            profileMutex.withLock {
                db.runTransaction { tx ->
                    // Execute ALL reads before ANY writes
                    val userSnap = tx.get(userRef)
                    val targetSnap = tx.get(newCreatorRef)
                    val oldSnap = if (oldCreatorRef != null) tx.get(oldCreatorRef) else null

                    val existingVerified = userSnap.getBoolean("verifiedBadge") ?: false
                    val existingSuspended = userSnap.getBoolean("suspended") ?: false
                    val existingUploads = userSnap.getLong("uploadedCount") ?: 0L
                    val existingPhoto = userSnap.getString("photoUrl") ?: ""
                    val resolvedPhoto = if (!photoUrl.isNullOrBlank()) photoUrl else existingPhoto

                    if (targetSnap.exists() && targetSnap.getString("userId") != authedUid) {
                        throw IllegalStateException("Username @$cleanUsername is already taken.")
                    }

                    if (targetSnap.exists()) {
                        tx.update(
                            newCreatorRef,
                            mapOf(
                                "username" to cleanUsername,
                                "displayName" to cleanName,
                                "photoUrl" to resolvedPhoto,
                                "developerBio" to developerBio.trim(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            newCreatorRef,
                            mapOf(
                                "userId" to authedUid,
                                "username" to cleanUsername,
                                "usernameLower" to newLower,
                                "displayName" to cleanName,
                                "photoUrl" to resolvedPhoto,
                                "developerBio" to developerBio.trim(),
                                "verifiedBadge" to existingVerified,
                                "suspended" to existingSuspended,
                                "uploadedCount" to existingUploads,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    if (oldCreatorRef != null && oldSnap != null &&
                        oldSnap.exists() && oldSnap.getString("userId") == authedUid
                    ) {
                        tx.delete(oldCreatorRef)
                    }

                    if (userSnap.exists()) {
                        val userUpdates = mutableMapOf<String, Any>(
                            "displayName" to cleanName,
                            "username" to cleanUsername,
                            "usernameLower" to newLower,
                            "developerBio" to developerBio.trim(),
                            "profileCompleted" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (!photoUrl.isNullOrBlank()) {
                            userUpdates["photoUrl"] = photoUrl
                        }
                        tx.update(userRef, userUpdates)
                    } else {
                        val email = auth.currentUser?.email?.takeIf { it.length >= 3 }
                            ?: throw IllegalStateException("Email address is missing on user account.")
                        tx.set(
                            userRef,
                            mapOf(
                                "userId" to authedUid,
                                "displayName" to cleanName,
                                "username" to cleanUsername,
                                "usernameLower" to newLower,
                                "email" to email,
                                "photoUrl" to resolvedPhoto,
                                "developerBio" to developerBio.trim(),
                                "profileCompleted" to true,
                                "verifiedBadge" to false,
                                "suspended" to false,
                                "role" to "user",
                                "savedAppIds" to emptyList<String>(),
                                "totalDownloads" to 0L,
                                "uploadedCount" to 0L,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSaveApp(appId: String, currentSaved: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid
        val docPath = "users/${uid ?: "unauth"}"
        return try {
            val authedUid = requireUserId()
            val updated = if (appId in currentSaved) {
                currentSaved.filterNot { it == appId }
            } else {
                (currentSaved + appId).take(100)
            }
            db.collection("users").document(authedUid).update(
                mapOf(
                    "savedAppIds" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- APPLICATION UPLOAD & SUBMISSION ---

    suspend fun submitApplicationForReview(listing: ApplicationListing): Result<String> {
        val uid = auth.currentUser?.uid
        val docId = listing.id.takeIf { it.isNotBlank() } ?: "app_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docPath = "applications/$docId"
        return try {
            val authedUid = requireUserId()
            val cleanName = listing.name.trim().take(60)
            val cleanShort = listing.shortDescription.trim().take(160)
            val cleanFull = listing.fullDescription.trim().take(4000)
            val cleanDev = listing.developerName.trim().take(80)
            val cleanVer = listing.versionName.trim().ifBlank { "1.0.0" }.take(40)
            val cleanWhatsNew = listing.whatsNew.trim().take(1500)
            val cleanCategory = listing.category.trim().ifBlank { "Other" }.take(60)
            val cleanMinAndroid = listing.minAndroidVersion.trim().ifBlank { "8.0" }.take(40)
            val safeMinSdk = listing.minSdk.coerceIn(21L, 40L)

            require(cleanName.length in 2..60) { "App name must be 2–60 characters." }
            require(cleanShort.length in 5..160) { "Short description must be 5–160 characters." }
            require(cleanFull.length in 10..4000) { "Full description must be 10–4000 characters." }
            require(cleanDev.length in 2..80) { "Developer name must be 2–80 characters." }
            require(listing.apkSha256.length == 64) { "Invalid APK SHA-256 digest." }
            require(listing.appSizeBytes in 1L..MarketplaceConstants.MAX_APK_BYTES) { "APK size must be between 1 B and 150 MB." }

            val isAdminUser = checkAdminPrivilege(auth.currentUser)
            val initialStatus = if (isAdminUser) AppStatus.APPROVED.raw else AppStatus.PENDING.raw

            val cleanUploaderName = listing.uploaderName.trim().let {
                if (it.length < 2) "Developer" else it.take(60)
            }
            val payload = mapOf(
                "uploaderId" to authedUid,
                "uploaderName" to cleanUploaderName,
                "uploaderUsername" to listing.uploaderUsername.trim().take(40),
                "name" to cleanName,
                "packageName" to listing.packageName.trim(),
                "shortDescription" to cleanShort,
                "fullDescription" to cleanFull,
                "category" to cleanCategory,
                "versionName" to cleanVer,
                "versionCode" to listing.versionCode.coerceAtLeast(1L),
                "whatsNew" to cleanWhatsNew,
                "developerName" to cleanDev,
                "appSizeBytes" to listing.appSizeBytes,
                "minAndroidVersion" to cleanMinAndroid,
                "minSdk" to safeMinSdk,
                "iconUrl" to listing.iconUrl.take(1000),
                "screenshotUrls" to listing.screenshotUrls.take(6),
                "apkUrl" to listing.apkUrl.take(1200),
                "apkSha256" to listing.apkSha256,
                "signingCertSha256" to listing.signingCertSha256.take(300),
                "securityCheckSummary" to listing.securityCheckSummary.take(500),
                "status" to initialStatus,
                "featured" to false,
                "trendingScore" to 0L,
                "downloadCount" to 0L,
                "averageRating" to 0.0,
                "reviewCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("applications").document(docId).set(payload).await()

            // Best-effort increment uploadedCount on user & creator index
            try {
                db.collection("users").document(authedUid)
                    .update(
                        mapOf(
                            "uploadedCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                val lower = listing.uploaderUsername.trim().lowercase()
                if (lower.matches(USERNAME_LOWER_REGEX)) {
                    db.collection("usernames").document(lower)
                        .update(
                            mapOf(
                                "uploadedCount" to FieldValue.increment(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            } catch (_: Exception) {
                // Non-fatal counter increment
            }

            // Best-effort upload notification for uploader
            try {
                val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val notifTitle = (if (isAdminUser) {
                    "Published Live: $cleanName"
                } else {
                    "Upload Submitted: $cleanName"
                }).take(120)
                val notifBody = (if (isAdminUser) {
                    "Your APK ($cleanVer) is live in the divu स्टोर्स catalog."
                } else {
                    "Your APK ($cleanVer) is now Pending Review by our moderation team."
                }).take(500)
                val notifType = if (isAdminUser) {
                    NotificationType.APP_APPROVED.raw
                } else {
                    NotificationType.UPLOAD_SUBMITTED.raw
                }
                db.collection("users").document(authedUid)
                    .collection("notifications").document(notifId)
                    .set(
                        mapOf(
                            "userId" to authedUid,
                            "title" to notifTitle,
                            "body" to notifBody,
                            "type" to notifType,
                            "relatedAppId" to docId,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (_: Exception) {
                // Non-fatal notification log
            }

            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- APK UPDATE REQUESTS & ADMIN RE-APPROVAL ---

    suspend fun hasPendingUpdateForApp(appId: String, userId: String): Boolean {
        return try {
            val snap = db.collection("apk_update_requests")
                .whereEqualTo("uploaderId", userId)
                .get()
                .await()
            snap.toObjects(ApkUpdateRequest::class.java).any {
                it.appId == appId && it.approvalStatus == UpdateApprovalStatus.PENDING
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun submitApkUpdateRequest(request: ApkUpdateRequest): Result<String> {
        val reqId = request.id.takeIf { it.isNotBlank() }
            ?: "upd_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val reqPath = "apk_update_requests/$reqId"
        return try {
            val authedUid = requireUserId()
            val appRef = db.collection("applications").document(request.appId)
            val parentSnap = appRef.get().await()
            val parentApp = parentSnap.toObject(
                ApplicationListing::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: throw IllegalStateException("Original application listing no longer exists.")

            require(parentApp.uploaderId == authedUid) {
                "Unauthorized: Only the original uploader can update this APK."
            }
            require(parentApp.appStatus == AppStatus.APPROVED) {
                "Updates can only be submitted for approved applications."
            }
            require(!hasPendingUpdateForApp(parentApp.id, authedUid)) {
                "An update is already pending admin review for ${parentApp.name}."
            }
            require(request.packageName == parentApp.packageName) {
                "Package name mismatch: expected ${parentApp.packageName}."
            }
            if (parentApp.signingCertSha256.isNotBlank()) {
                val expectedCerts = parentApp.signingCertSha256.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
                val actualCerts = request.signingCertSha256.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
                require(expectedCerts.intersect(actualCerts).isNotEmpty()) {
                    "Signing certificate mismatch with the currently approved APK."
                }
            }
            val cleanNewVerName = request.newVersionName.trim().take(40)
            val cleanNotes = request.updateNotes.trim().take(1500)
            require(cleanNewVerName.isNotEmpty()) { "New Version Name is required." }
            require(request.newVersionCode > parentApp.versionCode) {
                "New Version Code (${request.newVersionCode}) must be higher than current approved version (${parentApp.versionCode})."
            }
            require(cleanNotes.length >= 3) { "What's New / Update Notes must be at least 3 characters." }
            require(request.apkUrl.trim().length in 1..1200) { "Uploaded APK path is invalid." }
            require(request.apkSha256.length == 64) { "Invalid APK SHA-256 checksum." }
            require(request.appSizeBytes in 1L..MarketplaceConstants.MAX_APK_BYTES) {
                "APK size must be between 1 B and 150 MB."
            }

            val userSnap = runCatching { db.collection("users").document(authedUid).get().await() }.getOrNull()
            val resolvedEmail = request.uploaderEmail.trim()
                .ifBlank { auth.currentUser?.email ?: userSnap?.getString("email") ?: "" }
                .take(200)

            val payload = mapOf(
                "appId" to parentApp.id,
                "appName" to parentApp.name.take(60),
                "packageName" to parentApp.packageName,
                "appIconUrl" to parentApp.iconUrl.take(1000),
                "uploaderId" to authedUid,
                "uploaderName" to (request.uploaderName.ifBlank { parentApp.uploaderName }).take(60),
                "uploaderUsername" to (request.uploaderUsername.ifBlank { parentApp.uploaderUsername }).take(40),
                "uploaderEmail" to resolvedEmail,
                "previousVersionName" to parentApp.versionName.take(40),
                "previousVersionCode" to parentApp.versionCode.coerceAtLeast(1L),
                "previousApkUrl" to parentApp.apkUrl.take(1200),
                "newVersionName" to cleanNewVerName,
                "newVersionCode" to request.newVersionCode,
                "apkUrl" to request.apkUrl.trim().take(1200),
                "apkSha256" to request.apkSha256,
                "appSizeBytes" to request.appSizeBytes,
                "minSdk" to request.minSdk.coerceIn(21L, 40L),
                "minAndroidVersion" to request.minAndroidVersion.ifBlank { parentApp.minAndroidVersion }.take(40),
                "signingCertSha256" to request.signingCertSha256.take(300),
                "securityCheckSummary" to request.securityCheckSummary.take(500),
                "updateNotes" to cleanNotes,
                "status" to UpdateApprovalStatus.PENDING.raw,
                "adminId" to "",
                "rejectionReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("apk_update_requests").document(reqId).set(payload).await()

            appRef.update(
                mapOf(
                    "latestUpdateStatus" to UpdateApprovalStatus.PENDING.raw,
                    "latestUpdateRejectionReason" to "",
                    "latestUpdateRequestId" to reqId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Best-effort notification to uploader
            try {
                val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                db.collection("users").document(authedUid)
                    .collection("notifications").document(notifId)
                    .set(
                        mapOf(
                            "userId" to authedUid,
                            "title" to "Update Submitted: ${parentApp.name}".take(120),
                            "body" to "Version $cleanNewVerName (Code ${request.newVersionCode}) is pending admin approval.".take(500),
                            "type" to NotificationType.APP_UPDATE.raw,
                            "relatedAppId" to parentApp.id,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (_: Exception) {
                // Non-fatal notification failure
            }

            Result.success(reqId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, reqPath)
            Result.failure(e)
        }
    }

    suspend fun moderateApkUpdateRequest(
        request: ApkUpdateRequest,
        approve: Boolean,
        rejectionReason: String = ""
    ): Result<Unit> {
        val reqPath = "apk_update_requests/${request.id}"
        return try {
            val adminUid = requireUserId()
            if (!checkAdminPrivilege(auth.currentUser)) {
                throw SecurityException("Administrator privileges required to review APK updates.")
            }
            val cleanReason = rejectionReason.trim()
                .ifBlank { "Update did not meet marketplace verification requirements." }
                .take(500)

            val reqRef = db.collection("apk_update_requests").document(request.id)
            val appRef = db.collection("applications").document(request.appId)

            reqRef.update(
                mapOf(
                    "status" to if (approve) UpdateApprovalStatus.APPROVED.raw else UpdateApprovalStatus.REJECTED.raw,
                    "adminId" to adminUid,
                    "adminReviewedAt" to FieldValue.serverTimestamp(),
                    "rejectionReason" to if (approve) "" else cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (approve) {
                appRef.update(
                    mapOf(
                        "apkUrl" to request.apkUrl.take(1200),
                        "apkSha256" to request.apkSha256,
                        "appSizeBytes" to request.appSizeBytes.coerceAtLeast(1L),
                        "versionName" to request.newVersionName.take(40),
                        "versionCode" to request.newVersionCode,
                        "whatsNew" to request.updateNotes.take(1500),
                        "minSdk" to request.minSdk.coerceIn(21L, 40L),
                        "minAndroidVersion" to request.minAndroidVersion.ifBlank { "8.0" }.take(40),
                        "signingCertSha256" to request.signingCertSha256.take(300),
                        "securityCheckSummary" to request.securityCheckSummary.take(500),
                        "latestUpdateStatus" to UpdateApprovalStatus.APPROVED.raw,
                        "latestUpdateRejectionReason" to "",
                        "latestUpdateRequestId" to request.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Strictly AFTER new APK is approved & activated: clean up old chunked APK package if distinct
                if (request.previousApkUrl.startsWith("firestore-apk://") && request.previousApkUrl != request.apkUrl) {
                    val oldPackageId = request.previousApkUrl.removePrefix("firestore-apk://").trim()
                    if (oldPackageId.isNotBlank()) {
                        runCatching { deleteChunkedApkPackage(oldPackageId) }
                    }
                }
            } else {
                // Reject: preserve old approved APK, version, and listing completely intact
                appRef.update(
                    mapOf(
                        "latestUpdateStatus" to UpdateApprovalStatus.REJECTED.raw,
                        "latestUpdateRejectionReason" to cleanReason,
                        "latestUpdateRequestId" to request.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Notify uploader of update review outcome
            try {
                val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                db.collection("users").document(request.uploaderId)
                    .collection("notifications").document(notifId)
                    .set(
                        mapOf(
                            "userId" to request.uploaderId,
                            "title" to (
                                if (approve) "Update Approved: ${request.appName}"
                                else "Update Rejected: ${request.appName}"
                                ).take(120),
                            "body" to (
                                if (approve) "Version ${request.newVersionName} (Code ${request.newVersionCode}) is now live on divu स्टोर्स!"
                                else "Update ${request.newVersionName} was rejected: $cleanReason"
                                ).take(500),
                            "type" to if (approve) NotificationType.APP_UPDATE.raw else NotificationType.APP_REJECTED.raw,
                            "relatedAppId" to request.appId,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (_: Exception) {
                // Non-fatal notification failure
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }

    private suspend fun deleteChunkedApkPackage(packageAppId: String) {
        val pkgRef = db.collection("apk_packages").document(packageAppId)
        val chunks = pkgRef.collection("chunks").get().await()
        for (doc in chunks.documents) {
            doc.reference.delete().await()
        }
        pkgRef.delete().await()
    }

    // --- DOWNLOAD RECORDING ---

    suspend fun recordDownloadToCloud(
        app: ApplicationListing,
        sha256: String,
        verified: Boolean,
        localFilePath: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val dlId = "dl_${app.id}_${System.currentTimeMillis()}"
        val dlPath = "users/$uid/downloads/$dlId"
        return try {
            if (!app.demoListing && app.status == AppStatus.APPROVED.raw) {
                db.collection("applications").document(app.id).update(
                    mapOf(
                        "downloadCount" to FieldValue.increment(1L),
                        "trendingScore" to FieldValue.increment(2L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            db.collection("users").document(uid).collection("downloads").document(dlId).set(
                mapOf(
                    "userId" to uid,
                    "appId" to app.id,
                    "appName" to app.name.take(80),
                    "packageName" to app.packageName.take(160),
                    "versionName" to app.versionName.take(40),
                    "versionCode" to app.versionCode.coerceAtLeast(1L),
                    "appSizeBytes" to app.appSizeBytes.coerceAtLeast(1L),
                    "sha256" to sha256.padEnd(64, '0').take(64),
                    "verified" to verified,
                    "localFilePath" to localFilePath.take(500),
                    "status" to "completed",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, dlPath)
            Result.failure(e)
        }
    }

    // --- REVIEWS & REPORTS ---

    suspend fun submitOrUpdateReview(
        appId: String,
        username: String,
        userPhotoUrl: String,
        rating: Int,
        comment: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val reviewId = "${appId}_${uid ?: "unauth"}"
        val reviewPath = "reviews/$reviewId"
        return try {
            val authedUid = requireUserId()
            val cleanComment = comment.trim()
            require(rating in 1..5) { "Rating must be 1 to 5 stars." }
            require(cleanComment.length in 3..1500) { "Review comment must be 3 to 1500 characters." }

            val docRef = db.collection("reviews").document(reviewId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "username" to username.trim().ifBlank { "User" },
                        "userPhotoUrl" to userPhotoUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "appId" to appId,
                        "userId" to authedUid,
                        "username" to username.trim().ifBlank { "User" },
                        "userPhotoUrl" to userPhotoUrl,
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "status" to "visible",
                        "reportCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Recompute average rating and review count for approved application
            try {
                val appSnap = db.collection("applications").document(appId).get().await()
                if (appSnap.getString("status") == AppStatus.APPROVED.raw) {
                    val allVisible = db.collection("reviews")
                        .whereEqualTo("appId", appId)
                        .whereEqualTo("status", "visible")
                        .get()
                        .await()
                        .toObjects(AppReview::class.java)
                    val count = allVisible.size.toLong()
                    val avg = if (count > 0L) {
                        allVisible.sumOf { it.rating }.toDouble() / count.toDouble()
                    } else 0.0

                    db.collection("applications").document(appId).update(
                        mapOf(
                            "averageRating" to avg,
                            "reviewCount" to count,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
                // Non-fatal rating aggregation failure
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reviewPath)
            Result.failure(e)
        }
    }

    suspend fun flagReview(review: AppReview): Result<Unit> {
        val path = "reviews/${review.id}"
        return try {
            requireUserId()
            db.collection("reviews").document(review.id).update(
                mapOf(
                    "status" to "flagged",
                    "reportCount" to (review.reportCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        appId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "reports/$reportId"
        return try {
            val uid = requireUserId()
            require(details.trim().length in 5..1500) { "Details must be 5 to 1500 characters." }
            db.collection("reports").document(reportId).set(
                mapOf(
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "appId" to appId,
                    "reporterId" to uid,
                    "reason" to reason.trim(),
                    "details" to details.trim(),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("users").document(userId)
                .collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN MODERATION ACTIONS ---

    suspend fun moderateApplication(
        app: ApplicationListing,
        newStatus: AppStatus,
        rejectionReason: String = "",
        featured: Boolean = app.featured
    ): Result<Unit> {
        val path = "applications/${app.id}"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.raw,
                "featured" to featured,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (rejectionReason.isNotBlank()) {
                updates["rejectionReason"] = rejectionReason.trim()
            }
            db.collection("applications").document(app.id).update(updates).await()

            // Send notification to the app uploader
            val notifType = when (newStatus) {
                AppStatus.APPROVED -> NotificationType.APP_APPROVED
                AppStatus.REJECTED, AppStatus.BLOCKED, AppStatus.REMOVED -> NotificationType.APP_REJECTED
                AppStatus.PENDING -> NotificationType.UPLOAD_SUBMITTED
            }
            val notifTitle = when (newStatus) {
                AppStatus.APPROVED -> "Approved: ${app.name}"
                AppStatus.REJECTED -> "Rejected: ${app.name}"
                AppStatus.BLOCKED -> "Blocked: ${app.name}"
                AppStatus.REMOVED -> "Removed: ${app.name}"
                AppStatus.PENDING -> "Review Reopened: ${app.name}"
            }
            val notifBody = when (newStatus) {
                AppStatus.APPROVED -> "Your application is now live on divu स्टोर्स!"
                else -> rejectionReason.ifBlank { "Status updated to ${newStatus.label} by an administrator." }
            }
            val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("users").document(app.uploaderId)
                .collection("notifications").document(notifId)
                .set(
                    mapOf(
                        "userId" to app.uploaderId,
                        "title" to notifTitle.take(120),
                        "body" to notifBody.take(500),
                        "type" to notifType.raw,
                        "relatedAppId" to app.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCategory(category: AppCategory): Result<Unit> {
        val catId = category.id.takeIf { it.isNotBlank() }
            ?: "cat_${category.slug.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
        val path = "categories/$catId"
        return try {
            requireUserId()
            val ref = db.collection("categories").document(catId)
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(
                    mapOf(
                        "name" to category.name.trim(),
                        "slug" to category.slug.trim(),
                        "iconKey" to category.iconKey.trim(),
                        "description" to category.description.trim(),
                        "sortOrder" to category.sortOrder,
                        "active" to category.active,
                        "appCount" to category.appCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "name" to category.name.trim(),
                        "slug" to category.slug.trim(),
                        "iconKey" to category.iconKey.trim(),
                        "description" to category.description.trim(),
                        "sortOrder" to category.sortOrder,
                        "active" to category.active,
                        "appCount" to category.appCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            requireUserId()
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultCategories(): Result<Unit> {
        return try {
            requireUserId()
            for (cat in MarketplaceConstants.DEFAULT_CATEGORIES) {
                upsertCategory(cat).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserAccountByAdmin(
        targetUserId: String,
        suspended: Boolean,
        verifiedBadge: Boolean
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            val userRef = db.collection("users").document(targetUserId)
            val targetSnap = userRef.get().await()
            userRef.update(
                mapOf(
                    "suspended" to suspended,
                    "verifiedBadge" to verifiedBadge,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val usernameLower = targetSnap.getString("usernameLower")?.trim()?.lowercase()
                ?: targetSnap.getString("username")?.trim()?.lowercase()
            if (!usernameLower.isNullOrBlank() && usernameLower.matches(USERNAME_LOWER_REGEX)) {
                try {
                    db.collection("usernames").document(usernameLower).update(
                        mapOf(
                            "suspended" to suspended,
                            "verifiedBadge" to verifiedBadge,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                    // Best-effort sync to public creator index
                }
            }

            val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val msg = if (suspended) {
                "Your divu स्टोर्स publisher account has been suspended by moderation."
            } else if (verifiedBadge) {
                "Congratulations! Your account has been awarded the Verified Publisher badge."
            } else {
                "Your account status was updated by an administrator."
            }
            db.collection("users").document(targetUserId)
                .collection("notifications").document(notifId)
                .set(
                    mapOf(
                        "userId" to targetUserId,
                        "title" to "Account Status Update",
                        "body" to msg,
                        "type" to NotificationType.ACCOUNT_ALERT.raw,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveReport(reportId: String, status: String, resolutionNote: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "resolutionNote" to resolutionNote.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logAndRethrowIfNeeded(
        error: Throwable,
        operationType: OperationType,
        path: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        handleFirestoreError(firestoreError ?: error, operationType, path)
        throw error
    }

    companion object {
        val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,30}$")
        val USERNAME_LOWER_REGEX = Regex("^[a-z0-9_]{3,30}$")
    }
}
