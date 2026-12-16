package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.download.DownloadRepository
import com.example.download.DownloadStatus
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import java.io.File

@Composable
fun DownloadsScreen(repository: DownloadRepository) {
    val downloads by repository.items.collectAsStateWithLifecycle()
    var playingPath by remember { mutableStateOf<String?>(null) }
    var playingTitle by remember { mutableStateOf("") }
    MgAtmosphericBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 24.dp)) {
            Text("Downloads", style = MaterialTheme.typography.headlineMedium, color = MgTextPrimary)
            Text("Saved videos available offline", color = MgTextSecondary)
            Spacer(Modifier.height(18.dp))
            if (downloads.isEmpty()) {
                Text("No downloads yet", color = MgTextSecondary, modifier = Modifier.padding(top = 30.dp))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(downloads, key = { it.id }) { item ->
                        Column(Modifier.fillMaxWidth().background(Color(0xFF171522), RoundedCornerShape(18.dp)).padding(16.dp)) {
                            Text(item.title, color = MgTextPrimary, style = MaterialTheme.typography.titleMedium)
                            Text("${item.quality} • ${item.status.name.lowercase().replace('_',' ')}", color = MgTextSecondary)
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(progress = { item.progress }, modifier = Modifier.fillMaxWidth())
                            Text(if (item.totalBytes > 0) "${item.downloadedBytes / 1048576} MB / ${item.totalBytes / 1048576} MB" else "${item.downloadedBytes / 1048576} MB",
                                color = MgTextSecondary, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                when (item.status) {
                                    DownloadStatus.COMPLETED -> Button(onClick = {
                                        if (File(item.filePath).exists()) { playingTitle = item.title; playingPath = item.filePath }
                                    }) { Text("Play") }
                                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> Button(onClick = { repository.pause(item.id) }) { Text("Pause") }
                                    else -> Button(onClick = { repository.resume(item.id) }) { Text("Resume") }
                                }
                                Button(onClick = { repository.cancel(item.id) }) { Text("Cancel") }
                            }
                            item.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
    playingPath?.let { path ->
        OfflineVideoDialog(title = playingTitle, path = path, onDismiss = { playingPath = null })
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
    AlertDialog(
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
