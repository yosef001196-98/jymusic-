package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PlaylistEntity
import com.example.data.lyrics.AutoLyricsRepository
import com.example.data.media.AudioPlayerManager
import com.example.data.media.PlayerState
import com.example.data.model.EqualizerSettings
import com.example.data.model.PlaybackSpeedSettings
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.model.SongFolder
import com.example.data.model.UserPreferences
import com.example.data.repository.MusicRepository
import com.example.data.repository.PlaylistUiModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class DetailView {
    data class PlaylistView(val title: String, val songs: List<Song>, val playlistId: Long? = null) : DetailView()
    data class ArtistView(val artist: String, val songs: List<Song>) : DetailView()
    data class AlbumView(val album: String, val songs: List<Song>) : DetailView()
    data class FolderView(val folderName: String, val songs: List<Song>) : DetailView()
}

// Folders are no longer a separate library section: every song lives in the one flat Songs list.
enum class MusicTab(val title: String) {
    SONGS("Songs"),
    TOP("Top"),
    PLAYLISTS("Playlists"),
    ARTISTS("Artists"),
    ALBUMS("Albums")
}

/** One track on the most-played page, with the count that put it there. */
data class TopSong(val song: Song, val plays: Int)

/** One artist on the most-played page. */
data class TopArtist(val name: String, val plays: Int, val artworkUri: String?)

/** What he actually listened to over the last 30 days, counted from the local play history. */
data class TopPlayed(
    val songs: List<TopSong> = emptyList(),
    val artists: List<TopArtist> = emptyList(),
    val loaded: Boolean = false
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application, viewModelScope)
    val playerManager = AudioPlayerManager(application, viewModelScope)

    val playerState: StateFlow<PlayerState> = playerManager.playerState
    val allSongs: StateFlow<List<Song>> = repository.allSongs
    val isScanning: StateFlow<Boolean> = repository.isScanning
    val hiddenCount: StateFlow<Int> = repository.hiddenCount
    val songFolders: StateFlow<List<SongFolder>> = repository.songFolders
    val userPreferences: StateFlow<UserPreferences> = repository.userPreferences
    // The songs list order, kept in preferences so it survives a restart.
    val librarySort: StateFlow<String> = repository.userPreferences
        .map { it.librarySort }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "A_Z")

    private val _selectedTab = MutableStateFlow(MusicTab.SONGS)
    val selectedTab: StateFlow<MusicTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchVisible = MutableStateFlow(false)
    val isSearchVisible: StateFlow<Boolean> = _isSearchVisible.asStateFlow()

    private val _selectedSongIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedSongIds: StateFlow<Set<String>> = _selectedSongIds.asStateFlow()

    private val _isSelecting = MutableStateFlow(false)
    val isSelecting: StateFlow<Boolean> = _isSelecting.asStateFlow()

    private val _detailView = MutableStateFlow<DetailView?>(null)
    val detailView: StateFlow<DetailView?> = _detailView.asStateFlow()

    private val _topPlayed = MutableStateFlow(TopPlayed())
    val topPlayed: StateFlow<TopPlayed> = _topPlayed.asStateFlow()

    private val _isNowPlayingExpanded = MutableStateFlow(false)
    val isNowPlayingExpanded: StateFlow<Boolean> = _isNowPlayingExpanded.asStateFlow()

    // Dialog & Sheet States
    val showEqualizerDialog = MutableStateFlow(false)
    val showSleepTimerDialog = MutableStateFlow(false)
    val showQueueSheet = MutableStateFlow(false)
    val showSpeedSheet = MutableStateFlow(false)
    val showLyricsDialog = MutableStateFlow(false)
    val showNewPlaylistDialog = MutableStateFlow(false)
    val showPlaylistPicker = MutableStateFlow(false)
    val showSongInfoDialog = MutableStateFlow(false)
    val showDeleteConfirmDialog = MutableStateFlow(false)
    val showEditTagsDialog = MutableStateFlow(false)

    val songForMenu = MutableStateFlow<Song?>(null)

    // The song whose lyrics are being edited (kept separately so it survives closing the menu).
    val lyricsSong = MutableStateFlow<Song?>(null)

    // Set when Android needs the user to confirm deleting the file (API 29+).
    val pendingDeleteRequest = MutableStateFlow<android.content.IntentSender?>(null)
    private var songAwaitingDelete: Song? = null
    private var songsAwaitingDelete: List<Song> = emptyList()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    // Groq translation key: the user types their own in profile/settings. Only
    // whether one exists is exposed to the UI; the key itself never leaves storage.
    private val autoLyricsRepository by lazy { AutoLyricsRepository(application) }
    private val _hasGroqKey = MutableStateFlow(
        runCatching { autoLyricsRepository.hasGroqKey() }.getOrDefault(false)
    )
    val hasGroqKey: StateFlow<Boolean> = _hasGroqKey.asStateFlow()
    private val _groqKeyMessage = MutableStateFlow<String?>(null)
    val groqKeyMessage: StateFlow<String?> = _groqKeyMessage.asStateFlow()
    private val _groqKeyTesting = MutableStateFlow(false)
    val groqKeyTesting: StateFlow<Boolean> = _groqKeyTesting.asStateFlow()

    fun saveGroqKey(key: String) {
        if (key.isBlank()) {
            _groqKeyMessage.value = "اكتب المفتاح الأول"
            return
        }
        runCatching { autoLyricsRepository.saveGroqKey(key) }
            .onSuccess {
                _hasGroqKey.value = true
                _groqKeyMessage.value = "اتحفظ على الموبايل"
            }
            .onFailure { _groqKeyMessage.value = "معرفتش أحفظ المفتاح" }
    }

    fun clearGroqKey() {
        runCatching { autoLyricsRepository.clearGroqKey() }
        _hasGroqKey.value = false
        _groqKeyMessage.value = "اتمسح"
    }

    fun testGroqKey() {
        if (_groqKeyTesting.value) return
        if (!_hasGroqKey.value) {
            _groqKeyMessage.value = "حط المفتاح واحفظه الأول"
            return
        }
        _groqKeyTesting.value = true
        _groqKeyMessage.value = null
        viewModelScope.launch {
            val result = runCatching { autoLyricsRepository.testGroqKey() }.getOrNull()
            _groqKeyTesting.value = false
            _groqKeyMessage.value =
                if (result?.ok == true) "المفتاح شغال" else result?.message ?: "الاختبار فشل"
        }
    }

    val customPlaylists: StateFlow<List<PlaylistEntity>> = repository.customPlaylists
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Enriched Playlists with accurate songCount & 2x2 collage album arts.
    // One shared query for all playlists instead of one database read per playlist.
    val playlistsWithArt: StateFlow<List<PlaylistUiModel>> = combine(
        customPlaylists,
        allSongs,
        repository.playlistRefs
    ) { playlists, songs, refs ->
        val songMap = songs.associateBy { it.id }
        val idsByPlaylist = refs.groupBy({ it.playlistId }, { it.songId })
        playlists.map { pl ->
            val songIds = idsByPlaylist[pl.id] ?: emptyList()
            val plSongs = songIds.mapNotNull { songMap[it] }
            val albumArts = plSongs.mapNotNull { it.albumArtUri }.distinct().take(4)
            PlaylistUiModel(
                id = pl.id,
                name = pl.name,
                songCount = songIds.size,
                firstSongArtUri = pl.coverUri ?: albumArts.firstOrNull(),
                albumArts = albumArts,
                songIds = songIds
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        playerManager.onSongStartedListener = { song ->
            viewModelScope.launch {
                repository.recordSongPlayed(song)
                // A new play can change the top lists, so the page is never a build behind.
                loadTopPlayed()
            }
        }
        // Put the last session back: the queue in its order, paused, on the track and position
        // it stopped at. Falls back to just the one track for a library saved by an older build.
        viewModelScope.launch {
            if (playerManager.playerState.value.currentSong != null) return@launch
            val songs = repository.allSongs.filter { it.isNotEmpty() }.first()
            val (lastId, lastPosition) = repository.lastPlayed()
            val saved = repository.savedQueue()
            if (saved != null) {
                val (queue, index) = saved
                val song = queue.getOrNull(index) ?: queue.firstOrNull()
                if (song != null) {
                    // Stopping in the last few seconds of a track means it finished; start it over.
                    val resumeAt = if (lastId == song.id) lastPosition else 0L
                    val position = if (song.durationMs > 0L && resumeAt > song.durationMs - 3000L) 0L else resumeAt
                    playerManager.prepareQueue(queue, index, position)
                    return@launch
                }
            }
            val song = songs.firstOrNull { it.id == lastId } ?: return@launch
            val position = if (song.durationMs > 0L && lastPosition > song.durationMs - 3000L) 0L else lastPosition
            playerManager.prepareSong(song, songs, position)
        }
        // Remember where playback is, on pause and every few seconds while playing, and keep
        // the whole queue so closing the app no longer throws the session away.
        viewModelScope.launch {
            var lastSavedAt = 0L
            var lastSavedQueue: List<String> = emptyList()
            var lastSavedIndex = -1
            playerManager.playerState.collect { state ->
                val song = state.currentSong ?: return@collect
                val now = System.currentTimeMillis()
                if (!state.isPlaying || now - lastSavedAt > 5000L) {
                    lastSavedAt = now
                    repository.saveLastPlayed(song.id, state.currentPositionMs)
                }
                val ids = state.queue.map { it.id }
                // The position in the queue matters as much as the queue itself: without it the
                // session comes back on the first track instead of the one he was hearing.
                if (ids.isNotEmpty() && (ids != lastSavedQueue || state.queueIndex != lastSavedIndex)) {
                    lastSavedQueue = ids
                    lastSavedIndex = state.queueIndex
                    repository.saveQueue(state.queue, state.queueIndex)
                }
            }
        }
        // Put the saved equalizer/speed/shuffle/repeat back on the player.
        viewModelScope.launch {
            val prefs = repository.userPreferences.first()
            playerManager.restoreSettings(
                shuffle = prefs.shuffle,
                repeat = runCatching { RepeatMode.valueOf(prefs.repeatMode) }.getOrDefault(RepeatMode.OFF),
                speed = prefs.playbackSpeed,
                preservePitch = prefs.preservePitch,
                equalizer = EqualizerSettings(
                    bass = prefs.equalizerBass,
                    mid = prefs.equalizerMid,
                    treble = prefs.equalizerTreble
                ),
                crossfade = prefs.crossfadeEnabled,
                crossfadeSeconds = prefs.crossfadeSeconds
            )
        }
    }

    fun setLibrarySort(sort: String) {
        viewModelScope.launch { repository.setLibrarySort(sort) }
    }

    /** Rebuilds the most-played page from the local play history of the last 30 days. */
    fun refreshTopPlayed() {
        viewModelScope.launch { loadTopPlayed() }
    }

    private suspend fun loadTopPlayed() {
        val since = System.currentTimeMillis() - TOP_DAYS * 24L * 60L * 60L * 1000L
        val counts = repository.topSongsSince(since, 40)
        val library = allSongs.value
        val byId = library.associateBy { it.id }
        val songs = counts.mapNotNull { counted ->
            byId[counted.songId]?.let { TopSong(it, counted.plays) }
        }
        val artists = repository.topArtistsSince(since, 12).map { counted ->
            TopArtist(
                name = counted.artist,
                plays = counted.plays,
                artworkUri = library.firstOrNull { it.artist == counted.artist }?.albumArtUri
            )
        }
        _topPlayed.value = TopPlayed(songs = songs, artists = artists, loaded = true)
    }

    /** Opens every track of one artist, from the player or from the top lists. */
    fun openArtist(name: String) {
        val tracks = allSongs.value.filter { it.artist == name }
        if (tracks.isNotEmpty()) {
            openDetail(DetailView.ArtistView(name, tracks))
        }
    }

    fun setLyricFontScale(scale: Float) {
        viewModelScope.launch { repository.setLyricFontScale(scale) }
    }

    fun setCrossfade(enabled: Boolean) {
        playerManager.setCrossfade(enabled, userPreferences.value.crossfadeSeconds)
        viewModelScope.launch { repository.setCrossfade(enabled) }
    }

    fun setSelectedTab(tab: MusicTab) {
        _selectedTab.value = tab
        detailJob?.cancel()
        detailJob = null
        _detailView.value = null
    }

    fun toggleSearch() {
        _isSearchVisible.value = !_isSearchVisible.value
        if (!_isSearchVisible.value) {
            _searchQuery.value = ""
        }
    }

    fun onSearchQueryChanged(q: String) {
        _searchQuery.value = q
    }

    fun openDetail(view: DetailView) {
        detailJob?.cancel()
        detailJob = null
        _detailView.value = view
    }

    private var detailJob: Job? = null

    // Keeps the open playlist in sync: adding or removing a song updates the screen immediately.
    fun openPlaylist(playlistId: Long, playlistName: String) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            repository.getSongsForPlaylist(playlistId).collect { songs ->
                _detailView.value = DetailView.PlaylistView(playlistName, songs, playlistId)
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        detailJob = null
        _detailView.value = null
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        _isNowPlayingExpanded.value = expanded
    }

    // Playback operations
    fun playSong(song: Song, queue: List<Song>? = null) {
        playerManager.playSong(song, queue)
    }

    fun playAll(songs: List<Song>) {
        if (songs.isNotEmpty()) {
            playerManager.playSong(songs.first(), songs)
            setNowPlayingExpanded(true)
        }
    }

    fun togglePlayPause() = playerManager.togglePlayPause()
    fun playNext() = playerManager.playNext()
    fun playPrevious() = playerManager.playPrevious()
    fun seekTo(positionMs: Long) = playerManager.seekTo(positionMs)

    fun toggleShuffle() {
        playerManager.toggleShuffle()
        viewModelScope.launch { repository.setShuffle(playerState.value.isShuffle) }
    }

    fun cycleRepeatMode() {
        playerManager.cycleRepeatMode()
        viewModelScope.launch { repository.setRepeatMode(playerState.value.repeatMode.name) }
    }

    fun setSpeedSettings(speed: Float, preservePitch: Boolean) {
        playerManager.setSpeedSettings(speed, preservePitch)
        viewModelScope.launch { repository.setPlaybackSpeed(speed, preservePitch) }
    }

    fun setSleepTimer(minutes: Int) = playerManager.setSleepTimer(minutes)
    fun updateEqualizer(settings: EqualizerSettings) {
        playerManager.updateEqualizer(settings)
        viewModelScope.launch {
            repository.setEqualizer(settings.bass, settings.mid, settings.treble)
        }
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch {
            val nowLiked = repository.toggleLike(song)
            val msg = if (nowLiked) "Added to Liked Songs" else "Removed from Liked Songs"
            _toastMessage.emit(msg)
        }
    }

    fun removeFromQueue(index: Int) = playerManager.removeFromQueue(index)
    fun moveInQueue(from: Int, to: Int) = playerManager.moveInQueue(from, to)

    fun addToQueue(song: Song) {
        playerManager.addToQueue(song)
        viewModelScope.launch {
            _toastMessage.emit("Added to Queue")
        }
    }

    fun playNextInQueue(song: Song) {
        playerManager.playNextInQueue(song)
        viewModelScope.launch {
            _toastMessage.emit("Will play next")
        }
    }

    fun saveLyrics(songId: String, lyrics: String) {
        viewModelScope.launch {
            repository.saveLyrics(songId, lyrics)
            _toastMessage.emit("Lyrics Saved")
        }
    }

    fun updateSongTags(song: Song, newTitle: String, newArtist: String) {
        viewModelScope.launch {
            val validTitle = newTitle.trim().ifBlank { song.title }
            val validArtist = newArtist.trim().ifBlank { song.artist }
            repository.updateSongMetadata(song.id, validTitle, validArtist)
            _toastMessage.emit("Updated tags for \"$validTitle\"")
            showEditTagsDialog.value = false
            songForMenu.value = null
        }
    }

    /** Saves a cover the user cropped and points the song at it. */
    fun setSongCover(song: Song, square: Bitmap) {
        viewModelScope.launch {
            val uri = repository.saveCoverImage(song.id, square)
            if (uri == null) {
                _toastMessage.emit("Could not save that picture")
            } else {
                repository.setSongArtOverride(song.id, uri)
                _toastMessage.emit("Cover updated")
            }
        }
    }

    /** Puts the album art back. */
    fun resetSongCover(song: Song) {
        viewModelScope.launch {
            repository.clearSongArtOverride(song.id)
            _toastMessage.emit("Cover reset to album art")
        }
    }

    // Selection mode
    fun startSelection(songId: String) {
        _isSelecting.value = true
        _selectedSongIds.value = setOf(songId)
    }

    fun toggleSongSelection(songId: String) {
        val current = _selectedSongIds.value.toMutableSet()
        if (current.contains(songId)) {
            current.remove(songId)
            if (current.isEmpty()) {
                _isSelecting.value = false
            }
        } else {
            current.add(songId)
        }
        _selectedSongIds.value = current
    }

    fun selectAll(ids: Collection<String>) {
        _isSelecting.value = ids.isNotEmpty()
        _selectedSongIds.value = ids.toSet()
    }

    private fun selectedSongs(): List<Song> {
        val ids = _selectedSongIds.value
        return allSongs.value.filter { it.id in ids }
    }

    fun playNextSelected() {
        val songs = selectedSongs()
        songs.asReversed().forEach { playerManager.playNextInQueue(it) }
        viewModelScope.launch { _toastMessage.emit("${songs.size} will play next") }
        cancelSelection()
    }

    fun hideSelected() {
        val ids = _selectedSongIds.value
        repository.hideSongs(ids)
        viewModelScope.launch { _toastMessage.emit("Hid ${ids.size} songs from the library") }
        cancelSelection()
    }

    fun unhideAll() = repository.unhideAll()

    fun selectedSongList(): List<Song> = selectedSongs()

    /** Like or unlike everything selected, following the first song's state. */
    fun toggleLikeSelected() {
        val songs = selectedSongs()
        if (songs.isEmpty()) return
        val allLiked = songs.all { it.isLiked }
        viewModelScope.launch {
            songs.filter { allLiked || !it.isLiked }.forEach { repository.toggleLike(it) }
            _toastMessage.emit(if (allLiked) "Removed from Liked Songs" else "Added to Liked Songs")
        }
    }

    /** Opens the tag editor for the song the bar is acting on. */
    fun editSelectedSong() {
        val song = selectedSongs().firstOrNull() ?: return
        songForMenu.value = song
        showEditTagsDialog.value = true
    }

    fun requestDeleteSelected() {
        val songs = selectedSongs()
        if (songs.isEmpty()) return
        val sender = repository.buildDeleteRequest(songs)
        songsAwaitingDelete = songs
        if (sender == null) {
            finishBulkDelete(true)
        } else {
            pendingDeleteRequest.value = sender
        }
    }

    private fun finishBulkDelete(approved: Boolean) {
        val songs = songsAwaitingDelete
        songsAwaitingDelete = emptyList()
        pendingDeleteRequest.value = null
        if (approved && songs.isNotEmpty()) {
            viewModelScope.launch {
                repository.deleteSongs(songs)
                songs.forEach { playerManager.removeSongFromQueue(it.id) }
                _toastMessage.emit("Deleted ${songs.size} songs")
                cancelSelection()
            }
        }
    }

    fun cancelSelection() {
        _isSelecting.value = false
        _selectedSongIds.value = emptySet()
    }

    // Playlist actions: Enforce trim() and prohibit empty or "." names
    fun createPlaylist(name: String, songIds: List<String> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == ".") {
            viewModelScope.launch {
                _toastMessage.emit("Please enter a valid playlist name")
            }
            return
        }
        viewModelScope.launch {
            val plId = repository.createPlaylist(trimmed, songIds)
            _toastMessage.emit("Created playlist \"$trimmed\"")
            cancelSelection()
            showNewPlaylistDialog.value = false
            openPlaylist(plId, trimmed)
        }
    }

    fun addSongsToPlaylist(playlistId: Long, playlistName: String, songIds: List<String>) {
        viewModelScope.launch {
            repository.addSongsToPlaylist(playlistId, songIds)
            _toastMessage.emit("Added ${songIds.size} songs to $playlistName")
            cancelSelection()
            showPlaylistPicker.value = false
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            _toastMessage.emit("Playlist deleted")
            closeDetail()
        }
    }

    fun excludeFolder(folder: SongFolder) {
        viewModelScope.launch {
            repository.excludeFolder(folder.path, folder.name)
            _toastMessage.emit("Excluded \"${folder.name}\" from library")
        }
    }

    fun deleteSong(song: Song) {
        viewModelScope.launch {
            repository.deleteSong(song)
            playerManager.removeSongFromQueue(song.id)
            _toastMessage.emit("Deleted \"${song.title}\"")
            showDeleteConfirmDialog.value = false
            songForMenu.value = null
        }
    }

    fun openLyrics(song: Song) {
        lyricsSong.value = song
        showLyricsDialog.value = true
    }

    /** Asks the system for permission to delete the file on Android 11+, deletes directly below. */
    fun requestDeleteSong(song: Song) {
        val sender = repository.buildDeleteRequest(song)
        if (sender == null) {
            deleteSong(song)
            return
        }
        songAwaitingDelete = song
        pendingDeleteRequest.value = sender
    }

    fun onDeleteRequestResult(approved: Boolean) {
        if (songsAwaitingDelete.isNotEmpty()) {
            finishBulkDelete(approved)
            return
        }
        val song = songAwaitingDelete
        songAwaitingDelete = null
        pendingDeleteRequest.value = null
        if (approved && song != null) {
            deleteSong(song)
        } else {
            showDeleteConfirmDialog.value = false
        }
    }

    fun scanDevice() {
        viewModelScope.launch {
            _toastMessage.emit("Scanning device for audio...")
            val found = repository.scanDeviceTracks()
            _toastMessage.emit(
                if (found == 0) "No audio files found on this device"
                else "Found $found audio files"
            )
        }
    }

    fun updateProfile(name: String, avatarUri: Uri?) {
        viewModelScope.launch {
            repository.updateProfile(name, avatarUri)
            _toastMessage.emit("Profile updated & saved")
        }
    }

    fun clearProfilePhoto() {
        viewModelScope.launch {
            repository.clearProfileAvatar()
            _toastMessage.emit("Profile photo removed")
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setIgnoreShortTracks(ignore: Boolean) {
        viewModelScope.launch {
            repository.setIgnoreShortTracks(ignore)
        }
    }

    fun setPauseOnDisconnect(pause: Boolean) {
        viewModelScope.launch {
            repository.setPauseOnDisconnect(pause)
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }

    private companion object {
        // The most-played page counts the last 30 days, as he asked.
        const val TOP_DAYS = 30L
    }
}
