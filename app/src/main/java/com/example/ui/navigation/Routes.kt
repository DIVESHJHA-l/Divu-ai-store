package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    // 1. Splash Screen
    @Serializable data object Splash : AppRoute
    // 2. Onboarding
    @Serializable data object Onboarding : AppRoute
    // 3. Google Sign-In & Cloud Profile @username setup
    @Serializable data object Login : AppRoute
    // 4. Home
    @Serializable data object Home : AppRoute
    // 5. Categories
    @Serializable data object Categories : AppRoute
    // 6. Search (Apps & Usernames)
    @Serializable data class Search(val initialCategory: String? = null) : AppRoute
    // 7. Uploader / Creator Public Profile & Uploaded APKs
    @Serializable data class UploaderProfile(val userId: String, val username: String = "") : AppRoute
    // 8. Application Details
    @Serializable data class AppDetails(val appId: String) : AppRoute
    // 9. Screenshot Viewer
    @Serializable data class ScreenshotViewer(val appId: String, val initialIndex: Int = 0) : AppRoute
    // 10. APK Upload
    @Serializable data object Upload : AppRoute
    // 11. Upload Preview
    @Serializable data object UploadPreview : AppRoute
    // 12. Upload Progress
    @Serializable data object UploadProgress : AppRoute
    // 13. My Uploads
    @Serializable data object MyUploads : AppRoute
    // 13B. Uploader APK Update Submission
    @Serializable data class UpdateApk(val appId: String) : AppRoute
    // 14. Download Manager
    @Serializable data object DownloadManager : AppRoute
    // 15. Download History
    @Serializable data object DownloadHistory : AppRoute
    // 16. User Profile
    @Serializable data object Profile : AppRoute
    // 17. Edit Profile
    @Serializable data object EditProfile : AppRoute
    // 18. Ratings and Reviews
    @Serializable data class Reviews(val appId: String) : AppRoute
    // 19. Report Application
    @Serializable data class ReportApp(val appId: String) : AppRoute
    // 20. Notifications
    @Serializable data object Notifications : AppRoute
    // 21. Admin Dashboard
    @Serializable data object AdminDashboard : AppRoute
    // 22. Admin Review Screen
    @Serializable data class AdminReview(val appId: String) : AppRoute
    // 22B. Admin APK Update Request Review Screen
    @Serializable data class AdminUpdateReview(val requestId: String) : AppRoute
    // 23. Settings
    @Serializable data object Settings : AppRoute
    // 24. About divu स्टोर्स
    @Serializable data object About : AppRoute
}
