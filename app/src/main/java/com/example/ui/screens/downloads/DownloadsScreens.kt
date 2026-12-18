package com.example.ui.screens.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.ui.components.AppIconThumb
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletPrimary
import com.example.util.ApkParser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 15. DOWNLOAD MANAGER SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadManagerScreen(
    downloads: List<DownloadEntity>,
    onInstallClick: (DownloadEntity) -> Unit,
    onCancelClick: (String) -> Unit,
    onRetryClick: (DownloadEntity) -> Unit,
    onDeleteClick: (DownloadEntity) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAppDetails: (String) -> Unit
) {
    val active = downloads.filter {
        it.downloadStatus == DownloadStatus.DOWNLOADING ||
            it.downloadStatus == DownloadStatus.QUEUED ||
            it.downloadStatus == DownloadStatus.VERIFYING
    }
    val readyOrFailed = downloads.filter { it !in active }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Download Manager") },
                actions = {
                    TextButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("downloads_history_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("History")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (downloads.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Download,
                        title = "No Downloads Yet",
                        subtitle = "Downloaded APKs are verified with SHA-256 and listed here for quick installation via Android Package Installer."
                    )
                }
            } else {
                if (active.isNotEmpty()) {
                    item {
                        Text("Active Downloads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(active, key = { it.id }) { item ->
                        DownloadCard(
                            item = item,
                            onInstallClick = { onInstallClick(item) },
                            onCancelClick = { onCancelClick(item.id) },
                            onRetryClick = { onRetryClick(item) },
                            onDeleteClick = { onDeleteClick(item) },
                            onOpenAppDetails = { onOpenAppDetails(item.appId) }
                        )
                    }
                }
                if (readyOrFailed.isNotEmpty()) {
                    item {
                        Text("Downloaded Packages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(readyOrFailed, key = { it.id }) { item ->
                        DownloadCard(
                            item = item,
                            onInstallClick = { onInstallClick(item) },
                            onCancelClick = { onCancelClick(item.id) },
                            onRetryClick = { onRetryClick(item) },
                            onDeleteClick = { onDeleteClick(item) },
                            onOpenAppDetails = { onOpenAppDetails(item.appId) }
                        )
                    }
                }
            }
        }
    }
}

// 16. DOWNLOAD HISTORY SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadHistoryScreen(
    downloads: List<DownloadEntity>,
    onInstallClick: (DownloadEntity) -> Unit,
    onRetryClick: (DownloadEntity) -> Unit,
    onDeleteClick: (DownloadEntity) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    val completedOrEnded = downloads.filter {
        it.downloadStatus != DownloadStatus.DOWNLOADING && it.downloadStatus != DownloadStatus.QUEUED
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Download History") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (completedOrEnded.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("Clear", color = CrimsonAlert)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (completedOrEnded.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = "Download History Empty",
                    subtitle = "Completed and past APK downloads will appear chronologically here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(completedOrEnded, key = { it.id }) { item ->
                    val fileExists = item.localFilePath.isNotBlank() && File(item.localFilePath).exists()
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIconThumb(iconUrl = item.iconUrl, appName = item.appName, size = 48.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "v${item.versionName} • ${ApkParser.formatBytes(item.totalBytes)} • ${formatMillis(item.updatedAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteClick(item) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete record")
                                }
                            }
                            if (item.sha256Verified) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "SHA-256 Verified: ${item.actualSha256.take(20)}...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldVerified
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (fileExists && item.sha256Verified) {
                                    Button(onClick = { onInstallClick(item) }, modifier = Modifier.weight(1f)) {
                                        Text("Install")
                                    }
                                } else {
                                    OutlinedButton(onClick = { onRetryClick(item) }, modifier = Modifier.weight(1f)) {
                                        Text("Re-download")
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

@Composable
private fun DownloadCard(
    item: DownloadEntity,
    onInstallClick: () -> Unit,
    onCancelClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onOpenAppDetails: () -> Unit
) {
    val fileExists = item.localFilePath.isNotBlank() && File(item.localFilePath).exists()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconThumb(iconUrl = item.iconUrl, appName = item.appName, size = 54.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("v${item.versionName} • ${item.packageName}", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove")
                }
            }

            when (item.downloadStatus) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED, DownloadStatus.VERIFYING -> {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = VioletPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${(item.progressFraction * 100).toInt()}% • ${ApkParser.formatBytes(item.downloadedBytes)} / ${ApkParser.formatBytes(item.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        TextButton(onClick = onCancelClick) {
                            Text("Cancel", color = CrimsonAlert)
                        }
                    }
                }

                DownloadStatus.COMPLETED -> {
                    if (item.sha256Verified) {
                        Surface(color = EmeraldContainer, shape = MaterialTheme.shapes.small) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SHA-256 & APK Metadata Verified", style = MaterialTheme.typography.labelMedium, color = EmeraldVerified)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = if (fileExists) onInstallClick else onRetryClick,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                        ) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (fileExists) "Install APK" else "Re-download")
                        }
                        OutlinedButton(onClick = onOpenAppDetails) {
                            Text("Details")
                        }
                    }
                }

                DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                    Text(
                        text = item.errorMessage.ifBlank { "Download interrupted" },
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert
                    )
                    Button(onClick = onRetryClick, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry Download")
                    }
                }
            }
        }
    }
}

private fun formatMillis(ms: Long): String {
    val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}
