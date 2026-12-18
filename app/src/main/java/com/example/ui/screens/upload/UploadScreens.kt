package com.example.ui.screens.upload

import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.ApkUpdateRequest
import com.example.model.AppCategory
import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.MarketplaceConstants
import com.example.model.UiState
import com.example.model.UpdateApprovalStatus
import com.example.model.UserProfile
import com.example.ui.components.AppIconThumb
import com.example.ui.components.AppStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UpdateStatusBadge
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.util.ApkParser
import com.example.viewmodel.UpdateApkDraft
import com.example.viewmodel.UploadDraft
import com.example.viewmodel.UploadProgressState
import com.example.viewmodel.UploadStage
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

// 11. APK UPLOAD SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkUploadScreen(
    isSignedIn: Boolean,
    profile: UserProfile?,
    categories: List<AppCategory>,
    draft: UploadDraft,
    onUpdateDraft: ((UploadDraft) -> UploadDraft) -> Unit,
    onPickApkUri: (Uri) -> Unit,
    onPickIconUri: (Uri) -> Unit,
    onPickScreenshotUris: (List<Uri>) -> Unit,
    onPreviewClick: () -> Unit,
    onMyUploadsClick: () -> Unit,
    onSignInClick: () -> Unit,
    onCompleteProfileClick: () -> Unit
) {
    val context = LocalContext.current
    var categoryExpanded by remember { mutableStateOf(false) }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickApkUri(uri)
    }

    val iconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickIconUri(uri)
    }

    val screenshotsPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickScreenshotUris(uris.take(4))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Upload APK") },
                actions = {
                    if (isSignedIn) {
                        OutlinedButton(
                            onClick = onMyUploadsClick,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text("My Uploads")
                        }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Publisher Gate Checks
                if (!isSignedIn || profile == null || !profile.canUploadApks) {
                    PublisherEligibilityCard(
                        isSignedIn = isSignedIn,
                        profile = profile,
                        onSignInClick = onSignInClick,
                        onCompleteProfileClick = onCompleteProfileClick
                    )
                    return@Column
                }

                // 1. Pick & Validate APK File
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Android, contentDescription = null, tint = VioletGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("1. Select Android APK File", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Select a signed .apk build (max 150 MB). divu स्टोर्स validates archive structure, SHA-256 checksum, and extracts package metadata automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                apkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
                            },
                            enabled = !draft.isInspectingApk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_pick_apk_button")
                        ) {
                            if (draft.isInspectingApk) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Inspecting APK...")
                            } else {
                                Icon(Icons.Default.FileOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (draft.parsedApk == null) "Choose APK File" else "Replace APK File")
                            }
                        }

                        if (draft.inspectionError != null) {
                            Surface(color = CrimsonContainer, shape = MaterialTheme.shapes.small) {
                                Text(
                                    text = draft.inspectionError,
                                    color = CrimsonAlert,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        draft.parsedApk?.let { meta ->
                            Surface(
                                color = EmeraldContainer,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("APK Validated", color = EmeraldVerified, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Package: ${meta.packageName}", style = MaterialTheme.typography.labelSmall)
                                    Text("Version: ${meta.versionName} (${meta.versionCode}) • Min SDK ${meta.minSdk} (Android ${meta.minAndroidVersion})", style = MaterialTheme.typography.labelSmall)
                                    Text("Size: ${ApkParser.formatBytes(meta.fileSizeBytes)}", style = MaterialTheme.typography.labelSmall)
                                    Text("SHA-256: ${meta.sha256.take(24)}...", style = MaterialTheme.typography.labelSmall)
                                    Text(meta.securitySummary, style = MaterialTheme.typography.bodySmall, color = EmeraldVerified)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draft.externalApkUrl,
                            onValueChange = { v -> onUpdateDraft { it.copy(externalApkUrl = v) } },
                            label = { Text("Optional Direct APK URL (https://...)") },
                            placeholder = { Text("https://example.com/releases/app-release.apk") },
                            supportingText = {
                                Text("Leave blank to upload the APK, icon & screenshots directly to your Cloud Database (up to 100 MB). For larger APKs, paste a direct https:// link.")
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 2. Icon & Screenshots (3-4) via zero-permission Android Photo Picker
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("2. App Icon & Screenshots (3–4 required)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clickable {
                                        iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                if (draft.iconUri != null) {
                                    AsyncImage(
                                        model = draft.iconUri,
                                        contentDescription = "Selected App Icon",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Image, contentDescription = "Pick Icon", tint = VioletGlow)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = {
                                        iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                ) {
                                    Text("Select Custom App Icon")
                                }
                                Text(
                                    text = if (draft.parsedApk?.extractedIconBytes != null && draft.iconUri == null)
                                        "Using icon extracted from APK" else "PNG or JPG icon",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                screenshotsPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_pick_screenshots_button")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Select 3–4 Screenshots (${draft.screenshotUris.size}/4 selected)")
                        }

                        if (draft.screenshotUris.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(draft.screenshotUris) { idx, uri ->
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Screenshot ${idx + 1}",
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Listing Metadata Form
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("3. Application Listing Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = draft.appName,
                            onValueChange = { v -> onUpdateDraft { it.copy(appName = v.take(60)) } },
                            label = { Text("Application Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.developerName,
                            onValueChange = { v -> onUpdateDraft { it.copy(developerName = v.take(80)) } },
                            label = { Text("Developer / Studio Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val catOptions = categories.ifEmpty { MarketplaceConstants.DEFAULT_CATEGORIES }
                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = draft.category,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Category *") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false }
                            ) {
                                catOptions.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.name) },
                                        onClick = {
                                            onUpdateDraft { it.copy(category = cat.name) }
                                            categoryExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = draft.versionName,
                                onValueChange = { v -> onUpdateDraft { it.copy(versionName = v.take(40)) } },
                                label = { Text("Version Name *") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.versionCode,
                                onValueChange = { v -> onUpdateDraft { it.copy(versionCode = v.filter { c -> c.isDigit() }.take(10)) } },
                                label = { Text("Version Code *") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = draft.minAndroidVersion,
                            onValueChange = { v -> onUpdateDraft { it.copy(minAndroidVersion = v.take(40)) } },
                            label = { Text("Minimum Android Version") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.shortDescription,
                            onValueChange = { v -> onUpdateDraft { it.copy(shortDescription = v.take(160)) } },
                            label = { Text("Short Description (5–160 chars) *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.fullDescription,
                            onValueChange = { v -> onUpdateDraft { it.copy(fullDescription = v.take(4000)) } },
                            label = { Text("Full Description (min 10 chars) *") },
                            minLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.whatsNew,
                            onValueChange = { v -> onUpdateDraft { it.copy(whatsNew = v.take(1500)) } },
                            label = { Text("What's New / Release Notes") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Button(
                    onClick = onPreviewClick,
                    enabled = draft.isReadyForPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("upload_preview_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                ) {
                    Text("Preview Application Listing")
                }
                if (!draft.isReadyForPreview) {
                    Text(
                        text = "Required before preview: Valid APK file, 3–4 screenshots, app name, developer name, short description, and full description.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// 12. UPLOAD PREVIEW SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadPreviewScreen(
    draft: UploadDraft,
    onSubmitForReview: () -> Unit,
    onBack: () -> Unit
) {
    val parsed = draft.parsedApk
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Preview Listing") },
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
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (draft.iconUri != null) {
                        AsyncImage(
                            model = draft.iconUri,
                            contentDescription = draft.appName,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        AppIconThumb(iconUrl = "", appName = draft.appName, size = 72.dp)
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(draft.appName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(draft.developerName, style = MaterialTheme.typography.bodyMedium, color = VioletGlow)
                        Text("${draft.category} • v${draft.versionName} (${draft.versionCode})", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (draft.screenshotUris.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(draft.screenshotUris) { idx, uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Preview Screenshot ${idx + 1}",
                            modifier = Modifier
                                .width(130.dp)
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Listing Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(draft.shortDescription, style = MaterialTheme.typography.titleSmall, color = VioletGlow)
                    Text(draft.fullDescription, style = MaterialTheme.typography.bodyMedium)
                    if (parsed != null) {
                        Text("Package: ${parsed.packageName}", style = MaterialTheme.typography.labelSmall)
                        Text("Size: ${ApkParser.formatBytes(parsed.fileSizeBytes)} • Min Android ${draft.minAndroidVersion}", style = MaterialTheme.typography.labelSmall)
                        Text("SHA-256: ${parsed.sha256}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Button(
                onClick = onSubmitForReview,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("upload_submit_review_button"),
                colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Submit for Review")
            }
        }
    }
}

// 13. UPLOAD PROGRESS SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadProgressScreen(
    progressState: UploadProgressState,
    onCancelUpload: () -> Unit,
    onRetryUpload: () -> Unit,
    onViewMyUploads: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Upload Progress") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (progressState.stage) {
                        UploadStage.COMPLETED -> {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Submitted", tint = EmeraldVerified, modifier = Modifier.size(56.dp))
                            Text(
                                text = if (progressState.isPublishedLive) "Published Live!" else "Submitted for Review!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            AppStatusBadge(if (progressState.isPublishedLive) AppStatus.APPROVED else AppStatus.PENDING)
                            Text(
                                text = if (progressState.isPublishedLive) {
                                    "Your APK, icon, and screenshots are live in the Cloud Database and visible across divu स्टोर्स."
                                } else {
                                    "Your APK is now in the Pending Review queue. Administrators will verify metadata and screenshots before publishing."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onViewMyUploads, modifier = Modifier.fillMaxWidth()) {
                                Text("Go to My Uploads")
                            }
                        }

                        UploadStage.FAILED, UploadStage.CANCELLED -> {
                            Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = CrimsonAlert, modifier = Modifier.size(56.dp))
                            Text(progressState.stage.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = progressState.errorMessage ?: "Upload interrupted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAlert
                            )
                            Button(onClick = onRetryUpload, modifier = Modifier.fillMaxWidth()) {
                                Text("Retry Upload")
                            }
                        }

                        else -> {
                            CircularProgressIndicator(color = VioletPrimary)
                            Text(progressState.stage.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LinearProgressIndicator(
                                progress = { progressState.overallProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = VioletPrimary
                            )
                            Text(
                                text = "${(progressState.overallProgress * 100).toInt()}% • ${ApkParser.formatBytes(progressState.bytesTransferred)} / ${ApkParser.formatBytes(progressState.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onCancelUpload,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Cancel Upload", color = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}

// 14. MY UPLOADS SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyUploadsScreen(
    uploadsState: UiState<List<ApplicationListing>>,
    updateRequestsState: UiState<List<ApkUpdateRequest>> = UiState.Success(emptyList()),
    onAppClick: (String) -> Unit,
    onUpdateApkClick: (ApplicationListing) -> Unit = {},
    onNewUploadClick: () -> Unit,
    onBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf<AppStatus?>(null) }
    val updateRequests = (updateRequestsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Uploads") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = onNewUploadClick,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text("New APK")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("All") }
                    )
                }
                items(listOf(AppStatus.PENDING, AppStatus.APPROVED, AppStatus.REJECTED)) { st ->
                    FilterChip(
                        selected = selectedFilter == st,
                        onClick = { selectedFilter = st },
                        label = { Text(st.label) }
                    )
                }
            }

            when (uploadsState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = VioletPrimary)
                    }
                }
                is UiState.Error -> {
                    EmptyStateCard(
                        icon = Icons.Default.ErrorOutline,
                        title = "Unable to load uploads",
                        subtitle = uploadsState.message,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                is UiState.Success -> {
                    val list = uploadsState.data.filter {
                        selectedFilter == null || it.appStatus == selectedFilter
                    }
                    if (list.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.CloudUpload,
                            title = "No Uploaded Applications",
                            subtitle = "Submit your first Android APK build to track review status here.",
                            actionLabel = "Upload APK",
                            onActionClick = onNewUploadClick,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(list, key = { it.id }) { app ->
                                val latestReq = updateRequests.firstOrNull { it.appId == app.id }
                                val effectiveUpdateStatus: UpdateApprovalStatus? =
                                    latestReq?.approvalStatus
                                        ?: app.latestUpdateStatus.takeIf { it.isNotBlank() }?.let {
                                            UpdateApprovalStatus.fromRaw(it)
                                        }
                                val hasPendingUpdate = effectiveUpdateStatus == UpdateApprovalStatus.PENDING
                                val updateRejectionReason = when {
                                    effectiveUpdateStatus == UpdateApprovalStatus.REJECTED ->
                                        latestReq?.rejectionReason?.ifBlank { app.latestUpdateRejectionReason }
                                            ?: app.latestUpdateRejectionReason
                                    else -> ""
                                }

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onAppClick(app.id) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AppIconThumb(iconUrl = app.iconUrl, appName = app.name, size = 52.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(app.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            AppStatusBadge(app.appStatus)
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Current Version: v${app.versionName} (${app.versionCode})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Last Updated: ${formatUploadDate(app.updatedAt ?: app.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (latestReq != null) {
                                                    "Update Status (v${latestReq.newVersionName}):"
                                                } else {
                                                    "Update Status:"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (effectiveUpdateStatus != null) {
                                                UpdateStatusBadge(effectiveUpdateStatus)
                                            } else {
                                                Text(
                                                    text = "No updates submitted",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (app.rejectionReason.isNotBlank()) {
                                            Surface(color = CrimsonContainer, shape = MaterialTheme.shapes.small) {
                                                Text(
                                                    text = "Review Note: ${app.rejectionReason}",
                                                    color = CrimsonAlert,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp)
                                                )
                                            }
                                        }

                                        if (updateRejectionReason.isNotBlank()) {
                                            Surface(color = CrimsonContainer, shape = MaterialTheme.shapes.small) {
                                                Text(
                                                    text = "Update Rejected: $updateRejectionReason",
                                                    color = CrimsonAlert,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp)
                                                )
                                            }
                                        }

                                        val canStartUpdate = app.appStatus == AppStatus.APPROVED && !hasPendingUpdate
                                        val updateButtonText = when {
                                            hasPendingUpdate -> "Update Pending Admin Approval"
                                            app.appStatus == AppStatus.APPROVED -> "Update APK"
                                            else -> "Update Unavailable (${app.appStatus.label})"
                                        }
                                        Button(
                                            onClick = { onUpdateApkClick(app) },
                                            enabled = canStartUpdate,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("update_apk_button_${app.id}"),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = VioletPrimary
                                            )
                                        ) {
                                            Icon(Icons.Default.SystemUpdate, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(updateButtonText)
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
}

// 14B. APK UPDATE SCREEN (Uploader submits new APK version for mandatory admin approval)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkUpdateScreen(
    app: ApplicationListing?,
    currentUserId: String?,
    hasPendingUpdate: Boolean,
    draft: UpdateApkDraft,
    progressState: UploadProgressState,
    onUpdateDraft: ((UpdateApkDraft) -> UpdateApkDraft) -> Unit,
    onPickApkUri: (Uri, ApplicationListing) -> Unit,
    onSubmitUpdate: () -> Unit,
    onCancelUpload: () -> Unit,
    onViewMyUploads: () -> Unit,
    onBack: () -> Unit
) {
    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && app != null) {
            onPickApkUri(uri, app)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Update APK") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (app == null) {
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

        if (currentUserId == null || app.uploaderId != currentUserId) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Default.Lock,
                    title = "Unauthorized",
                    subtitle = "Only the original uploader (@${app.uploaderUsername}) can submit updates for ${app.name}.",
                    actionLabel = "Go Back",
                    onActionClick = onBack
                )
            }
            return@Scaffold
        }

        if (progressState.stage != UploadStage.IDLE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (progressState.stage) {
                            UploadStage.COMPLETED -> {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Update Submitted", tint = EmeraldVerified, modifier = Modifier.size(56.dp))
                                Text(
                                    text = "Update Submitted for Approval!",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                UpdateStatusBadge(UpdateApprovalStatus.PENDING)
                                Text(
                                    text = "Your new APK (${draft.newVersionName}) has been uploaded securely and sent to Admin APK Update Requests. Existing v${app.versionName} remains live until an administrator approves this update.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onViewMyUploads,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("update_done_my_uploads_button")
                                ) {
                                    Text("Back to My Uploads")
                                }
                            }
                            UploadStage.FAILED, UploadStage.CANCELLED -> {
                                Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = CrimsonAlert, modifier = Modifier.size(56.dp))
                                Text(progressState.stage.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = progressState.errorMessage ?: "Update upload interrupted.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonAlert
                                )
                                Button(onClick = onSubmitUpdate, modifier = Modifier.fillMaxWidth()) {
                                    Text("Retry Update Submission")
                                }
                            }
                            else -> {
                                CircularProgressIndicator(color = VioletPrimary)
                                Text(progressState.stage.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                LinearProgressIndicator(
                                    progress = { progressState.overallProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape),
                                    color = VioletPrimary
                                )
                                Text(
                                    text = "${(progressState.overallProgress * 100).toInt()}% • ${ApkParser.formatBytes(progressState.bytesTransferred)} / ${ApkParser.formatBytes(progressState.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(onClick = onCancelUpload, modifier = Modifier.fillMaxWidth()) {
                                    Text("Cancel Upload", color = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Target Application Info Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconThumb(iconUrl = app.iconUrl, appName = app.name, size = 56.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(app.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Package: ${app.packageName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "Current Approved: v${app.versionName} (Code ${app.versionCode})",
                                style = MaterialTheme.typography.labelMedium,
                                color = VioletGlow
                            )
                            Text(
                                text = "Last Updated: ${formatUploadDate(app.updatedAt ?: app.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (app.appStatus != AppStatus.APPROVED) {
                    EmptyStateCard(
                        icon = Icons.Default.Block,
                        title = "App Not Eligible for Updates",
                        subtitle = "Only approved applications can receive APK updates. Current listing status: ${app.appStatus.label}.",
                        actionLabel = "Go Back",
                        onActionClick = onBack
                    )
                    return@Column
                }

                if (hasPendingUpdate) {
                    EmptyStateCard(
                        icon = Icons.Default.VerifiedUser,
                        title = "Update Pending Admin Approval",
                        subtitle = "An update request for ${app.name} is already awaiting review. Your existing approved v${app.versionName} remains live until moderation completes.",
                        actionLabel = "Back to My Uploads",
                        onActionClick = onBack
                    )
                    return@Column
                }

                if (app.latestUpdateStatus == UpdateApprovalStatus.REJECTED.raw && app.latestUpdateRejectionReason.isNotBlank()) {
                    Surface(color = CrimsonContainer, shape = MaterialTheme.shapes.medium) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(
                                text = "Previous Update Rejected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = CrimsonAlert
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = app.latestUpdateRejectionReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAlert
                            )
                        }
                    }
                }

                // 1. Select New APK File
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Android, contentDescription = null, tint = VioletGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("1. Select New APK File", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Must match package '${app.packageName}', use a matching signing certificate, and have Version Code > ${app.versionCode}. Admin approval is required before public release.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                apkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
                            },
                            enabled = !draft.isInspectingApk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_pick_apk_button")
                        ) {
                            if (draft.isInspectingApk) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Validating APK...")
                            } else {
                                Icon(Icons.Default.FileOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (draft.parsedApk == null) "Select New APK File" else "Choose Different APK")
                            }
                        }

                        if (draft.inspectionError != null) {
                            Surface(color = CrimsonContainer, shape = MaterialTheme.shapes.small) {
                                Text(
                                    text = draft.inspectionError,
                                    color = CrimsonAlert,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                )
                            }
                        }

                        draft.parsedApk?.let { meta ->
                            Surface(
                                color = EmeraldContainer,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Compatible Update APK Verified", color = EmeraldVerified, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Package: ${meta.packageName} (Matched)", style = MaterialTheme.typography.labelSmall)
                                    Text("Version: ${app.versionName} (${app.versionCode}) → ${meta.versionName} (${meta.versionCode})", style = MaterialTheme.typography.labelSmall)
                                    Text("Size: ${ApkParser.formatBytes(meta.fileSizeBytes)}", style = MaterialTheme.typography.labelSmall)
                                    Text("SHA-256: ${meta.sha256.take(24)}...", style = MaterialTheme.typography.labelSmall)
                                    Text("Signing Cert: ${meta.signingCertSha256.take(24)}...", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draft.externalApkUrl,
                            onValueChange = { v -> onUpdateDraft { it.copy(externalApkUrl = v) } },
                            label = { Text("Optional Direct APK URL (https://...)") },
                            placeholder = { Text("https://example.com/releases/app-v2.apk") },
                            supportingText = {
                                Text("Leave blank to upload securely to Cloud Database (up to 100 MB).")
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 2, 3, 4. New Version Name, Version Code & Update Notes
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("2. Release Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = draft.newVersionName,
                            onValueChange = { v -> onUpdateDraft { it.copy(newVersionName = v.take(40)) } },
                            label = { Text("New Version Name *") },
                            placeholder = { Text("e.g. 2.0.0") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_version_name_input")
                        )
                        OutlinedTextField(
                            value = draft.newVersionCode,
                            onValueChange = { v ->
                                onUpdateDraft { it.copy(newVersionCode = v.filter { ch -> ch.isDigit() }.take(10)) }
                            },
                            label = { Text("New Version Code (must be > ${app.versionCode}) *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_version_code_input")
                        )
                        OutlinedTextField(
                            value = draft.updateNotes,
                            onValueChange = { v -> onUpdateDraft { it.copy(updateNotes = v.take(1500)) } },
                            label = { Text("What's New / Update Notes (min 3 chars) *") },
                            placeholder = { Text("Describe bug fixes, security improvements, and new features...") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_notes_input")
                        )
                    }
                }

                if (draft.parsedApk != null && draft.formValidationError != null) {
                    Text(
                        text = draft.formValidationError!!,
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // 5. Submit Update Button
                Button(
                    onClick = onSubmitUpdate,
                    enabled = draft.isReadyToSubmit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("update_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Submit Update")
                }
            }
        }
    }
}

private fun formatUploadDate(ts: Timestamp?): String {
    if (ts == null) return "Recently"
    val fmt = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    return fmt.format(ts.toDate())
}

@Composable
private fun PublisherEligibilityCard(
    isSignedIn: Boolean,
    profile: UserProfile?,
    onSignInClick: () -> Unit,
    onCompleteProfileClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (profile?.suspended == true) Icons.Default.Block else Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (profile?.suspended == true) CrimsonAlert else VioletGlow
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (profile?.suspended == true) "Account Suspended" else "Publisher Account Required",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (profile?.suspended == true) {
                Text(
                    text = "Your account has been suspended by an administrator and cannot upload APKs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrimsonAlert
                )
            } else {
                Text(
                    text = "Sign in with Google and claim your unique @username to publish APKs to Cloud Firestore:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GateStep("1. Google Sign-In (Cloud Account)", isSignedIn, "Sign In", onSignInClick)
                GateStep(
                    title = "2. Name & Unique @username Profile",
                    passed = profile?.profileCompleted == true && profile.username.trim().length >= 3,
                    buttonText = "Complete Profile",
                    onClick = onCompleteProfileClick
                )
            }
        }
    }
}

@Composable
private fun GateStep(
    title: String,
    passed: Boolean,
    buttonText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (passed) Icons.Default.VerifiedUser else Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (passed) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        if (!passed) {
            Button(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                Text(buttonText, style = MaterialTheme.typography.labelMedium)
            }
        } else {
            Text("Done", color = EmeraldVerified, style = MaterialTheme.typography.labelMedium)
        }
    }
}
