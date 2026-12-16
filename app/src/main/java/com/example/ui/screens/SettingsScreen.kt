package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Pending
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.mgGlassSurface
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSuccessGreen
import com.example.ui.theme.MgSurfaceCard
import com.example.ui.theme.MgSurfaceGlass
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.AccountViewModel

@Composable
fun SettingsScreen(
    viewModel: AccountViewModel,
    onBackClick: () -> Unit
) {
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val status = viewModel.configStatus

    MgAtmosphericBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MgTextPrimary)
                }
                Text("App Settings", style = MaterialTheme.typography.headlineMedium, color = MgTextPrimary)
            }

            // Frosted Glass Playback Preferences
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .mgGlassSurface(shape = RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Playback & Streaming", style = MaterialTheme.typography.titleMedium, color = MgTextPrimary)

                SettingToggleRow(
                    title = "Auto-Play Next Episode",
                    subtitle = "Automatically queue the next episode when one finishes",
                    checked = settings.autoPlayNextEpisode,
                    onCheckedChange = { checked ->
                        viewModel.updateSettings { it.copy(autoPlayNextEpisode = checked) }
                    }
                )
                SettingToggleRow(
                    title = "Subtitles By Default",
                    subtitle = "Enable embedded HLS/DASH captions automatically",
                    checked = settings.subtitlesEnabled,
                    onCheckedChange = { checked ->
                        viewModel.updateSettings { it.copy(subtitlesEnabled = checked) }
                    }
                )
                SettingToggleRow(
                    title = "Wi-Fi Only Streaming",
                    subtitle = "Save mobile data when streaming high bitrate video",
                    checked = settings.wifiOnlyStreaming,
                    onCheckedChange = { checked ->
                        viewModel.updateSettings { it.copy(wifiOnlyStreaming = checked) }
                    }
                )

                Text("Default Quality", style = MaterialTheme.typography.titleSmall, color = MgTextPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Auto", "1080p", "720p", "480p")) { quality ->
                        GlassFilterChip(
                            label = quality,
                            selected = settings.preferredQuality == quality,
                            onClick = { viewModel.updateSettings { it.copy(preferredQuality = quality) } }
                        )
                    }
                }

                Text("Default Playback Speed", style = MaterialTheme.typography.titleSmall, color = MgTextPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) { speed ->
                        GlassFilterChip(
                            label = "${speed}x",
                            selected = settings.preferredPlaybackSpeed == speed,
                            onClick = { viewModel.updateSettings { it.copy(preferredPlaybackSpeed = speed) } }
                        )
                    }
                }
            }

            // Frosted Glass Backend & API Integration Status
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .mgGlassSurface(shape = RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Streaming & Metadata APIs", style = MaterialTheme.typography.titleMedium, color = MgTextPrimary)
                IntegrationStatusRow(
                    name = "CinePulse Unified Movie API",
                    configured = status.cinePulseConfigured,
                    detail = if (status.cinePulseConfigured) "Connected · Movies, Series, Anime & Streams" else "Set CINEPULSE_API_KEY in local .env"
                )
                IntegrationStatusRow(
                    name = "TMDB Movies & Series API",
                    configured = status.tmdbConfigured,
                    detail = if (status.tmdbConfigured) "Connected via Secrets" else "Set TMDB_API_KEY in Secrets"
                )
                IntegrationStatusRow(
                    name = "AniList GraphQL Anime API",
                    configured = status.aniListAvailable,
                    detail = "Live (no API key required)"
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Package: com.mg.streaming • Engine: AndroidX Media3 ExoPlayer",
                    style = MaterialTheme.typography.labelSmall,
                    color = MgTextSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MgTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MgTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MgNeonRed)
        )
    }
}

@Composable
private fun IntegrationStatusRow(
    name: String,
    configured: Boolean,
    detail: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (configured) Icons.Default.CheckCircle else Icons.Outlined.Pending,
            contentDescription = null,
            tint = if (configured) MgSuccessGreen else MgNeonRed
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = MgTextPrimary)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MgTextSecondary)
        }
    }
}
