package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.model.Song
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.theme.TextTertiary
import com.example.data.model.formatSongCount
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.AutoLyricsDialog
import com.example.ui.components.CoverCropDialog
import com.example.ui.components.HomeHeader
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DetailViewScreen
import com.example.ui.components.EditTrackTagsDialog
import com.example.ui.components.EqualizerDialog
import com.example.ui.components.MiniPlayer
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.SelectionTopBar
import com.example.ui.components.NewPlaylistCard
import com.example.ui.components.NowPlayingSheet
import com.example.ui.components.PlaybackSpeedBottomSheet
import com.example.ui.components.PlaylistCard
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SongInfoDialog
import com.example.ui.components.SongItemRow
import com.example.ui.components.SongOptionsBottomSheet
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandGreenGlow
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.SurfaceDark3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DetailView
import com.example.ui.viewmodel.MusicTab
import com.example.ui.viewmodel.MusicViewModel
import com.example.ui.viewmodel.TopArtist
import com.example.ui.viewmodel.TopSong
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: MusicViewModel) {
    val playerState by viewModel.playerState.collectAsState()
    val allSongs by viewModel.allSongs.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val hiddenCount by viewModel.hiddenCount.collectAsState()

    val playlistsWithArt by viewModel.playlistsWithArt.collectAsState()
    val customPlaylists by viewModel.customPlaylists.collectAsState()
    val userPrefs by viewModel.userPreferences.collectAsState()

    val selectedTab by viewModel.selectedTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isSearchVisible by viewModel.isSearchVisible.collectAsState()

    val selectedSongIds by viewModel.selectedSongIds.collectAsState()
    val prefs by viewModel.userPreferences.collectAsState()
    val isSelecting by viewModel.isSelecting.collectAsState()
    val detailView by viewModel.detailView.collectAsState()
    val isNowPlayingExpanded by viewModel.isNowPlayingExpanded.collectAsState()
    val topPlayed by viewModel.topPlayed.collectAsState()

    val showEqualizer by viewModel.showEqualizerDialog.collectAsState()
    val showSleepTimer by viewModel.showSleepTimerDialog.collectAsState()
    val showSpeedSheet by viewModel.showSpeedSheet.collectAsState()
    val showLyrics by viewModel.showLyricsDialog.collectAsState()
    val lyricsSong by viewModel.lyricsSong.collectAsState()
    val showNewPlaylist by viewModel.showNewPlaylistDialog.collectAsState()
    val showPlaylistPicker by viewModel.showPlaylistPicker.collectAsState()
    val showSongInfo by viewModel.showSongInfoDialog.collectAsState()
    val showDeleteConfirm by viewModel.showDeleteConfirmDialog.collectAsState()
    val showEditTags by viewModel.showEditTagsDialog.collectAsState()
    val songForMenu by viewModel.songForMenu.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(
        initialPage = selectedTab.ordinal,
        pageCount = { MusicTab.values().size }
    )

    // Synchronize Tab & Pager
    LaunchedEffect(pagerState.currentPage) {
        viewModel.setSelectedTab(MusicTab.values()[pagerState.currentPage])
    }

    // The top lists are counted when the page is opened, so they are never stale.
    LaunchedEffect(selectedTab) {
        if (selectedTab == MusicTab.TOP) viewModel.refreshTopPlayed()
    }

    // The pager is the single source of truth; tab taps scroll it directly (see the tab row),
    // so no second effect fights the running animation and lands on the wrong tab.

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.any { it }) {
            viewModel.scanDevice()
        }
    }

    // Android 11+ asks the system to confirm before an app deletes an audio file it does not own.
    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onDeleteRequestResult(result.resultCode == android.app.Activity.RESULT_OK)
    }

    LaunchedEffect(Unit) {
        viewModel.pendingDeleteRequest.collect { sender ->
            if (sender != null) {
                try {
                    deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } catch (e: Exception) {
                    viewModel.onDeleteRequestResult(false)
                }
            }
        }
    }

    val appContext = LocalContext.current

    // Setting a track as the phone's ringtone. Android only allows that after the user grants
    // "modify system settings", so the permission screen comes first and the attempt follows it.
    var ringtoneSong by remember { mutableStateOf<Song?>(null) }
    fun applyRingtone(song: Song) {
        val problem = com.example.data.media.RingtoneSetter.setAsRingtone(appContext, song)
        scope.launch {
            snackbarHostState.showSnackbar(
                if (problem == null) "\"${song.title}\" is now the ringtone" else problem
            )
        }
    }
    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val song = ringtoneSong
        ringtoneSong = null
        if (song != null) applyRingtone(song)
    }
    fun setAsRingtone(song: Song) {
        if (com.example.data.media.RingtoneSetter.canWrite(appContext)) {
            applyRingtone(song)
        } else {
            ringtoneSong = song
            try {
                ringtoneLauncher.launch(com.example.data.media.RingtoneSetter.permissionIntent(appContext))
            } catch (e: Exception) {
                ringtoneSong = null
                scope.launch { snackbarHostState.showSnackbar("Could not open the settings screen") }
            }
        }
    }

    // One-time hint so the long-press actions are discoverable, then never again.
    val hintPrefs = remember {
        appContext.getSharedPreferences("jym_hints", android.content.Context.MODE_PRIVATE)
    }
    var showLongPressHint by remember {
        mutableStateOf(!hintPrefs.getBoolean("longpress_seen", false))
    }
    LaunchedEffect(isSelecting) {
        if (isSelecting && showLongPressHint) {
            hintPrefs.edit().putBoolean("longpress_seen", true).apply()
            showLongPressHint = false
        }
    }
    // One short tick per action: enough to feel the mode change, never a delay.
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val hapticTick = {
        haptic.performHapticFeedback(
            androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
        )
    }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    // Cover editing: pick a picture, crop it square, then store it on the song.
    var coverCropUri by remember { mutableStateOf<Uri?>(null) }
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { picked -> if (picked != null) coverCropUri = picked }

    // Why playback can stop on its own, and the switch that fixes it.
    var showPlaybackHealth by remember { mutableStateOf(false) }

    // The user's own profile: photo and name, both stored on this phone.
    var showProfile by remember { mutableStateOf(false) }
    var profileCropUri by remember { mutableStateOf<Uri?>(null) }
    val profilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { picked -> if (picked != null) profileCropUri = picked }
    val askedOnce = rememberSaveable { mutableStateOf(false) }

    fun audioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun requestScan() {
        val permission = audioPermission()
        val granted = ContextCompat.checkSelfPermission(appContext, permission) ==
                PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.scanDevice()
            return
        }
        // Asked before and still refused: the system will not show the dialog again, so send the
        // user to the app settings page instead of doing nothing.
        val activity = appContext as? android.app.Activity
        if (askedOnce.value && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        ) {
            try {
                appContext.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", appContext.packageName, null)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                // Nothing else we can do
            }
            return
        }
        askedOnce.value = true
        permissionLauncher.launch(arrayOf(permission))
    }

    // Ask for the audio permission on first launch instead of showing five demo tracks.
    LaunchedEffect(Unit) {
        val permission = audioPermission()
        if (ContextCompat.checkSelfPermission(appContext, permission) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askedOnce.value = true
            permissionLauncher.launch(arrayOf(permission))
        }
    }

    val filteredSongs = remember(allSongs, searchQuery) {
        if (searchQuery.isBlank()) allSongs
        else allSongs.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                    it.artist.contains(searchQuery, ignoreCase = true) ||
                    it.album.contains(searchQuery, ignoreCase = true)
        }
    }

    val likedSongs = remember(allSongs) { allSongs.filter { it.isLiked } }
    val likedKeys = remember(likedSongs) { likedSongs.map { trackKey(it) }.toSet() }
    // The player keeps its own copy of the current song, so take the like flag from the live library.
    val livePlayerState = remember(playerState, likedSongs) {
        val cur = playerState.currentSong
        if (cur == null) playerState
        else playerState.copy(currentSong = cur.copy(isLiked = trackKey(cur) in likedKeys))
    }
    // The songs tab order, remembered in preferences. Sorting here keeps the list itself
    // untouched, so a re-sort never rescans or rebuilds anything.
    val librarySort by viewModel.librarySort.collectAsState()
    val songOrder = remember(librarySort) {
        when (librarySort) {
            "NEWEST" -> compareByDescending<Song> { it.dateAdded }.thenBy { it.title.lowercase() }
            "MOST_PLAYED" -> compareByDescending<Song> { it.playCount }.thenBy { it.title.lowercase() }
            else -> compareBy<Song> { it.title.lowercase() }
        }
    }
    val sortedSongs = remember(allSongs, songOrder) { allSongs.sortedWith(songOrder) }

    val recentlyPlayedSongs = remember(allSongs) {
        allSongs.filter { it.lastPlayed > 0 }.sortedByDescending { it.lastPlayed }.take(25)
    }
    val mostPlayedSongs = remember(allSongs) {
        allSongs.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(25)
    }

    val artists = remember(allSongs) {
        allSongs.groupBy { it.artist }.filterKeys { it.isNotBlank() && it != "Unknown Artist" }
    }

    val albums = remember(allSongs) {
        allSongs.groupBy { it.album }.filterKeys { it.isNotBlank() && it != "Unknown Album" }
    }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
    ) {
        // Subtle top radial glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(BrandGreenGlow, Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(500f, 0f),
                        radius = 800f
                    )
                )
        )

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 96.dp)
                ) { data ->
                    androidx.compose.material3.Snackbar(
                        snackbarData = data,
                        containerColor = SurfaceDark3,
                        contentColor = Color.White,
                        actionColor = BrandGreen,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                    )
                }
            },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    // Profile avatar, greeting and the three quick buttons
                    HomeHeader(
                        greeting = timeOfDayGreeting(),
                        name = prefs.profileName,
                        avatarPath = prefs.profileAvatarUri,
                        isScanning = isScanning,
                        isSearchVisible = isSearchVisible,
                        onAvatarClick = { showProfile = true },
                        onScanClick = { requestScan() },
                        onSearchClick = { viewModel.toggleSearch() },
                        onEqualizerClick = { viewModel.showEqualizerDialog.value = true }
                    )

                    // Search Field
                    AnimatedVisibility(visible = isSearchVisible) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.onSearchQueryChanged(it) },
                            placeholder = { Text("Search songs, artists, albums...", color = TextSecondary) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                        Icon(imageVector = Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .testTag("home_search_field"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = BrandGreen,
                                unfocusedBorderColor = SurfaceBorder,
                                focusedContainerColor = SurfaceDark2,
                                unfocusedContainerColor = SurfaceDark2
                            )
                        )
                    }

                    // Scrollable Tab Row (Chips Style)
                    if (detailView == null && !isSearchVisible) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 4.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MusicTab.values().forEach { tab ->
                                val isSelected = selectedTab == tab
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isSelected) BrandGreen else SurfaceDark2)
                                        .clickable {
                                            viewModel.setSelectedTab(tab)
                                            scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .testTag("tab_${tab.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tab.title,
                                        color = if (isSelected) PitchBlack else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(top = if (isSelecting) 54.dp else 0.dp)
            ) {
                // If Detail View open (e.g. Playlist, Folder, Artist, Album)
                if (detailView != null) {
                    DetailViewScreen(
                        detailView = detailView!!.let { dv ->
                            if (dv is DetailView.PlaylistView && dv.playlistId == null && dv.title == "Liked Songs")
                                dv.copy(songs = likedSongs) else dv
                        },
                        currentSongId = playerState.currentSong?.id,
                        isPlaying = playerState.isPlaying,
                        isSelecting = isSelecting,
                        selectedSongIds = selectedSongIds,
                        onBack = { viewModel.closeDetail() },
                        onPlayAll = { viewModel.playAll(it) },
                        onSongClick = { song ->
                            if (isSelecting) viewModel.toggleSongSelection(song.id)
                            else viewModel.playSong(
                                song,
                                when (val view = detailView) {
                                    is DetailView.PlaylistView -> view.songs
                                    is DetailView.ArtistView -> view.songs
                                    is DetailView.AlbumView -> view.songs
                                    is DetailView.FolderView -> view.songs
                                    else -> null
                                }
                            )
                        },
                        onSongLongClick = { song -> viewModel.startSelection(song.id) },
                        onSongMenuClick = { song -> viewModel.songForMenu.value = song },
                        onDeletePlaylist = { pId -> viewModel.deletePlaylist(pId) },
                        onAddSongs = if (detailView is DetailView.PlaylistView) {
                            { viewModel.showPlaylistPicker.value = true }
                        } else null
                    )
                } else if (searchQuery.isNotBlank()) {
                    // Search results with generous bottom padding so it doesn't hide behind mini player
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        item {
                            Text(
                                text = "Search Results (${filteredSongs.size})",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                        items(filteredSongs, key = { it.id }) { song ->
                            SongItemRow(
                                song = song,
                                isPlaying = playerState.isPlaying && playerState.currentSong?.id == song.id,
                                isCurrent = playerState.currentSong?.id == song.id,
                                isSelecting = isSelecting,
                                isSelected = selectedSongIds.contains(song.id),
                                onClick = {
                                    if (isSelecting) viewModel.toggleSongSelection(song.id)
                                    else viewModel.playSong(song, filteredSongs)
                                },
                                onLongClick = { viewModel.startSelection(song.id) },
                                onMenuClick = { viewModel.songForMenu.value = song },
                                onLikeClick = { viewModel.toggleLike(song) }
                            )
                        }
                    }
                } else {
                    // Horizontal Pager for 5 tabs
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (MusicTab.values()[page]) {
                            // 0: SONGS TAB
                            MusicTab.SONGS -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    contentPadding = PaddingValues(bottom = 120.dp)
                                ) {
                                    // A plain empty state instead of demo tracks: nothing that is not
                                    // his own music should ever appear in the library.
                                    if (allSongs.isEmpty()) {
                                        item { EmptyLibraryState(isScanning = isScanning, onScan = { requestScan() }) }
                                    }

                                    // No header over an empty list: the empty state says it all.
                                    if (allSongs.isNotEmpty()) item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "All Songs",
                                                    fontSize = 19.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPrimary
                                                )
                                                Text(
                                                    text = formatSongCount(allSongs.size),
                                                    color = TextSecondary,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                LibrarySortButton(
                                                    sort = librarySort,
                                                    onClick = {
                                                        viewModel.setLibrarySort(
                                                            when (librarySort) {
                                                                "A_Z" -> "NEWEST"
                                                                "NEWEST" -> "MOST_PLAYED"
                                                                else -> "A_Z"
                                                            }
                                                        )
                                                    }
                                                )
                                                RescanLibraryButton(
                                                    isScanning = isScanning,
                                                    onClick = { requestScan() }
                                                )
                                            }
                                        }
                                    }

                                    if (showLongPressHint && allSongs.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = "Long-press a song to like, share, hide or edit it",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )
                                        }
                                    }

                                    // Hiding a song is reversible: say how many are hidden and
                                    // give the way back instead of leaving them stranded.
                                    if (hiddenCount > 0) {
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (hiddenCount == 1) "1 hidden song"
                                                    else "$hiddenCount hidden songs",
                                                    color = TextSecondary,
                                                    fontSize = 12.sp
                                                )
                                                TextButton(
                                                    onClick = { viewModel.unhideAll() },
                                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                                ) {
                                                    Text(
                                                        text = "Unhide all",
                                                        color = BrandGreen,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    items(sortedSongs, key = { it.id }) { song ->
                                        SongItemRow(
                                            song = song,
                                            isPlaying = playerState.isPlaying && playerState.currentSong?.id == song.id,
                                            isCurrent = playerState.currentSong?.id == song.id,
                                            isSelecting = isSelecting,
                                            isSelected = selectedSongIds.contains(song.id),
                                            onClick = {
                                                if (isSelecting) viewModel.toggleSongSelection(song.id)
                                                else viewModel.playSong(song, sortedSongs)
                                            },
                                            onLongClick = { viewModel.startSelection(song.id) },
                                            onMenuClick = { viewModel.songForMenu.value = song },
                                            onLikeClick = { viewModel.toggleLike(song) }
                                        )
                                    }

                                    // The only place a build can be told apart: version name and code.
                                    item {
                                        Text(
                                            text = "JY Music ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                            color = TextTertiary,
                                            fontSize = 11.sp,
                                            modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            // 1: TOP TAB (what he actually listened to over the last 30 days)
                            MusicTab.TOP -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    contentPadding = PaddingValues(bottom = 120.dp)
                                ) {
                                    item {
                                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                                            Text(
                                                text = "Top 30 days",
                                                fontSize = 19.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = if (topPlayed.loaded) "Counted on this phone, no network" else "Counting...",
                                                color = TextSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    if (topPlayed.songs.isEmpty()) {
                                        item {
                                            Text(
                                                text = "لسه مفيش أغاني متسمّعة في آخر 30 يوم. شغّل حاجة وهتظهر هنا.",
                                                color = TextSecondary,
                                                fontSize = 13.sp,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                    } else {
                                        item {
                                            Text(
                                                text = "Top songs",
                                                color = TextPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
                                            )
                                        }
                                        itemsIndexed(
                                            items = topPlayed.songs,
                                            key = { _, entry -> entry.song.id }
                                        ) { index, entry ->
                                            TopSongRow(
                                                rank = index + 1,
                                                entry = entry,
                                                isCurrent = playerState.currentSong?.id == entry.song.id,
                                                isPlaying = playerState.isPlaying && playerState.currentSong?.id == entry.song.id,
                                                onClick = {
                                                    viewModel.playSong(entry.song, topPlayed.songs.map { it.song })
                                                }
                                            )
                                        }
                                    }

                                    if (topPlayed.artists.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = "Top artists",
                                                color = TextPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                                            )
                                        }
                                        item {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                items(topPlayed.artists, key = { it.name }) { artist ->
                                                    TopArtistCard(
                                                        artist = artist,
                                                        onClick = { viewModel.openArtist(artist.name) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 2: PLAYLISTS TAB
                            MusicTab.PLAYLISTS -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    contentPadding = PaddingValues(bottom = 120.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        NewPlaylistCard(
                                            onClick = { viewModel.showNewPlaylistDialog.value = true }
                                        )
                                    }

                                    item {
                                        PlaylistCard(
                                            title = "Liked Songs",
                                            songCount = likedSongs.size,
                                            icon = Icons.Default.Favorite,
                                            gradientColors = listOf(Color(0xFF450af5), Color(0xFFc4efd9)),
                                            onClick = {
                                                viewModel.openDetail(
                                                    DetailView.PlaylistView("Liked Songs", likedSongs)
                                                )
                                            }
                                        )
                                    }

                                    // Custom user playlists showing mosaic 2x2 collage covers and accurate count
                                    items(playlistsWithArt, key = { it.id }) { pl ->
                                        PlaylistCard(
                                            title = pl.name,
                                            songCount = pl.songCount,
                                            coverUri = pl.firstSongArtUri,
                                            albumArts = pl.albumArts,
                                            onClick = {
                                                viewModel.openPlaylist(pl.id, pl.name)
                                            }
                                        )
                                    }
                                }
                            }

                            // 2: ARTISTS TAB
                            MusicTab.ARTISTS -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 104.dp),
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    contentPadding = PaddingValues(bottom = 120.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(artists.entries.toList(), key = { it.key }) { (artistName, artistSongs) ->
                                        ArtistCard(
                                            artistName = artistName,
                                            songCount = artistSongs.size,
                                            artworkUri = artistSongs.firstOrNull()?.albumArtUri,
                                            onClick = {
                                                viewModel.openDetail(
                                                    DetailView.ArtistView(artistName, artistSongs)
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            // 3: ALBUMS TAB
                            MusicTab.ALBUMS -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 135.dp),
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    contentPadding = PaddingValues(bottom = 120.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(albums.entries.toList(), key = { it.key }) { (albumName, albumSongs) ->
                                        AlbumCard(
                                            albumName = albumName,
                                            artistName = albumSongs.firstOrNull()?.artist ?: "",
                                            songCount = albumSongs.size,
                                            artworkUri = albumSongs.firstOrNull()?.albumArtUri,
                                            onClick = {
                                                viewModel.openDetail(
                                                    DetailView.AlbumView(albumName, albumSongs)
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                        }
                    }
                }

                // Multi-select: header on top, action bar at the bottom.
                if (isSelecting) {
                    val visibleSongs = remember(detailView, allSongs, likedSongs) {
                        when (val dv = detailView) {
                            is DetailView.PlaylistView ->
                                if (dv.playlistId == null && dv.title == "Liked Songs") likedSongs else dv.songs
                            is DetailView.ArtistView -> dv.songs
                            is DetailView.AlbumView -> dv.songs
                            is DetailView.FolderView -> dv.songs
                            else -> allSongs
                        }
                    }
                    val visibleIds = visibleSongs.map { it.id }
                    SelectionTopBar(
                        selectedCount = selectedSongIds.size,
                        allSelected = visibleIds.isNotEmpty() && selectedSongIds.containsAll(visibleIds),
                        onSelectAll = {
                            if (visibleIds.isNotEmpty() && selectedSongIds.containsAll(visibleIds))
                                viewModel.selectAll(emptyList())
                            else viewModel.selectAll(visibleIds)
                        },
                        onClose = { viewModel.cancelSelection() },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }

                // Slides in and out instead of popping, so entering selection reads as a mode.
                AnimatedVisibility(
                    visible = isSelecting,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                ) {
                        SelectionActionBar(
                            onLike = {
                                hapticTick()
                                viewModel.toggleLikeSelected()
                            },
                            onEdit = { viewModel.editSelectedSong() },
                            onAddTo = { viewModel.showPlaylistPicker.value = true },
                            onPlayNext = { viewModel.playNextSelected() },
                            onShare = {
                                val uris = ArrayList<android.net.Uri>(
                                    viewModel.selectedSongList().map { android.net.Uri.parse(it.uriString) }
                                )
                                if (uris.isNotEmpty()) {
                                    val send = android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).apply {
                                        type = "audio/*"
                                        putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, uris)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    appContext.startActivity(android.content.Intent.createChooser(send, "Share songs"))
                                }
                            },
                            onHide = { viewModel.hideSelected() },
                            onDelete = { showBulkDeleteConfirm = true }
                    )
                }

                // Elegant Floating Mini Player above bottom edge
                if (playerState.currentSong != null && !isNowPlayingExpanded && !isSelecting) {
                    MiniPlayer(
                        playerState = playerState,
                        translucent = false,
                        onExpand = { viewModel.setNowPlayingExpanded(true) },
                        onTogglePlay = { viewModel.togglePlayPause() },
                        onNext = { viewModel.playNext() },
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)
                    )
                }
            }
        }

        // The Showstopper "Now Playing" Screen (Swipe to minimize without stopping audio)
        NowPlayingSheet(
            isVisible = isNowPlayingExpanded,
            playerState = livePlayerState,
            onClose = { viewModel.setNowPlayingExpanded(false) },
            onTogglePlay = { viewModel.togglePlayPause() },
            onNext = { viewModel.playNext() },
            onPrevious = { viewModel.playPrevious() },
            onSeek = { viewModel.seekTo(it) },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onCycleRepeat = { viewModel.cycleRepeatMode() },
            onToggleLike = { viewModel.toggleLike(it) },
            onAddToPlaylist = { song ->
                viewModel.songForMenu.value = song
                viewModel.showPlaylistPicker.value = true
            },
            onOpenSpeed = { viewModel.showSpeedSheet.value = true },
            onOptionsClick = {
                viewModel.songForMenu.value = playerState.currentSong
            },
            // Routes through openLyrics so lyricsSong is set: setting showLyricsDialog alone
            // would open nothing, because the screen reads lyricsSong.
            onOpenLyrics = { playerState.currentSong?.let { viewModel.openLyrics(it) } },
            onOpenSleepTimer = { viewModel.showSleepTimerDialog.value = true },
            onOpenEqualizer = { viewModel.showEqualizerDialog.value = true },
            onOpenQueue = { viewModel.showQueueSheet.value = true },
            // The artist name opens every track of that artist in the library.
            onOpenArtist = { artistName ->
                viewModel.openArtist(artistName)
                viewModel.setNowPlayingExpanded(false)
            }
        )

        // Three Dots Options Bottom Sheet
        if (songForMenu != null && !showSongInfo && !showDeleteConfirm) {
            SongOptionsBottomSheet(
                song = songForMenu!!.let { m -> allSongs.firstOrNull { it.id == m.id } ?: m },
                onDismiss = { viewModel.songForMenu.value = null },
                onPlayNext = { viewModel.playNextInQueue(songForMenu!!) },
                onAddToQueue = { viewModel.addToQueue(songForMenu!!) },
                onAddToPlaylist = { viewModel.showPlaylistPicker.value = true },
                onToggleLike = { viewModel.toggleLike(songForMenu!!) },
                onGoToAlbum = {
                    val albumTracks = allSongs.filter { it.album == songForMenu!!.album }
                    viewModel.openDetail(DetailView.AlbumView(songForMenu!!.album, albumTracks))
                    viewModel.setNowPlayingExpanded(false)
                },
                onGoToArtist = {
                    val artistTracks = allSongs.filter { it.artist == songForMenu!!.artist }
                    viewModel.openDetail(DetailView.ArtistView(songForMenu!!.artist, artistTracks))
                    viewModel.setNowPlayingExpanded(false)
                },
                onViewInfo = { viewModel.showSongInfoDialog.value = true },
                onEditTags = { viewModel.showEditTagsDialog.value = true },
                onOpenAutoLyrics = { viewModel.openLyrics(it) },
                onSleepTimer = { viewModel.showSleepTimerDialog.value = true },
                onSetRingtone = { song -> setAsRingtone(song) },
                onDeleteRequest = { viewModel.showDeleteConfirmDialog.value = true },
                onSharePlaybackLog = {
                    com.example.data.media.PlaybackLog.share(appContext)
                },
                onOpenPlaybackHealth = { showPlaybackHealth = true },
                lastStopReason = com.example.data.media.PlaybackLog.lastStopReason(appContext)
            )
        }

        // Edit Track Tags Dialog
        if (showEditTags && songForMenu != null) {
            EditTrackTagsDialog(
                song = songForMenu!!.let { m -> allSongs.firstOrNull { it.id == m.id } ?: m },
                onDismiss = { viewModel.showEditTagsDialog.value = false },
                onChangeCover = {
                    coverPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onResetCover = { songForMenu?.let { viewModel.resetSongCover(it) } },
                onSave = { newTitle, newArtist ->
                    viewModel.updateSongTags(songForMenu!!, newTitle, newArtist)
                }
            )
        }

        val cropUri = coverCropUri
        if (cropUri != null) {
            CoverCropDialog(
                source = cropUri,
                onDismiss = { coverCropUri = null },
                onCropped = { square ->
                    coverCropUri = null
                    songForMenu?.let { viewModel.setSongCover(it, square) }
                }
            )
        }

        // Lark Player Style Speed Bottom Sheet
        if (showSpeedSheet) {
            PlaybackSpeedBottomSheet(
                initialSettings = playerState.speedSettings,
                onDismiss = { viewModel.showSpeedSheet.value = false },
                onSave = { speed, preservePitch ->
                    viewModel.setSpeedSettings(speed, preservePitch)
                },
                crossfadeEnabled = prefs.crossfadeEnabled,
                onCrossfadeChange = { viewModel.setCrossfade(it) }
            )
        }

        // Song Info Dialog
        if (showSongInfo && songForMenu != null) {
            SongInfoDialog(
                song = songForMenu!!.let { m -> allSongs.firstOrNull { it.id == m.id } ?: m },
                onDismiss = { viewModel.showSongInfoDialog.value = false }
            )
        }

        // Delete Confirmation Dialog
        if (showDeleteConfirm && songForMenu != null) {
            DeleteConfirmationDialog(
                songTitle = songForMenu!!.title,
                onDismiss = { viewModel.showDeleteConfirmDialog.value = false },
                onConfirmDelete = { viewModel.requestDeleteSong(songForMenu!!) }
            )
        }

        // Equalizer Dialog
        if (showEqualizer) {
            EqualizerDialog(
                initialSettings = playerState.equalizerSettings,
                onDismiss = { viewModel.showEqualizerDialog.value = false },
                onSave = { viewModel.updateEqualizer(it) }
            )
        }

        val showQueue by viewModel.showQueueSheet.collectAsState()
        if (showQueue) {
            com.example.ui.components.QueueSheet(
                queue = playerState.queue,
                currentIndex = playerState.queueIndex,
                onDismiss = { viewModel.showQueueSheet.value = false },
                onMove = { from, to -> viewModel.moveInQueue(from, to) },
                onRemove = { viewModel.removeFromQueue(it) }
            )
        }

        // Sleep Timer Dialog
        if (showSleepTimer) {
            SleepTimerDialog(
                currentMinutesRemaining = playerState.sleepTimerMinutesRemaining,
                onDismiss = { viewModel.showSleepTimerDialog.value = false },
                onSetSleep = { viewModel.setSleepTimer(it) }
            )
        }

        // Lyrics screen: LRCLIB lookup + optional Egyptian-Arabic translation.
        // The manual editor is opened from inside this dialog, so LyricsDialog is not
        // called from here any more.
        if (showLyrics) {
            lyricsSong?.let { lyricsTarget ->
                // The lyric timing offset is per track, so it is read when the screen opens.
                var lyricOffset by remember(lyricsTarget.id) {
                    mutableStateOf(
                        com.example.data.local.LyricOffsetStore.get(appContext).offsetMs(lyricsTarget.id)
                    )
                }
                AutoLyricsDialog(
                    song = lyricsTarget,
                    manualLyrics = lyricsTarget.lyrics,
                    positionMs = if (playerState.currentSong?.id == lyricsTarget.id) {
                        playerState.currentPositionMs
                    } else {
                        null
                    },
                    onDismiss = {
                        viewModel.showLyricsDialog.value = false
                        viewModel.lyricsSong.value = null
                    },
                    onSaveManualLyrics = { text -> viewModel.saveLyrics(lyricsTarget.id, text) },
                    onSeek = if (playerState.currentSong?.id == lyricsTarget.id) {
                        { ms ->
                            viewModel.seekTo(ms)
                            if (!playerState.isPlaying) viewModel.togglePlayPause()
                        }
                    } else null,
                    fontScale = prefs.lyricFontScale,
                    onFontScaleChange = { viewModel.setLyricFontScale(it) },
                    offsetMs = lyricOffset,
                    onOffsetChange = { newOffset ->
                        lyricOffset = newOffset
                        com.example.data.local.LyricOffsetStore.get(appContext)
                            .setOffsetMs(lyricsTarget.id, newOffset)
                    }
                )
            }
        }

        if (showBulkDeleteConfirm) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showBulkDeleteConfirm = false },
                containerColor = SurfaceDark3,
                title = { Text("Delete ${selectedSongIds.size} songs?", color = TextPrimary) },
                text = { Text("The files are removed from your phone. This cannot be undone.", color = TextSecondary) },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        showBulkDeleteConfirm = false
                        viewModel.requestDeleteSelected()
                    }) { Text("Delete", color = Color(0xFFFF6B6B)) }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showBulkDeleteConfirm = false }) {
                        Text("Cancel", color = TextPrimary)
                    }
                }
            )
        }

        // Create Playlist Dialog (Starts EMPTY, fixing playlist bug!)
        if (showNewPlaylist) {
            CreatePlaylistDialog(
                onDismiss = { viewModel.showNewPlaylistDialog.value = false },
                onConfirm = { name ->
                    val initialIds = if (isSelecting) selectedSongIds.toList() else emptyList()
                    viewModel.createPlaylist(name, initialIds)
                }
            )
        }

        // Playlist Picker Sheet
        if (showPlaylistPicker) {
            val targetIds = if (isSelecting) selectedSongIds.toList()
            else songForMenu?.id?.let { listOf(it) }
            ?: playerState.currentSong?.id?.let { listOf(it) }
            ?: emptyList()

            PlaylistPickerDialog(
                playlists = customPlaylists,
                targetSongIds = targetIds,
                onDismiss = { viewModel.showPlaylistPicker.value = false },
                onCreateNewPlaylist = {
                    viewModel.showPlaylistPicker.value = false
                    viewModel.showNewPlaylistDialog.value = true
                },
                onPlaylistSelected = { plId, plName ->
                    viewModel.addSongsToPlaylist(plId, plName, targetIds)
                }
            )
        }

        if (showPlaybackHealth) {
            com.example.ui.components.PlaybackHealthDialog(
                batteryExempt = com.example.data.media.PlaybackGuard.isExempt(appContext),
                notificationsAllowed = com.example.data.media.PlaybackGuard.notificationsAllowed(appContext),
                oemName = com.example.data.media.PlaybackGuard.aggressiveOem(),
                stopCount = com.example.data.media.PlaybackGuard.stopCount(appContext),
                onRequestExemption = {
                    com.example.data.media.PlaybackGuard.requestExemption(appContext)
                    showPlaybackHealth = false
                },
                onDismiss = { showPlaybackHealth = false }
            )
        }

        // The profile covers the whole screen, header included.
        if (showProfile) {
            ProfileScreen(
                name = prefs.profileName,
                avatarPath = prefs.profileAvatarUri,
                onPickPhoto = {
                    profilePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRemovePhoto = { viewModel.clearProfilePhoto() },
                onSave = { newName -> viewModel.updateProfile(newName, null) },
                onClose = { showProfile = false }
            )
        }

        // Profile photo: pick a picture, crop it square, then keep it on the phone.
        val profileCrop = profileCropUri
        if (profileCrop != null) {
            CoverCropDialog(
                source = profileCrop,
                onDismiss = { profileCropUri = null },
                onCropped = { square ->
                    profileCropUri = null
                    val file = java.io.File(appContext.cacheDir, "profile_avatar.png")
                    runCatching {
                        file.outputStream().use { out ->
                            square.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                        }
                    }
                    viewModel.updateProfile(prefs.profileName, Uri.fromFile(file))
                }
            )
        }
    }
}

/**
 * One row on the most-played page: its place, the track, and how many times it was played.
 */
@Composable
private fun TopSongRow(
    rank: Int,
    entry: TopSong,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val song = entry.song
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$rank",
            color = if (isCurrent) BrandGreen else TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(24.dp),
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceDark3),
            contentAlignment = Alignment.Center
        ) {
            if (!song.albumArtUri.isNullOrEmpty()) {
                AsyncImage(
                    model = song.albumArtUri,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) BrandGreen else TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = if (entry.plays == 1) "1 play" else "${entry.plays} plays",
            color = if (isCurrent && isPlaying) BrandGreen else TextSecondary,
            fontSize = 11.sp
        )
    }
}

/** One artist on the most-played page; tapping opens all of that artist's tracks. */
@Composable
private fun TopArtistCard(artist: TopArtist, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(SurfaceDark3),
            contentAlignment = Alignment.Center
        ) {
            if (!artist.artworkUri.isNullOrEmpty()) {
                AsyncImage(
                    model = artist.artworkUri,
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = artist.name,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (artist.plays == 1) "1 play" else "${artist.plays} plays",
            color = TextSecondary,
            fontSize = 10.sp
        )
    }
}

/**
 * One tap cycles the songs list: A-Z, then newest, then most played. The label always says
 * which order is showing, so a tap never has to be remembered.
 */
@Composable
private fun LibrarySortButton(
    sort: String,
    onClick: () -> Unit
) {
    val label = when (sort) {
        "NEWEST" -> "Newest"
        "MOST_PLAYED" -> "Most played"
        else -> "A-Z"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceDark2)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("library_sort_btn")
    ) {
        Icon(
            imageVector = Icons.Default.SwapVert,
            contentDescription = null,
            tint = BrandGreen,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * The explicit rescan action: walks the device, adds every audio file it finds and refreshes the
 * library. Sits in the All Songs header so it is visible without opening a menu.
 */
@Composable
private fun RescanLibraryButton(
    isScanning: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceDark2)
            .clickable(enabled = !isScanning, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("rescan_library_btn")
    ) {
        if (isScanning) {
            CircularProgressIndicator(
                color = BrandGreen,
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = null,
                tint = BrandGreen,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = if (isScanning) "Scanning" else "Rescan",
            color = BrandGreen,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

/**
 * Short time-of-day greeting for the library header. Recomputed every quarter of an hour, so the
 * header still says good morning when the phone is picked up at noon.
 */
@Composable
private fun timeOfDayGreeting(): String {
    val greeting by produceState(initialValue = greetingForHour(currentHour())) {
        while (true) {
            delay(15 * 60 * 1000L)
            value = greetingForHour(currentHour())
        }
    }
    return greeting
}

private fun currentHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

private fun greetingForHour(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    // Late night keeps "good evening": "good night" reads as a goodbye.
    else -> "Good evening"
}


/** Same track saved in several folders: same title, artist and length (to the second). */
private fun trackKey(s: com.example.data.model.Song): String =
    "${s.title.trim().lowercase()}|${s.artist.trim().lowercase()}|${s.durationMs / 1000}"

/** Shown when the device has no audio files (yet): says so, and offers the scan. */
@Composable
private fun EmptyLibraryState(isScanning: Boolean, onScan: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 96.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = SurfaceBorder,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (isScanning) "Scanning your library" else "Your library is empty",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isScanning) "Looking for audio files on this device."
            else "No audio files were found on this device yet. If your music is in a folder the scanner skips, tap Rescan.",
            color = TextSecondary,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onScan,
            enabled = !isScanning,
            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = PitchBlack),
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
        ) {
            Text(
                text = if (isScanning) "Scanning…" else "Scan now",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}
