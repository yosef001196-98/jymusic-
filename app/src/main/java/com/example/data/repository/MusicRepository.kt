package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.CountedArtist
import com.example.data.local.CountedSong
import com.example.data.local.ExcludedFolderEntity
import com.example.data.local.PlayEventEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.local.PlaylistSongRow
import com.example.data.local.QueueStore
import com.example.data.local.SongMetaEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.media.AudioScanner
import com.example.data.model.Song
import com.example.data.model.SongFolder
import com.example.data.model.UserPreferences
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlaylistUiModel(
    val id: Long,
    val name: String,
    val songCount: Int,
    val firstSongArtUri: String?,
    val albumArts: List<String> = emptyList(),
    val songIds: List<String> = emptyList()
)

class MusicRepository(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val database = AppDatabase.getDatabase(context)
    private val songMetaDao = database.songMetaDao()
    private val playlistDao = database.playlistDao()
    private val playEventDao = database.playEventDao()
    private val queueStore = QueueStore(context)
    private val scanner = AudioScanner(context)
    val preferencesDataStore = UserPreferencesDataStore(context)

    val userPreferences: StateFlow<UserPreferences> = preferencesDataStore.preferencesFlow
        .stateIn(scope, SharingStarted.Eagerly, UserPreferences())

    private val _rawDeviceSongs = MutableStateFlow<List<Song>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    // Songs the user hid from the library. Kept in a small preferences file; nothing is deleted.
    private val hiddenPrefs = context.getSharedPreferences("jym_hidden", Context.MODE_PRIVATE)
    private val _hiddenIds = MutableStateFlow<Set<String>>(hiddenPrefs.getStringSet("ids", emptySet()) ?: emptySet())

    fun hideSongs(ids: Collection<String>) {
        val next = _hiddenIds.value + ids
        hiddenPrefs.edit().putStringSet("ids", next).apply()
        _hiddenIds.value = next
    }

    /** Hiding has to be reversible, so the library can show a way back. */
    val hiddenCount: StateFlow<Int> = _hiddenIds
        .map { it.size }
        .stateIn(scope, SharingStarted.Eagerly, _hiddenIds.value.size)

    fun unhideAll() {
        hiddenPrefs.edit().remove("ids").apply()
        _hiddenIds.value = emptySet()
    }

    val excludedFolders: Flow<List<ExcludedFolderEntity>> = playlistDao.getExcludedFolders()

    // Flow of all songs merging scanner results and Room metadata
    val allSongs: StateFlow<List<Song>> = combine(
        _rawDeviceSongs,
        songMetaDao.getAllSongs(),
        _hiddenIds
    ) { scannedList, dbMetaList, hidden ->
        val metaMap = dbMetaList.associateBy { it.songId }
        // Paint the library we already know about while the device scan is still running, so a
        // cold start shows real songs instead of an empty screen (or the demo showcase).
        val baseList = when {
            scannedList.isNotEmpty() -> scannedList
            dbMetaList.isNotEmpty() -> dbMetaList.map { it.toSong() }
            else -> emptyList()
        }

        // A track saved in several folders is one track: if any copy is liked, all are.
        val likedKeys = baseList
            .filter { metaMap[it.id]?.isLiked == true }
            .map { trackKey(it.title, it.artist, it.durationMs) }
            .toSet()
        baseList.map { song ->
            val meta = metaMap[song.id]
            if (meta != null) {
                song.copy(
                    title = meta.title.ifBlank { song.title },
                    artist = meta.artist.ifBlank { song.artist },
                    isLiked = trackKey(song.title, song.artist, song.durationMs) in likedKeys,
                    playCount = meta.playCount,
                    lastPlayed = meta.lastPlayed,
                    lyrics = meta.lyrics ?: song.lyrics
                )
            } else {
                song.copy(isLiked = trackKey(song.title, song.artist, song.durationMs) in likedKeys)
            }
        }
            .filter { it.id !in hidden }
            // The same track saved in several folders shows up once. Same title, artist and length
            // (to the second) count as the same track; a liked copy wins.
            .sortedByDescending { it.isLiked }
            .distinctBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}|${it.durationMs / 1000}" }
            .sortedBy { it.title.lowercase() }
    }
        // Merging and sorting a few thousand songs must not run on the main thread.
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    // Group songs into Folders
    val songFolders: StateFlow<List<SongFolder>> = allSongs.combine(_rawDeviceSongs) { songs, _ ->
        songs.groupBy { it.folderName }.map { (folderName, folderSongs) ->
            SongFolder(
                name = folderName,
                path = folderSongs.firstOrNull()?.folderPath ?: "",
                songs = folderSongs
            )
        }.sortedBy { it.name.lowercase() }
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    val customPlaylists: Flow<List<PlaylistEntity>> = playlistDao.getAllPlaylists()

    // Every playlist/song link in one query.
    val playlistRefs: Flow<List<PlaylistSongRow>> = playlistDao.getAllPlaylistRefs()

    init {
        scope.launch {
            scanDeviceTracks()
        }
    }

    /** Rebuilds the library from the device and returns how many audio files were found. */
    suspend fun scanDeviceTracks(): Int = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val excludedPaths = playlistDao.getExcludedFolders().first().map { it.folderPath }.toSet()
            val deviceTracks = scanner.scanDeviceAudio(excludedPaths)
            _rawDeviceSongs.value = deviceTracks

            if (deviceTracks.isNotEmpty()) {
                val entities = deviceTracks.map { song ->
                    SongMetaEntity(
                        songId = song.id,
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        durationMs = song.durationMs,
                        uriString = song.uriString,
                        albumArtUri = song.albumArtUri,
                        folderName = song.folderName,
                        folderPath = song.folderPath,
                        dateAdded = song.dateAdded,
                        isDemo = false
                    )
                }
                // New ids only - existing rows keep likes, lyrics, play counts and edited tags.
                songMetaDao.insertSongsIfNew(entities)
                songMetaDao.updateScannedFieldsBulk(entities)
            }
            deviceTracks.size
        } catch (e: Exception) {
            e.printStackTrace()
            0
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun toggleLike(song: Song) = withContext(Dispatchers.IO) {
        // Every copy of the same track shares one liked state. Read the stored flags, not the
        // caller's copy, which can be stale.
        val key = trackKey(song.title, song.artist, song.durationMs)
        val copies = (_rawDeviceSongs.value + song).filter { trackKey(it.title, it.artist, it.durationMs) == key }
            .distinctBy { it.id }
        val anyLiked = copies.any { songMetaDao.getSongById(it.id)?.isLiked == true }
        val newLiked = !anyLiked
        copies.forEach {
            ensureSongEntityExists(it)
            songMetaDao.updateLiked(it.id, newLiked)
        }
        newLiked
    }

    suspend fun recordSongPlayed(song: Song) = withContext(Dispatchers.IO) {
        ensureSongEntityExists(song)
        val now = System.currentTimeMillis()
        songMetaDao.incrementPlayCount(song.id, now)
        // One row per play, so the last-30-days page has real history to count.
        runCatching {
            playEventDao.insert(PlayEventEntity(songId = song.id, artist = song.artist, playedAt = now))
            // Anything older than a year is never asked for, and the table should not grow forever.
            playEventDao.deleteOlderThan(now - 365L * 24 * 60 * 60 * 1000)
        }
    }

    suspend fun setLibrarySort(sort: String) = withContext(Dispatchers.IO) {
        preferencesDataStore.setLibrarySort(sort)
    }

    /** Top tracks and artists of the last [days] days, counted from the local play history. */
    suspend fun topSongsSince(since: Long, limit: Int = 30): List<CountedSong> =
        withContext(Dispatchers.IO) { playEventDao.topSongsSince(since, limit) }

    suspend fun topArtistsSince(since: Long, limit: Int = 10): List<CountedArtist> =
        withContext(Dispatchers.IO) { playEventDao.topArtistsSince(since, limit) }

    suspend fun setLyricFontScale(scale: Float) = withContext(Dispatchers.IO) {
        preferencesDataStore.setLyricFontScale(scale)
    }

    suspend fun setCrossfade(enabled: Boolean) = withContext(Dispatchers.IO) {
        preferencesDataStore.setCrossfade(enabled)
    }

    suspend fun saveLastPlayed(songId: String, positionMs: Long) = withContext(Dispatchers.IO) {
        preferencesDataStore.setLastPlayed(songId, positionMs)
    }

    /** The whole queue, in order, so closing the app no longer throws the session away. */
    suspend fun saveQueue(queue: List<Song>, index: Int) = withContext(Dispatchers.IO) {
        queueStore.save(queue, index)
    }

    suspend fun savedQueue(): Pair<List<Song>, Int>? = withContext(Dispatchers.IO) {
        queueStore.load()
    }

    suspend fun lastPlayed(): Pair<String?, Long> = withContext(Dispatchers.IO) {
        preferencesDataStore.lastPlayed()
    }

    suspend fun saveLyrics(songId: String, lyrics: String) = withContext(Dispatchers.IO) {
        songMetaDao.updateLyrics(songId, lyrics)
    }

    suspend fun updateSongMetadata(songId: String, newTitle: String, newArtist: String) = withContext(Dispatchers.IO) {
        songMetaDao.updateMetadata(songId, newTitle.trim(), newArtist.trim())
    }

    /** Writes a cropped square cover into the app's own storage and returns its file:// uri. */
    suspend fun saveCoverImage(songId: String, square: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, COVERS_DIR).apply { mkdirs() }
            val file = File(dir, "cover_${songId.hashCode()}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out -> square.compress(Bitmap.CompressFormat.JPEG, 88, out) }
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    /** Points a song at a picked cover. Any earlier picked cover file is removed. */
    suspend fun setSongArtOverride(songId: String, coverUri: String) = withContext(Dispatchers.IO) {
        val previous = songMetaDao.getSongById(songId)?.artOverride
        songMetaDao.updateArtOverride(songId, coverUri)
        if (previous != null && previous != coverUri) deleteCoverFile(previous)
    }

    /** Drops the picked cover so the song shows its album art again. */
    suspend fun clearSongArtOverride(songId: String) = withContext(Dispatchers.IO) {
        val previous = songMetaDao.getSongById(songId)?.artOverride
        songMetaDao.updateArtOverride(songId, null)
        if (previous != null) deleteCoverFile(previous)
    }

    // Only files this app wrote into its own covers folder are ever deleted.
    private fun deleteCoverFile(uri: String) {
        runCatching {
            val path = Uri.parse(uri).path ?: return
            val covers = File(context.filesDir, COVERS_DIR)
            val file = File(path)
            if (file.parentFile?.absolutePath == covers.absolutePath) file.delete()
        }
    }

    suspend fun createPlaylist(name: String, initialSongIds: List<String> = emptyList()): Long =
        withContext(Dispatchers.IO) {
            val pl = PlaylistEntity(name = name.trim())
            val plId = playlistDao.insertPlaylist(pl)
            initialSongIds.forEach { sId ->
                playlistDao.insertCrossRef(PlaylistSongCrossRef(playlistId = plId, songId = sId))
            }
            plId
        }

    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<String>) =
        withContext(Dispatchers.IO) {
            songIds.forEach { sId ->
                playlistDao.insertCrossRef(PlaylistSongCrossRef(playlistId = playlistId, songId = sId))
            }
        }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) =
        withContext(Dispatchers.IO) {
            playlistDao.removeCrossRef(playlistId, songId)
        }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(playlistId)
        playlistDao.clearPlaylistItems(playlistId)
    }

    fun getSongsForPlaylist(playlistId: Long): Flow<List<Song>> {
        return playlistDao.getSongsForPlaylist(playlistId).map { entities ->
            entities.map { it.toSong() }
        }
    }

    fun getPlaylistSongIds(playlistId: Long): Flow<List<String>> {
        return playlistDao.getSongIdsForPlaylist(playlistId)
    }

    suspend fun excludeFolder(path: String, name: String) = withContext(Dispatchers.IO) {
        playlistDao.insertExcludedFolder(ExcludedFolderEntity(folderPath = path, folderName = name))
        scanDeviceTracks()
    }

    suspend fun removeExcludedFolder(path: String) = withContext(Dispatchers.IO) {
        playlistDao.removeExcludedFolder(path)
        scanDeviceTracks()
    }

    suspend fun deleteSong(song: Song) = withContext(Dispatchers.IO) {
        // Try the real file first. On Android 10+ the system refuses silently for files the app
        // does not own, so the row is removed either way and the user is told by the caller.
        try {
            context.contentResolver.delete(Uri.parse(song.uriString), null, null)
        } catch (e: Exception) {
            Log.w("MusicRepository", "Could not delete file for ${song.title}", e)
        }
        playlistDao.removeSongFromAllPlaylists(song.id)
        songMetaDao.deleteSong(song.id)
        _rawDeviceSongs.value = _rawDeviceSongs.value.filter { it.id != song.id }
    }

    suspend fun deleteSongs(songs: List<Song>) {
        songs.forEach { deleteSong(it) }
    }

    fun buildDeleteRequest(songs: List<Song>): android.content.IntentSender? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) return null
        return try {
            android.provider.MediaStore.createDeleteRequest(
                context.contentResolver,
                songs.map { Uri.parse(it.uriString) }
            ).intentSender
        } catch (e: Exception) {
            Log.w("MusicRepository", "Could not build delete request", e)
            null
        }
    }

    /** Android 11+ needs the user's confirmation before an app deletes someone else's audio file. */
    fun buildDeleteRequest(song: Song): android.content.IntentSender? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) return null
        return try {
            android.provider.MediaStore.createDeleteRequest(
                context.contentResolver,
                listOf(Uri.parse(song.uriString))
            ).intentSender
        } catch (e: Exception) {
            Log.w("MusicRepository", "Could not build delete request", e)
            null
        }
    }

    suspend fun updateProfile(name: String, avatarUri: Uri?) {
        preferencesDataStore.setProfileName(name)
        if (avatarUri != null) {
            preferencesDataStore.saveProfileAvatar(avatarUri)
        }
    }

    suspend fun clearProfileAvatar() {
        preferencesDataStore.clearProfileAvatar()
    }

    suspend fun setThemeMode(mode: String) {
        preferencesDataStore.setThemeMode(mode)
    }

    suspend fun setIgnoreShortTracks(ignore: Boolean) {
        preferencesDataStore.setIgnoreShortTracks(ignore)
        scanDeviceTracks()
    }

    suspend fun setPauseOnDisconnect(pause: Boolean) {
        preferencesDataStore.setPauseOnDisconnect(pause)
    }

    suspend fun setEqualizer(bass: Int, mid: Int, treble: Int) {
        preferencesDataStore.setEqualizer(bass, mid, treble)
    }

    suspend fun setPlaybackSpeed(speed: Float, preservePitch: Boolean) {
        preferencesDataStore.setPlaybackSpeed(speed, preservePitch)
    }

    suspend fun setShuffle(shuffle: Boolean) {
        preferencesDataStore.setShuffle(shuffle)
    }

    suspend fun setRepeatMode(mode: String) {
        preferencesDataStore.setRepeatMode(mode)
    }

    private suspend fun ensureSongEntityExists(song: Song) {
        val existing = songMetaDao.getSongById(song.id)
        if (existing == null) {
            songMetaDao.upsertSong(
                SongMetaEntity(
                    songId = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    durationMs = song.durationMs,
                    uriString = song.uriString,
                    albumArtUri = song.albumArtUri,
                    artOverride = song.artOverride,
                    folderName = song.folderName,
                    folderPath = song.folderPath,
                    dateAdded = song.dateAdded,
                    isDemo = song.isDemo
                )
            )
        }
    }
}

/**
 * One place that turns a stored row back into a playable song.
 *
 * A picked cover wins over the scanned album art here and only here, so the list, the mini player,
 * Now Playing, the queue, the widget and the selection rows all show it without knowing it exists.
 */
private fun SongMetaEntity.toSong(): Song = Song(
    id = songId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    uriString = uriString,
    albumArtUri = artOverride ?: albumArtUri,
    artOverride = artOverride,
    folderName = folderName,
    folderPath = folderPath,
    playCount = playCount,
    lastPlayed = lastPlayed,
    dateAdded = dateAdded,
    isLiked = isLiked,
    lyrics = lyrics,
    isDemo = isDemo
)

private const val COVERS_DIR = "covers"

private fun trackKey(title: String, artist: String, durationMs: Long): String =
    "${title.trim().lowercase()}|${artist.trim().lowercase()}|${durationMs / 1000}"
