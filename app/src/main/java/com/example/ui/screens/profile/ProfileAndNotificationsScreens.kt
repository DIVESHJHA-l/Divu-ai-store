package com.example.ui.screens.profile

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.model.ApplicationListing
import com.example.model.UiState
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.ui.components.ApkWorldLogo
import com.example.ui.components.AppListingCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.VerifiedPublisherBadge
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.util.ApkInstaller
import com.example.util.NotificationHelper

// 17. USER PROFILE SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    isSignedIn: Boolean,
    profile: UserProfile?,
    isAdmin: Boolean,
    savedApps: List<ApplicationListing>,
    uploadedCount: Int,
    downloadHistoryCount: Int,
    onSignInClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onMyUploadsClick: () -> Unit,
    onDownloadHistoryClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onAdminDashboardClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAboutClick: () -> Unit,
    onAppClick: (String) -> Unit,
    onLogoutClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                actions = {
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.testTag("profile_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isSignedIn || profile == null) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.AccountCircle,
                            title = "Guest Browsing Mode",
                            subtitle = "Sign in with Google to sync your @username profile, published APKs, reviews, and saved apps in Cloud Firestore across reinstalls.",
                            actionLabel = "Sign In with Google",
                            onActionClick = onSignInClick
                        )
                    }
                } else {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        modifier = Modifier.size(68.dp),
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        if (profile.photoUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = profile.photoUrl,
                                                contentDescription = profile.username,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.AccountCircle, contentDescription = null, tint = VioletGlow, modifier = Modifier.size(40.dp))
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.effectiveName,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (profile.username.isNotBlank()) {
                                            Text(
                                                text = "@${profile.username}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = VioletGlow
                                            )
                                        }
                                        if (profile.email.isNotBlank()) {
                                            Text(
                                                text = profile.email,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        VerifiedPublisherBadge(
                                            verified = profile.verifiedBadge || profile.canUploadApks,
                                            label = when {
                                                profile.verifiedBadge -> "Verified Publisher"
                                                profile.canUploadApks -> "Active Publisher"
                                                else -> "Profile Incomplete"
                                            }
                                        )
                                    }
                                    IconButton(
                                        onClick = onEditProfileClick,
                                        modifier = Modifier.testTag("profile_edit_button")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Profile")
                                    }
                                }

                                if (profile.developerBio.isNotBlank()) {
                                    Text(profile.developerBio, style = MaterialTheme.typography.bodyMedium)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    ProfileStat("Uploads", uploadedCount.toString())
                                    ProfileStat("Downloads", downloadHistoryCount.toString())
                                    ProfileStat("Saved", savedApps.size.toString())
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        item {
                            Button(
                                onClick = onAdminDashboardClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("profile_admin_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Admin Dashboard")
                            }
                        }
                    }

                    item {
                        ProfileMenuRow(Icons.Default.CloudUpload, "My Uploads", "Track pending, approved, and rejected APKs", onMyUploadsClick)
                    }
                    item {
                        ProfileMenuRow(Icons.Default.Notifications, "Notifications", "Review updates and account alerts", onNotificationsClick)
                    }
                }

                item {
                    ProfileMenuRow(Icons.Default.History, "Download History", "View SHA-256 verified APK downloads", onDownloadHistoryClick)
                }
                item {
                    ProfileMenuRow(Icons.Default.Settings, "Settings", "Theme mode, permissions, and demo preview", onSettingsClick)
                }
                item {
                    ProfileMenuRow(Icons.Default.Info, "About divu स्टोर्स", "Security model and version details", onAboutClick)
                }

                if (savedApps.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = VioletGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saved Applications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    items(savedApps, key = { it.id }) { app ->
                        AppListingCard(app = app, onClick = { onAppClick(app.id) })
                    }
                }

                if (isSignedIn) {
                    item {
                        OutlinedButton(
                            onClick = onLogoutClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("profile_logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CrimsonAlert)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Log Out", color = CrimsonAlert)
                        }
                    }
                }
            }
        }
    }
}

// 18. EDIT PROFILE SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    profile: UserProfile?,
    onSave: (
        displayName: String,
        username: String,
        bio: String,
        avatarUri: Uri?,
        previousUsernameLower: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    var displayName by remember(profile?.displayName, profile?.username) {
        mutableStateOf(profile?.effectiveName?.takeIf { it != "Publisher" } ?: "")
    }
    var username by remember(profile?.username) { mutableStateOf(profile?.username ?: "") }
    var bio by remember(profile?.developerBio) { mutableStateOf(profile?.developerBio ?: "") }
    var pickedAvatar by remember { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }

    val cleanUsername = username.trim().removePrefix("@")
    val usernameValid = Regex("^[a-zA-Z0-9_]{3,30}$").matches(cleanUsername)

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedAvatar = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .size(96.dp)
                    .clickable {
                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(2.dp, VioletPrimary)
            ) {
                val model: Any? = pickedAvatar ?: profile?.photoUrl?.takeIf { it.isNotBlank() }
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = "Profile Photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = VioletGlow, modifier = Modifier.size(54.dp))
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) {
                Text("Change Profile Photo")
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text("Full Name *") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_name")
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it.replace(" ", "").removePrefix("@").take(30) },
                label = { Text("Unique Username *") },
                prefix = { Text("@", color = VioletGlow) },
                leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null) },
                supportingText = {
                    Text("3–30 chars (letters, numbers, _). Users can search @$cleanUsername to view all your APKs.")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_username")
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(300) },
                label = { Text("Developer Bio") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_bio")
            )

            Button(
                onClick = {
                    saving = true
                    onSave(
                        displayName,
                        cleanUsername,
                        bio,
                        pickedAvatar,
                        profile?.usernameLower ?: ""
                    ) { ok ->
                        saving = false
                        if (ok) onBack()
                    }
                },
                enabled = !saving && displayName.trim().length >= 2 && usernameValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("edit_profile_save")
            ) {
                Text(if (saving) "Saving..." else "Save Profile")
            }
        }
    }
}

// 21. NOTIFICATIONS SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    isSignedIn: Boolean,
    notificationsState: UiState<List<UserNotification>>,
    onMarkRead: (String) -> Unit,
    onOpenApp: (String) -> Unit,
    onSignInClick: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (!isSignedIn) {
                EmptyStateCard(
                    icon = Icons.Default.Notifications,
                    title = "Sign In for Notifications",
                    subtitle = "Receive upload review status updates, approval alerts, and account notices.",
                    actionLabel = "Sign In",
                    onActionClick = onSignInClick
                )
                return@Column
            }

            val itemsList = (notificationsState as? UiState.Success)?.data ?: emptyList()
            if (itemsList.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Notifications,
                    title = "All Caught Up",
                    subtitle = "Notifications for upload reviews, approvals, rejections, and updates appear here."
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(itemsList, key = { it.id }) { notif ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onMarkRead(notif.id)
                                    if (notif.relatedAppId.isNotBlank()) {
                                        onOpenApp(notif.relatedAppId)
                                    }
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (notif.read) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (notif.read) MaterialTheme.colorScheme.outline
                                else VioletPrimary
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (!notif.read) {
                                        Text("NEW", style = MaterialTheme.typography.labelSmall, color = VioletGlow)
                                    }
                                }
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

// 24. SETTINGS SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    demoModeEnabled: Boolean,
    notificationsEnabled: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onClearDownloads: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var canInstallApks by remember { mutableStateOf(ApkInstaller.canRequestPackageInstalls(context)) }
    var notifPermissionGranted by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
        onNotificationsChange(granted)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DarkMode, contentDescription = null, tint = VioletGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Demo Mode Catalog Preview", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Shows clearly-labeled DEMO sample listings when Firestore is empty",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = demoModeEnabled, onCheckedChange = onDemoModeChange)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Marketplace Notifications", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (notifPermissionGranted) "OS permission granted" else "Tap to enable OS notifications",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = notificationsEnabled && notifPermissionGranted,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onNotificationsChange(enabled)
                                }
                            }
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldVerified)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("APK Installation Permission", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (canInstallApks) "Allowed: divu स्टोर्स can launch Android Package Installer for downloaded APKs."
                        else "Required: Allow 'Install unknown apps' in Android Settings before installing APKs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                ApkInstaller.openUnknownSourcesSettings(context)
                            }
                        ) {
                            Text("Manage Permission")
                        }
                        OutlinedButton(
                            onClick = {
                                canInstallApks = ApkInstaller.canRequestPackageInstalls(context)
                            }
                        ) {
                            Text("Refresh")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onClearDownloads,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear Download Cache & History")
            }

            OutlinedButton(
                onClick = onOpenAbout,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("About divu स्टोर्स")
            }
        }
    }
}

// 25. ABOUT DIVU STORES SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutApkWorldScreen(
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About divu स्टोर्स") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ApkWorldLogo()
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ${BuildConfig.APPLICATION_ID}",
                style = MaterialTheme.typography.labelSmall,
                color = VioletGlow
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Marketplace Security Architecture", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("• Google Sign-In via Jetpack Credential Manager + Unique @username handles", style = MaterialTheme.typography.bodySmall)
                    Text("• Persistent Cloud Firestore database across devices and app reinstalls", style = MaterialTheme.typography.bodySmall)
                    Text("• Zero-Trust Firestore Security Rules with backend admin moderation", style = MaterialTheme.typography.bodySmall)
                    Text("• Automatic APK manifest inspection & SHA-256 checksum verification", style = MaterialTheme.typography.bodySmall)
                    Text("• Official Android FileProvider + Package Installer installation flow", style = MaterialTheme.typography.bodySmall)
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cloud Backend Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Cloud Firestore Database and Google Sign-In power user accounts, unique @usernames, public APK listings, reviews, reports, and moderation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = VioletGlow, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
