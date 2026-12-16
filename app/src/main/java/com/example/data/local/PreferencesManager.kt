package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mgDataStore: DataStore<Preferences> by preferencesDataStore(name = "mg_streaming_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val USER_AVATAR_URL = stringPreferencesKey("user_avatar_url")
        val IS_GUEST = booleanPreferencesKey("is_guest")

        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_streaming")
        val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val PLAYBACK_SPEED = floatPreferencesKey("preferred_playback_speed")
        val VIDRIFT_SERVER_ENABLED = booleanPreferencesKey("vidrift_server_enabled")
    }

    val userProfileFlow: Flow<UserProfile?> = context.mgDataStore.data.map { prefs ->
        val id = prefs[Keys.USER_ID]
        val isGuest = prefs[Keys.IS_GUEST] ?: true
        if (id == null && isGuest) {
            UserProfile(
                id = "guest",
                email = "guest@mgstreaming.app",
                displayName = "Guest Viewer",
                avatarUrl = null,
                isGuest = true
            )
        } else if (id != null) {
            UserProfile(
                id = id,
                email = prefs[Keys.USER_EMAIL].orEmpty(),
                displayName = prefs[Keys.USER_DISPLAY_NAME].orEmpty().ifBlank { "M.G Member" },
                avatarUrl = prefs[Keys.USER_AVATAR_URL],
                isGuest = isGuest
            )
        } else {
            null
        }
    }

    val appSettingsFlow: Flow<AppSettings> = context.mgDataStore.data.map { prefs ->
        AppSettings(
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            wifiOnlyStreaming = prefs[Keys.WIFI_ONLY] ?: false,
            subtitlesEnabled = prefs[Keys.SUBTITLES_ENABLED] ?: true,
            preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "Auto",
            preferredPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            vidriftServerEnabled = prefs[Keys.VIDRIFT_SERVER_ENABLED] ?: false
        )
    }

    suspend fun setGuestMode() {
        context.mgDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = "guest"
            prefs[Keys.USER_EMAIL] = "guest@mgstreaming.app"
            prefs[Keys.USER_DISPLAY_NAME] = "Guest Viewer"
            prefs.remove(Keys.USER_AVATAR_URL)
            prefs[Keys.IS_GUEST] = true
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.mgDataStore.edit { prefs ->
            val current = AppSettings(
                autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
                wifiOnlyStreaming = prefs[Keys.WIFI_ONLY] ?: false,
                subtitlesEnabled = prefs[Keys.SUBTITLES_ENABLED] ?: true,
                preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "Auto",
                preferredPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
                vidriftServerEnabled = prefs[Keys.VIDRIFT_SERVER_ENABLED] ?: false
            )
            val updated = transform(current)
            prefs[Keys.AUTO_PLAY_NEXT] = updated.autoPlayNextEpisode
            prefs[Keys.WIFI_ONLY] = updated.wifiOnlyStreaming
            prefs[Keys.SUBTITLES_ENABLED] = updated.subtitlesEnabled
            prefs[Keys.PREFERRED_QUALITY] = updated.preferredQuality
            prefs[Keys.PLAYBACK_SPEED] = updated.preferredPlaybackSpeed
            prefs[Keys.VIDRIFT_SERVER_ENABLED] = updated.vidriftServerEnabled
        }
    }
}
