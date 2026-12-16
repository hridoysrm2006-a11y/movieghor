package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.download.DownloadItem
import com.example.download.DownloadRepository
import com.example.download.DownloadStatus
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import java.io.File

private enum class DownloadFilter { ALL, ACTIVE, COMPLETED }

@Composable
fun DownloadsScreen(repository: DownloadRepository) {
    val downloads by repository.items.collectAsStateWithLifecycle()
    var playingPath by remember { mutableStateOf<String?>(null) }
    var playingTitle by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }

    val activeCount = downloads.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
    val completedCount = downloads.count { it.status == DownloadStatus.COMPLETED }
    val visibleDownloads = downloads.filter {
        when (filter) {
            DownloadFilter.ALL -> true
            DownloadFilter.ACTIVE -> it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.PAUSED
            DownloadFilter.COMPLETED -> it.status == DownloadStatus.COMPLETED
        }
    }

    MgAtmosphericBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("My Downloads", style = MaterialTheme.typography.headlineMedium, color = MgTextPrimary)
                        Text("Watch your saved videos offline", style = MaterialTheme.typography.bodyMedium, color = MgTextSecondary)
                    }
                    Box(
                        modifier = Modifier.size(48.dp).background(Color(0x22E54865), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = MgNeonRed, modifier = Modifier.size(25.dp))
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DownloadSummaryCard("Total", downloads.size.toString(), Modifier.weight(1f))
                    DownloadSummaryCard("Downloading", activeCount.toString(), Modifier.weight(1f))
                    DownloadSummaryCard("Ready offline", completedCount.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF171522), RoundedCornerShape(16.dp)).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DownloadFilter.entries.forEach { option ->
                        val selected = filter == option
                        TextButton(
                            onClick = { filter = option },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                when (option) {
                                    DownloadFilter.ALL -> "All"
                                    DownloadFilter.ACTIVE -> "In progress"
                                    DownloadFilter.COMPLETED -> "Completed"
                                },
                                color = if (selected) MgNeonRed else MgTextSecondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
            if (visibleDownloads.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 42.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(76.dp).background(Color(0x22E54865), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = MgNeonRed, modifier = Modifier.size(36.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            if (downloads.isEmpty()) "Nothing downloaded yet" else "No items in this section",
                            style = MaterialTheme.typography.titleMedium,
                            color = MgTextPrimary
                        )
                        Text(
                            "Choose a video quality and download it to watch later.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MgTextSecondary
                        )
                    }
                }
            } else {
                items(visibleDownloads, key = { it.id }) { item ->
                    DownloadItemCard(
                        item = item,
                        onPlay = {
                            if (File(item.filePath).exists()) {
                                playingTitle = item.title
                                playingPath = item.filePath
                            }
                        },
                        onPause = { repository.pause(item.id) },
                        onResume = { repository.resume(item.id) },
                        onDelete = { repository.cancel(item.id) }
                    )
                }
            }
        }
    }

    playingPath?.let { path ->
        OfflineVideoDialog(title = playingTitle, path = path, onDismiss = { playingPath = null })
    }
}

@Composable
private fun DownloadSummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1928))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MgTextPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MgTextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadItem,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val completed = item.status == DownloadStatus.COMPLETED
    val active = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED
    val statusText = when (item.status) {
        DownloadStatus.QUEUED -> "Waiting"
        DownloadStatus.DOWNLOADING -> "Downloading"
        DownloadStatus.PAUSED -> "Paused"
        DownloadStatus.COMPLETED -> "Available offline"
        DownloadStatus.FAILED -> "Failed"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF191725))
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(58.dp).background(Color(0x22E54865), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (completed) Icons.Default.CheckCircle else Icons.Default.Movie,
                        contentDescription = null,
                        tint = if (completed) Color(0xFF51D69A) else MgNeonRed,
                        modifier = Modifier.size(29.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = MgTextPrimary, maxLines = 2)
                    Text(item.quality, style = MaterialTheme.typography.labelMedium, color = MgTextSecondary)
                }
                Text(
                    statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (completed) Color(0xFF51D69A) else if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else MgTextSecondary
                )
            }
            if (!completed) {
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MgNeonRed,
                    trackColor = Color(0xFF343141)
                )
                Text(
                    if (item.totalBytes > 0) "${item.downloadedBytes / 1048576} MB of ${item.totalBytes / 1048576} MB"
                    else "${item.downloadedBytes / 1048576} MB downloaded",
                    style = MaterialTheme.typography.labelSmall,
                    color = MgTextSecondary
                )
            } else {
                Text("Saved on this device • Ready to play", style = MaterialTheme.typography.labelSmall, color = MgTextSecondary)
            }
            item.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    completed -> Button(onClick = onPlay, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("  Play")
                    }
                    active -> TextButton(onClick = onPause) {
                        Icon(Icons.Default.Pause, contentDescription = null)
                        Text(" Pause")
                    }
                    else -> Button(onClick = onResume, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("  Resume")
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MgTextSecondary)
                    Text(" Remove", color = MgTextSecondary)
                }
            }
        }
    }
}

@Composable
private fun OfflineVideoDialog(title: String, path: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(File(path))))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            AndroidView(
                factory = { viewContext -> PlayerView(viewContext).apply { this.player = player; useController = true } },
                update = { it.player = player },
                modifier = Modifier.fillMaxWidth().height(220.dp)
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
