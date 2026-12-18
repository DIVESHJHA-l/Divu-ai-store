package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.ApkUpdateRequest
import com.example.model.AppCategory
import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.ReportItem
import com.example.model.UiState
import com.example.model.UpdateApprovalStatus
import com.example.model.UserProfile
import com.example.ui.components.AppIconThumb
import com.example.ui.components.AppStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UpdateStatusBadge
import com.example.ui.components.formatDownloadCount
import com.example.ui.theme.AmberPending
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.util.ApkParser
import com.example.viewmodel.AdminApkInspectState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

// 22. ADMIN DASHBOARD SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    allAppsState: UiState<List<ApplicationListing>>,
    allUpdateRequestsState: UiState<List<ApkUpdateRequest>> = UiState.Success(emptyList()),
    allUsersState: UiState<List<UserProfile>>,
    allReportsState: UiState<List<ReportItem>>,
    categoriesState: UiState<List<AppCategory>>,
    onReviewApp: (String) -> Unit,
    onReviewUpdateRequest: (String) -> Unit = {},
    onSeedCategories: () -> Unit,
    onSaveCategory: (AppCategory) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onToggleSuspendUser: (UserProfile) -> Unit,
    onToggleVerifiedBadge: (UserProfile) -> Unit,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Console") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (!isAdmin) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(20.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Default.AdminPanelSettings,
                    title = "Administrator Access Required",
                    subtitle = "Backend Firestore rules enforce admin privileges strictly via verified admin membership."
                )
            }
            return@Scaffold
        }

        val apps = (allAppsState as? UiState.Success)?.data ?: emptyList()
        val updateRequests = (allUpdateRequestsState as? UiState.Success)?.data ?: emptyList()
        val pendingUpdatesCount = updateRequests.count { it.approvalStatus == UpdateApprovalStatus.PENDING }
        val users = (allUsersState as? UiState.Success)?.data ?: emptyList()
        val reports = (allReportsState as? UiState.Success)?.data ?: emptyList()
        val categories = (categoriesState as? UiState.Success)?.data ?: emptyList()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab) {
                listOf(
                    "Submissions (${apps.count { it.appStatus == AppStatus.PENDING }})",
                    "APK UPDATE REQUESTS ($pendingUpdatesCount)",
                    "All Apps (${apps.size})",
                    "Reports (${reports.count { it.status == "open" }})",
                    "Categories (${categories.size})",
                    "Users (${users.size})"
                ).forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) }
                    )
                }
            }

            // Stats Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChip("Pending", apps.count { it.appStatus == AppStatus.PENDING }.toString(), Modifier.weight(1f))
                StatChip("Updates", pendingUpdatesCount.toString(), Modifier.weight(1f))
                StatChip("Approved", apps.count { it.appStatus == AppStatus.APPROVED }.toString(), Modifier.weight(1f))
                StatChip("Downloads", formatDownloadCount(apps.sumOf { it.downloadCount }), Modifier.weight(1f))
            }

            when (selectedTab) {
                0 -> {
                    val pending = apps.filter { it.appStatus == AppStatus.PENDING }
                    AdminAppsList(pending, onReviewApp, "No Pending Submissions")
                }
                1 -> {
                    AdminUpdateRequestsList(updateRequests, onReviewUpdateRequest)
                }
                2 -> AdminAppsList(apps, onReviewApp, "No Applications Submitted")
                3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (reports.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.CheckCircle,
                                    title = "No Reports",
                                    subtitle = "All reported apps and reviews will appear here."
                                )
                            }
                        } else {
                            items(reports, key = { it.id }) { report ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${report.targetType.uppercase()} • ${report.reason}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(report.status.uppercase(), style = MaterialTheme.typography.labelSmall, color = AmberPending)
                                        }
                                        Text(report.details, style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { onReviewApp(report.appId) }) {
                                                Text("Inspect App")
                                            }
                                            if (report.status == "open") {
                                                Button(onClick = { onResolveReport(report.id, "resolved", "Reviewed by admin") }) {
                                                    Text("Resolve")
                                                }
                                                TextButton(onClick = { onResolveReport(report.id, "dismissed", "No violation found") }) {
                                                    Text("Dismiss")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { showAddCategoryDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Category")
                                }
                                OutlinedButton(
                                    onClick = onSeedCategories,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Sync 17 Defaults")
                                }
                            }
                        }
                        items(categories, key = { it.id }) { cat ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${cat.slug} • Order ${cat.sortOrder}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Category", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
                5 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(users, key = { it.userId }) { user ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(user.effectiveName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("@${user.username.ifBlank { "no_username" }} • ${user.email}", style = MaterialTheme.typography.labelSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onToggleVerifiedBadge(user) }) {
                                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (user.verifiedBadge) "Remove Badge" else "Grant Badge")
                                        }
                                        Button(
                                            onClick = { onToggleSuspendUser(user) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (user.suspended) EmeraldVerified else CrimsonAlert
                                            )
                                        ) {
                                            Text(if (user.suspended) "Reinstate" else "Suspend")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Add Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category Name") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val slug = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                        if (name.trim().length >= 2 && slug.isNotBlank()) {
                            onSaveCategory(
                                AppCategory(
                                    name = name.trim(),
                                    slug = slug,
                                    iconKey = "apps",
                                    description = desc.trim(),
                                    sortOrder = 99L,
                                    active = true
                                )
                            )
                            showAddCategoryDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// 23. ADMIN REVIEW SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReviewScreen(
    app: ApplicationListing?,
    uploaderEmail: String,
    onEmailUploader: (email: String, appName: String) -> Unit,
    onModerate: (status: AppStatus, reason: String, featured: Boolean) -> Unit,
    onBack: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var featured by remember(app?.featured) { mutableStateOf(app?.featured ?: false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin APK Review") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (app == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VioletPrimary)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconThumb(iconUrl = app.iconUrl, appName = app.name, size = 68.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${app.developerName} • ${app.category}", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    AppStatusBadge(app.appStatus)
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Uploader Information", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Name: ${app.uploaderName}", style = MaterialTheme.typography.bodySmall)
                    Text("Username: @${app.uploaderUsername.ifBlank { "unknown" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Email: ${uploaderEmail.ifBlank { "Loading / Not available" }}", style = MaterialTheme.typography.bodySmall, color = VioletGlow)
                    if (uploaderEmail.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { onEmailUploader(uploaderEmail, app.name) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Email Uploader (Request Changes)")
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("APK Inspection Metadata", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Package: ${app.packageName}", style = MaterialTheme.typography.labelSmall)
                    Text("Version: ${app.versionName} (${app.versionCode}) • Size: ${ApkParser.formatBytes(app.appSizeBytes)}", style = MaterialTheme.typography.labelSmall)
                    Text("Min SDK: ${app.minSdk} (Android ${app.minAndroidVersion})", style = MaterialTheme.typography.labelSmall)
                    Text("SHA-256: ${app.apkSha256}", style = MaterialTheme.typography.labelSmall)
                    Text("Security Summary: ${app.securityCheckSummary}", style = MaterialTheme.typography.bodySmall, color = VioletGlow)
                }
            }

            if (app.screenshotUrls.isNotEmpty()) {
                Text("Submitted Screenshots", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(app.screenshotUrls) { idx, url ->
                        AsyncImage(
                            model = url,
                            contentDescription = "Review Screenshot ${idx + 1}",
                            modifier = Modifier
                                .width(130.dp)
                                .height(220.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Description", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(app.shortDescription, style = MaterialTheme.typography.bodyMedium, color = VioletGlow)
                    Text(app.fullDescription, style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Feature on Home Banner", style = MaterialTheme.typography.titleSmall)
                Switch(checked = featured, onCheckedChange = { featured = it })
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Moderation Note / Rejection Reason") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onModerate(AppStatus.APPROVED, "", featured) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_approve_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve")
                }
                OutlinedButton(
                    onClick = { onModerate(AppStatus.REJECTED, reason.ifBlank { "Does not meet marketplace guidelines." }, false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_reject_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = CrimsonAlert)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reject", color = CrimsonAlert)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onModerate(AppStatus.REMOVED, reason.ifBlank { "Removed by administrator." }, false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Remove Listing")
                }
                Button(
                    onClick = { onModerate(AppStatus.BLOCKED, reason.ifBlank { "Blocked as suspicious APK." }, false) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) {
                    Icon(Icons.Default.Block, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Block Suspicious")
                }
            }
        }
    }
}

// 23B. ADMIN UPDATE REVIEW SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUpdateReviewScreen(
    updateRequest: ApkUpdateRequest?,
    originalApp: ApplicationListing?,
    uploaderEmail: String,
    inspectState: AdminApkInspectState,
    onEmailUploader: (email: String, appName: String) -> Unit,
    onViewOriginalApp: (appId: String) -> Unit,
    onInspectApk: (ApkUpdateRequest) -> Unit,
    onModerateUpdate: (approve: Boolean, reason: String) -> Unit,
    onBack: () -> Unit
) {
    var reason by remember(updateRequest?.id) {
        mutableStateOf(updateRequest?.rejectionReason ?: "")
    }
    var submitting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("APK Update Review") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (updateRequest == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = VioletPrimary)
            }
            return@Scaffold
        }

        val resolvedEmail = uploaderEmail.ifBlank { updateRequest.uploaderEmail }
        val isInspectingThis = inspectState.activeRequestId == updateRequest.id && inspectState.isLoading
        val inspectedThis = inspectState.activeRequestId == updateRequest.id && inspectState.downloadedFilePath != null
        val inspectError = if (inspectState.activeRequestId == updateRequest.id) inspectState.errorMessage else null

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Original App Details Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconThumb(
                            iconUrl = originalApp?.iconUrl?.ifBlank { updateRequest.appIconUrl } ?: updateRequest.appIconUrl,
                            appName = updateRequest.appName,
                            size = 64.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(updateRequest.appName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(updateRequest.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (originalApp != null) {
                                Text("${originalApp.category} • ${originalApp.developerName}", style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            UpdateStatusBadge(updateRequest.approvalStatus)
                        }
                    }
                    if (originalApp != null && originalApp.shortDescription.isNotBlank()) {
                        Text(originalApp.shortDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(
                        onClick = { onViewOriginalApp(updateRequest.appId) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Inspect Original Live App Listing")
                    }
                }
            }

            // Uploader Information
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Uploader Information", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Name: ${updateRequest.uploaderName}", style = MaterialTheme.typography.bodySmall)
                    Text("Username: @${updateRequest.uploaderUsername.ifBlank { "unknown" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Uploader ID: ${updateRequest.uploaderId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Email: ${resolvedEmail.ifBlank { "Not available" }}", style = MaterialTheme.typography.bodySmall, color = VioletGlow)
                    if (resolvedEmail.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { onEmailUploader(resolvedEmail, updateRequest.appName) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Email Uploader")
                        }
                    }
                }
            }

            // Version Comparison
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version Comparison", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Currently Approved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("v${updateRequest.previousVersionName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Code ${updateRequest.previousVersionCode}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = EmeraldContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Newly Submitted", style = MaterialTheme.typography.labelSmall, color = EmeraldVerified)
                                Text("v${updateRequest.newVersionName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldVerified)
                                Text("Code ${updateRequest.newVersionCode}", style = MaterialTheme.typography.labelSmall, color = EmeraldVerified)
                            }
                        }
                    }
                    Text(
                        text = "Submitted: ${formatAdminDate(updateRequest.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Update Notes
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("What's New / Update Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(updateRequest.updateNotes, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // APK Verification & Secure Download / Inspect
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldVerified)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Submitted APK Verification & Inspection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text("Package: ${updateRequest.packageName}", style = MaterialTheme.typography.labelSmall)
                    Text("Size: ${ApkParser.formatBytes(updateRequest.appSizeBytes)} • Min SDK ${updateRequest.minSdk} (Android ${updateRequest.minAndroidVersion})", style = MaterialTheme.typography.labelSmall)
                    Text("SHA-256: ${updateRequest.apkSha256}", style = MaterialTheme.typography.labelSmall)
                    if (updateRequest.signingCertSha256.isNotBlank()) {
                        Text("Signing Cert SHA-256: ${updateRequest.signingCertSha256}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = updateRequest.securityCheckSummary.ifBlank { "Archive & signature checks passed" },
                        style = MaterialTheme.typography.bodySmall,
                        color = VioletGlow
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    Button(
                        onClick = { onInspectApk(updateRequest) },
                        enabled = !isInspectingThis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_inspect_update_apk_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isInspectingThis) "Downloading & Inspecting..." else "Download & Inspect Submitted APK")
                    }

                    if (isInspectingThis) {
                        LinearProgressIndicator(
                            progress = { inspectState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (inspectError != null) {
                        Surface(color = CrimsonContainer, shape = MaterialTheme.shapes.small) {
                            Text(
                                text = inspectError,
                                color = CrimsonAlert,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth().padding(10.dp)
                            )
                        }
                    }

                    if (inspectedThis) {
                        Surface(color = EmeraldContainer, shape = MaterialTheme.shapes.small) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("APK Downloaded & Verified Securely", color = EmeraldVerified, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("Verified SHA-256: ${inspectState.actualSha256}", style = MaterialTheme.typography.labelSmall)
                                inspectState.parsedMetadata?.let { meta ->
                                    Text("Manifest Package: ${meta.packageName} • v${meta.versionName} (${meta.versionCode})", style = MaterialTheme.typography.labelSmall)
                                    Text("Declared Permissions: ${meta.requestedPermissions.size}", style = MaterialTheme.typography.labelSmall)
                                }
                                Text("Saved For Review: ${inspectState.downloadedFilePath}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (updateRequest.approvalStatus == UpdateApprovalStatus.PENDING) {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(500) },
                    label = { Text("Rejection Reason / Moderation Note") },
                    placeholder = { Text("Explain required fixes if rejecting this update...") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_update_rejection_reason_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            submitting = true
                            onModerateUpdate(true, "")
                        },
                        enabled = !submitting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_approve_update_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Approve Update")
                    }
                    OutlinedButton(
                        onClick = {
                            submitting = true
                            onModerateUpdate(
                                false,
                                reason.ifBlank { "Update did not pass admin security and compatibility review." }
                            )
                        },
                        enabled = !submitting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_reject_update_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = CrimsonAlert)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reject Update", color = CrimsonAlert)
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Review Decision Recorded", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Status: ${updateRequest.approvalStatus.label}", style = MaterialTheme.typography.bodySmall)
                        if (updateRequest.adminReviewedAt != null) {
                            Text("Reviewed: ${formatAdminDate(updateRequest.adminReviewedAt)}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (updateRequest.rejectionReason.isNotBlank()) {
                            Text("Rejection Reason: ${updateRequest.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUpdateRequestsList(
    requests: List<ApkUpdateRequest>,
    onReviewUpdateRequest: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (requests.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.SystemUpdate,
                    title = "No APK Update Requests",
                    subtitle = "Submitted APK updates awaiting admin re-approval will appear here."
                )
            }
        } else {
            items(requests, key = { it.id }) { req ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onReviewUpdateRequest(req.id) }
                        .testTag("admin_update_request_card_${req.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconThumb(iconUrl = req.appIconUrl, appName = req.appName, size = 48.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(req.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("@${req.uploaderUsername} • ${req.packageName}", style = MaterialTheme.typography.labelSmall)
                            }
                            UpdateStatusBadge(req.approvalStatus)
                        }
                        Text(
                            text = "v${req.previousVersionName} (${req.previousVersionCode}) → v${req.newVersionName} (${req.newVersionCode}) • ${ApkParser.formatBytes(req.appSizeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VioletGlow
                        )
                        Text(
                            text = "What's New: ${req.updateNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

private fun formatAdminDate(ts: Timestamp?): String {
    if (ts == null) return "Recently"
    val fmt = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    return fmt.format(ts.toDate())
}

@Composable
private fun AdminAppsList(
    apps: List<ApplicationListing>,
    onReviewApp: (String) -> Unit,
    emptyTitle: String
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (apps.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CheckCircle,
                    title = emptyTitle,
                    subtitle = "All submitted APKs in this queue have been processed."
                )
            }
        } else {
            items(apps, key = { it.id }) { app ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onReviewApp(app.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconThumb(iconUrl = app.iconUrl, appName = app.name, size = 50.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${app.uploaderName} • ${app.packageName}", style = MaterialTheme.typography.labelSmall)
                        }
                        AppStatusBadge(app.appStatus)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = VioletGlow)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
