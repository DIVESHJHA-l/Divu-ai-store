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
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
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
import com.example.model.AppCategory
import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.ReportItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.AppIconThumb
import com.example.ui.components.AppStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatDownloadCount
import com.example.ui.theme.AmberPending
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.util.ApkParser

// 22. ADMIN DASHBOARD SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    allAppsState: UiState<List<ApplicationListing>>,
    allUsersState: UiState<List<UserProfile>>,
    allReportsState: UiState<List<ReportItem>>,
    categoriesState: UiState<List<AppCategory>>,
    onReviewApp: (String) -> Unit,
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip("Pending", apps.count { it.appStatus == AppStatus.PENDING }.toString(), Modifier.weight(1f))
                StatChip("Approved", apps.count { it.appStatus == AppStatus.APPROVED }.toString(), Modifier.weight(1f))
                StatChip("Downloads", formatDownloadCount(apps.sumOf { it.downloadCount }), Modifier.weight(1f))
            }

            when (selectedTab) {
                0 -> {
                    val pending = apps.filter { it.appStatus == AppStatus.PENDING }
                    AdminAppsList(pending, onReviewApp, "No Pending Submissions")
                }
                1 -> AdminAppsList(apps, onReviewApp, "No Applications Submitted")
                2 -> {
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
                3 -> {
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
                4 -> {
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
