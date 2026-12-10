package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val Context.dataStore by preferencesDataStore(name = "jy_music_user_prefs")

class UserPreferencesDataStore(private val context: Context) {

    private val KEY_THEME = stringPreferencesKey("theme_mode")
    private val KEY_IGNORE_SHORT = booleanPreferencesKey("ignore_short_tracks")
    private val KEY_PAUSE_DISCONNECT = booleanPreferencesKey("pause_on_disconnect")
    private val KEY_PROFILE_NAME = stringPreferencesKey("profile_name")
    private val KEY_AVATAR_PATH = stringPreferencesKey("profile_avatar_path")
    private val KEY_EQ_BASS = intPreferencesKey("eq_bass")
    private val KEY_EQ_MID = intPreferencesKey("eq_mid")
    private val KEY_EQ_TREBLE = intPreferencesKey("eq_treble")
    private val KEY_SPEED = floatPreferencesKey("playback_speed")
    private val KEY_PRESERVE_PITCH = booleanPreferencesKey("preserve_pitch")
    private val KEY_SHUFFLE = booleanPreferencesKey("shuffle")
    private val KEY_REPEAT = stringPreferencesKey("repeat_mode")

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[KEY_THEME] ?: "DARK",
            ignoreShortTracks = prefs[KEY_IGNORE_SHORT] ?: true,
            pauseOnDisconnect = prefs[KEY_PAUSE_DISCONNECT] ?: true,
            profileName = prefs[KEY_PROFILE_NAME] ?: "",
            profileAvatarUri = prefs[KEY_AVATAR_PATH],
            equalizerBass = prefs[KEY_EQ_BASS] ?: 0,
            equalizerMid = prefs[KEY_EQ_MID] ?: 0,
            equalizerTreble = prefs[KEY_EQ_TREBLE] ?: 0,
            playbackSpeed = prefs[KEY_SPEED] ?: 1.0f,
            preservePitch = prefs[KEY_PRESERVE_PITCH] ?: true,
            shuffle = prefs[KEY_SHUFFLE] ?: false,
            repeatMode = prefs[KEY_REPEAT] ?: "OFF"
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[KEY_THEME] = mode }
    }

    suspend fun setIgnoreShortTracks(ignore: Boolean) {
        context.dataStore.edit { it[KEY_IGNORE_SHORT] = ignore }
    }

    suspend fun setPauseOnDisconnect(pause: Boolean) {
        context.dataStore.edit { it[KEY_PAUSE_DISCONNECT] = pause }
    }

    suspend fun setEqualizer(bass: Int, mid: Int, treble: Int) {
        context.dataStore.edit {
            it[KEY_EQ_BASS] = bass
            it[KEY_EQ_MID] = mid
            it[KEY_EQ_TREBLE] = treble
        }
    }

    suspend fun setPlaybackSpeed(speed: Float, preservePitch: Boolean) {
        context.dataStore.edit {
            it[KEY_SPEED] = speed
            it[KEY_PRESERVE_PITCH] = preservePitch
        }
    }

    suspend fun setShuffle(shuffle: Boolean) {
        context.dataStore.edit { it[KEY_SHUFFLE] = shuffle }
    }

    suspend fun setRepeatMode(mode: String) {
        context.dataStore.edit { it[KEY_REPEAT] = mode }
    }

    suspend fun setProfileName(name: String) {
        context.dataStore.edit { it[KEY_PROFILE_NAME] = name }
    }

    suspend fun clearProfileAvatar() = withContext(Dispatchers.IO) {
        context.dataStore.edit { it.remove(KEY_AVATAR_PATH) }
        File(context.filesDir, "jy_profile_avatar.jpg").delete()
    }

    suspend fun saveProfileAvatar(uri: Uri?): String? = withContext(Dispatchers.IO) {
        if (uri == null) {
            context.dataStore.edit { it.remove(KEY_AVATAR_PATH) }
            return@withContext null
        }

        try {
            val destinationFile = File(context.filesDir, "jy_profile_avatar.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destinationFile).use { output ->
                    input.copyTo(output)
                }
            }
            val savedPath = destinationFile.absolutePath
            context.dataStore.edit { it[KEY_AVATAR_PATH] = savedPath }
            savedPath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
