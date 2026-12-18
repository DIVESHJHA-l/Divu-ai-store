package com.example.ui.screens.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.model.AppReview
import com.example.model.ApplicationListing
import com.example.model.UiState
import com.example.ui.components.AppIconThumb
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatDownloadCount
import com.example.ui.theme.AmberPending
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.util.ApkParser
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

// 9. APPLICATION DETAILS SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailsScreen(
    app: ApplicationListing?,
    downloadEntity: DownloadEntity?,
    reviewsState: UiState<List<AppReview>>,
    isSaved: Boolean,
    isSignedIn: Boolean,
    onToggleSave: () -> Unit,
    onDownloadClick: () -> Unit,
    onInstallClick: (DownloadEntity) -> Unit,
    onCancelDownload: (String) -> Unit,
    onScreenshotClick: (Int) -> Unit,
    onOpenReviews: () -> Unit,
    onReportClick: () -> Unit,
    onUploaderClick: (userId: String, username: String) -> Unit,
    onRequireSignIn: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(app?.name ?: "Application Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (app != null) {
                        IconButton(
                            onClick = {
                                if (isSignedIn) onToggleSave() else onRequireSignIn()
                            },
                            modifier = Modifier.testTag("details_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove Bookmark" else "Save App",
                                tint = if (isSaved) VioletGlow else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isSignedIn) onReportClick() else onRequireSignIn()
                            },
                            modifier = Modifier.testTag("details_report_button")
                        ) {
                            Icon(Icons.Default.Report, contentDescription = "Report Application")
                        }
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

        val reviews = (reviewsState as? UiState.Success)?.data ?: emptyList()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // App Header
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconThumb(iconUrl = app.iconUrl, appName = app.name, size = 84.dp)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = app.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (app.demoListing) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    DemoBadge()
                                }
                            }
                            val hasUploader = app.uploaderId.isNotBlank() || app.uploaderUsername.isNotBlank()
                            val uploaderLine = buildString {
                                append(app.developerName)
                                if (app.uploaderUsername.isNotBlank()) {
                                    append(" • @")
                                    append(app.uploaderUsername)
                                }
                            }
                            Text(
                                text = uploaderLine,
                                style = MaterialTheme.typography.titleSmall,
                                color = VioletGlow,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = hasUploader) {
                                        onUploaderClick(app.uploaderId, app.uploaderUsername)
                                    }
                                    .padding(vertical = 2.dp)
                                    .testTag("details_uploader_link")
                            )
                            Text(
                                text = "${app.category} • ${app.packageName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Metrics Bar
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MetricColumn(
                                label = "Rating",
                                value = if (app.reviewCount > 0) "${String.format("%.1f", app.averageRating)} ★ (${app.reviewCount})" else "New"
                            )
                            MetricColumn(label = "Downloads", value = formatDownloadCount(app.downloadCount))
                            MetricColumn(label = "Size", value = ApkParser.formatBytes(app.appSizeBytes))
                            MetricColumn(label = "Min OS", value = "Android ${app.minAndroidVersion}")
                        }
                    }
                }

                // Download / Install CTA Card
                item {
                    when (downloadEntity?.downloadStatus) {
                        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED, DownloadStatus.VERIFYING -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.6f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Downloading ${app.versionName}...",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        TextButton(onClick = { onCancelDownload(downloadEntity.id) }) {
                                            Text("Cancel", color = CrimsonAlert)
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { downloadEntity.progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(CircleShape),
                                        color = VioletPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${ApkParser.formatBytes(downloadEntity.downloadedBytes)} / ${ApkParser.formatBytes(downloadEntity.totalBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        DownloadStatus.COMPLETED -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onInstallClick(downloadEntity) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("details_install_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                                ) {
                                    Icon(Icons.Default.InstallMobile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Install APK")
                                }
                                OutlinedButton(
                                    onClick = onDownloadClick,
                                    modifier = Modifier.height(54.dp)
                                ) {
                                    Text("Re-download")
                                }
                            }
                        }

                        else -> {
                            Button(
                                onClick = onDownloadClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("details_download_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Download APK (${ApkParser.formatBytes(app.appSizeBytes)})")
                            }
                        }
                    }
                }

                // Screenshots Gallery
                if (app.screenshotUrls.isNotEmpty()) {
                    item {
                        Text(
                            text = "Screenshots",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(app.screenshotUrls) { index, url ->
                                Card(
                                    modifier = Modifier
                                        .width(170.dp)
                                        .height(300.dp)
                                        .clickable { onScreenshotClick(index) }
                                        .testTag("screenshot_thumb_$index"),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "Screenshot ${index + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                    }
                }

                // About & What's New
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("About This App", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(app.shortDescription, style = MaterialTheme.typography.titleSmall, color = VioletGlow)
                            Text(app.fullDescription, style = MaterialTheme.typography.bodyMedium)
                            if (app.whatsNew.isNotBlank()) {
                                Text("What's New", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = app.whatsNew,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Technical & Security Verification Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldVerified)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Package & Integrity Metadata", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            InfoLine("Version", "${app.versionName} (Code ${app.versionCode})")
                            InfoLine("Uploaded", formatDate(app.createdAt))
                            InfoLine("Updated", formatDate(app.updatedAt))
                            InfoLine("SHA-256", app.apkSha256)
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = EmeraldContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = app.securityCheckSummary.ifBlank { "APK archive & SHA-256 checksum recorded" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldVerified,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Ratings & Reviews Preview
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Ratings & Reviews", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                TextButton(
                                    onClick = onOpenReviews,
                                    modifier = Modifier.testTag("details_all_reviews_button")
                                ) {
                                    Text("See All (${reviews.size})")
                                }
                            }
                            if (reviews.isEmpty()) {
                                Text(
                                    text = "No reviews yet. Be the first to review ${app.name}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                reviews.take(2).forEach { review ->
                                    ReviewCard(review = review, onFlagClick = null)
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenReviews,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.RateReview, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Rate & Write Review")
                            }
                        }
                    }
                }

                // Report Application Button
                item {
                    OutlinedButton(
                        onClick = {
                            if (isSignedIn) onReportClick() else onRequireSignIn()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = CrimsonAlert)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Report Application", color = CrimsonAlert)
                    }
                }
            }
        }
    }
}

// 10. SCREENSHOT VIEWER SCREEN
@Composable
fun ScreenshotViewerScreen(
    screenshotUrls: List<String>,
    initialIndex: Int,
    onClose: () -> Unit
) {
    val safeIndex = initialIndex.coerceIn(0, (screenshotUrls.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeIndex, pageCount = { screenshotUrls.size.coerceAtLeast(1) })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (screenshotUrls.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No screenshots available", color = Color.White)
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                var scale by remember { mutableFloatStateOf(1f) }
                var offset by remember { mutableStateOf(Offset.Zero) }
                val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
                    scale = (scale * zoomChange).coerceIn(1f, 3.5f)
                    if (scale > 1f) {
                        offset += panChange
                    } else {
                        offset = Offset.Zero
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.2f
                                    }
                                }
                            )
                        }
                        .transformable(state = transformableState),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = screenshotUrls[page],
                        contentDescription = "Fullscreen screenshot ${page + 1}",
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            ),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Text(
                    text = if (screenshotUrls.isEmpty()) "0 / 0"
                    else "${pagerState.currentPage + 1} / ${screenshotUrls.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .testTag("screenshot_close_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close Viewer", tint = Color.White)
            }
        }
    }
}

// 19. RATINGS AND REVIEWS SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatingsAndReviewsScreen(
    app: ApplicationListing?,
    reviewsState: UiState<List<AppReview>>,
    currentUserId: String?,
    onSubmitReview: (rating: Int, comment: String, onDone: (Boolean) -> Unit) -> Unit,
    onFlagReview: (AppReview) -> Unit,
    onRequireSignIn: () -> Unit,
    onBack: () -> Unit
) {
    val reviews = (reviewsState as? UiState.Success)?.data ?: emptyList()
    val myExistingReview = reviews.firstOrNull { it.userId == currentUserId }

    var rating by remember(myExistingReview?.rating) { mutableIntStateOf((myExistingReview?.rating ?: 5L).toInt()) }
    var comment by remember(myExistingReview?.comment) { mutableStateOf(myExistingReview?.comment ?: "") }
    var submitting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ratings & Reviews") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Rating Summary
            if (app != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (app.reviewCount > 0) String.format("%.1f", app.averageRating) else "0.0",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${reviews.size} reviews",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(20.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                (5 downTo 1).forEach { star ->
                                    val count = reviews.count { it.rating.toInt() == star }
                                    val fraction = if (reviews.isNotEmpty()) count.toFloat() / reviews.size.toFloat() else 0f
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("$star", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(14.dp))
                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(6.dp)
                                                .clip(CircleShape),
                                            color = AmberPending
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Write / Edit Review Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (myExistingReview != null) "Edit Your Review" else "Write a Review",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (currentUserId == null) {
                            Text(
                                text = "Log in with your email and password to rate and review applications.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onRequireSignIn, modifier = Modifier.fillMaxWidth()) {
                                Text("Login to Review")
                            }
                        } else if (app?.demoListing == true) {
                            Text(
                                text = "Demo listings are read-only preview records.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (1..5).forEach { star ->
                                    IconButton(
                                        onClick = { rating = star },
                                        modifier = Modifier.testTag("review_star_$star")
                                    ) {
                                        Icon(
                                            imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                                            contentDescription = "$star stars",
                                            tint = AmberPending,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = comment,
                                onValueChange = { comment = it },
                                label = { Text("Your review (min 3 characters)") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_comment_input")
                            )
                            Button(
                                onClick = {
                                    submitting = true
                                    onSubmitReview(rating, comment) { submitting = false }
                                },
                                enabled = !submitting && comment.trim().length >= 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_submit_button")
                            ) {
                                Text(
                                    if (submitting) "Saving..."
                                    else if (myExistingReview != null) "Update Review"
                                    else "Publish Review"
                                )
                            }
                        }
                    }
                }
            }

            if (reviews.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.RateReview,
                        title = "No Reviews Yet",
                        subtitle = "User ratings and feedback will appear here."
                    )
                }
            } else {
                items(reviews, key = { it.id }) { review ->
                    ReviewCard(
                        review = review,
                        onFlagClick = if (currentUserId != null && review.userId != currentUserId) {
                            { onFlagReview(review) }
                        } else null
                    )
                }
            }
        }
    }
}

// 20. REPORT APPLICATION SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportApplicationScreen(
    app: ApplicationListing?,
    isSignedIn: Boolean,
    onSubmitReport: (reason: String, details: String, onDone: (Boolean) -> Unit) -> Unit,
    onRequireSignIn: () -> Unit,
    onBack: () -> Unit
) {
    val reasons = listOf(
        "Suspicious or Malicious APK",
        "Fake App or Impersonation",
        "Broken or Corrupted Package",
        "Copyright or Trademark Violation",
        "Inappropriate or Misleading Content"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Report Application") },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (app != null) {
                Text(
                    text = "Reporting: ${app.name} (${app.packageName})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!isSignedIn) {
                EmptyStateCard(
                    icon = Icons.Default.Flag,
                    title = "Login Required",
                    subtitle = "Please log in with your account to submit moderation reports.",
                    actionLabel = "Login",
                    onActionClick = onRequireSignIn
                )
                return@Column
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    reasons.forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedReason = reason }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(reason, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                label = { Text("Describe the issue (min 5 characters)") },
                minLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_details_input")
            )

            Button(
                onClick = {
                    submitting = true
                    onSubmitReport(selectedReason, details) { success ->
                        submitting = false
                        if (success) onBack()
                    }
                },
                enabled = !submitting && details.trim().length >= 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("report_submit_button"),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
            ) {
                Text(if (submitting) "Submitting Report..." else "Submit Report")
            }
        }
    }
}

@Composable
private fun ReviewCard(
    review: AppReview,
    onFlagClick: (() -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(review.username, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(review.rating.toInt().coerceIn(1, 5)) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = AmberPending,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (onFlagClick != null) {
                        IconButton(onClick = onFlagClick, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "Report Review",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(review.comment, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

private fun formatDate(ts: Timestamp?): String {
    if (ts == null) return "Recently"
    val fmt = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    return fmt.format(ts.toDate())
}
