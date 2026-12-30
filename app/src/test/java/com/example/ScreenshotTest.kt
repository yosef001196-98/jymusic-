package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lyrics.AutoLyrics
import com.example.data.lyrics.LyricLine
import com.example.data.lyrics.LyricsStatus
import com.example.data.media.PlayerState
import com.example.data.model.Song
import com.example.ui.components.HomeHeader
import com.example.ui.components.LyricsScreen
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.ui.components.MiniPlayer
import com.example.ui.components.PlaybackHealthDialog
import com.example.ui.components.DetailViewScreen
import com.example.ui.components.NowPlayingSheet
import com.example.ui.components.QueueSheetContent
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.SelectionTopBar
import com.example.ui.components.SongItemRow
import com.example.ui.theme.DefaultPalette
import com.example.ui.theme.JYColor
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.JyPalette
import com.example.ui.theme.LocalJyPalette
import com.example.ui.theme.PitchBlack
import com.example.ui.screens.ProfileScreen
import com.example.ui.viewmodel.AutoLyricsUiState
import com.example.ui.viewmodel.DetailView
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * Renders key screens to PNG files that CI uploads as an artifact.
 *
 * The pixels come from drawing the activity's real decor view into a Bitmap under Robolectric's
 * native graphics mode. `captureToImage()` is deliberately avoided: it waits for a window redraw
 * that never happens in a headless Robolectric window and times out.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val songs = listOf(
        Song("1", "Red-Headed-League-Chapter-1", "Unknown Artist", durationMs = 241000, uriString = "", folderName = "Telegram", isLiked = true),
        Song("2", "Sid-1", "Unknown Artist", durationMs = 180000, uriString = "", folderName = "Telegram"),
        Song("3", "Lucifer-Effect-Preface", "Philip Zimbardo", durationMs = 300000, uriString = "", folderName = "Telegram"),
        Song("4", "AUD-20261208-WA0012", "Unknown Artist", durationMs = 95000, uriString = "", folderName = "WhatsApp Audio"),
        Song("5", "Blinding Lights", "The Weeknd", durationMs = 200000, uriString = "", folderName = "Music", isLiked = true),
        Song("6", "Shape of You", "Ed Sheeran", durationMs = 233000, uriString = "", folderName = "Music")
    )

    private fun dir() = File(System.getProperty("user.dir"), "build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        try {
            // Infinite animations would keep Compose busy forever, so drive the clock by hand.
            rule.mainClock.autoAdvance = false
            rule.setContent(content)
            rule.mainClock.advanceTimeBy(1200)
            val view: View = rule.activity.window.decorView
            if (view.width == 0 || view.height == 0) {
                view.measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY)
                )
                view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            }
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File(dir(), "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            File(dir(), "${name}_info.txt").writeText("bitmap ${bmp.width}x${bmp.height}\n")
        } catch (e: Throwable) {
            File(dir(), "${name}_error.txt").writeText(e.stackTraceToString())
        }
    }

    /** Renders one screen with a given palette, so two themes can be compared on the same layout. */
    private fun shootTheme(name: String, palette: JyPalette, content: @Composable () -> Unit) {
        shoot(name) {
            CompositionLocalProvider(LocalJyPalette provides palette) { content() }
        }
    }

    // ---------------------------------------------------------------- palette candidates

    /** 1. The green on black that ships today. */
    private val greenTheme = DefaultPalette

    /** 2. Blue accent on near-black. */
    private val blueTheme = DefaultPalette.copy(
        background = Color(0xFF0A0C10),
        surface = Color(0xFF12161D),
        surfaceHigh = Color(0xFF1A1F28),
        surfaceHighest = Color(0xFF242B36),
        hairline = Color(0x1FFFFFFF),
        accent = Color(0xFF4C9AFF),
        accentDim = Color(0xFF3B7AD0),
        accentWash = Color(0x294C9AFF),
        textPrimary = Color(0xFFF2F5F9),
        textSecondary = Color(0xFFAEB6C2),
        textTertiary = Color(0xFF6B7480),
        trackInactive = Color(0xFF2E3641)
    )

    /** 3. Violet accent on near-black. */
    private val violetTheme = DefaultPalette.copy(
        background = Color(0xFF0B0910),
        surface = Color(0xFF141020),
        surfaceHigh = Color(0xFF1D1830),
        surfaceHighest = Color(0xFF272040),
        hairline = Color(0x1FFFFFFF),
        accent = Color(0xFFA78BFA),
        accentDim = Color(0xFF8B6FE0),
        accentWash = Color(0x29A78BFA),
        textPrimary = Color(0xFFF4F1FB),
        textSecondary = Color(0xFFB4ACCA),
        textTertiary = Color(0xFF6E6683),
        trackInactive = Color(0xFF2E2840)
    )

    /** 4. Graphite and off-white: low contrast, warm greys, for reading in the dark. */
    private val graphiteTheme = DefaultPalette.copy(
        background = Color(0xFF121314),
        surface = Color(0xFF191A1C),
        surfaceHigh = Color(0xFF212325),
        surfaceHighest = Color(0xFF2A2D30),
        hairline = Color(0x1AFFFFFF),
        accent = Color(0xFFC8C4BC),
        accentDim = Color(0xFFA8A49C),
        accentWash = Color(0x29C8C4BC),
        textPrimary = Color(0xFFE6E3DD),
        textSecondary = Color(0xFFA8A59F),
        textTertiary = Color(0xFF6F6D69),
        onAccent = Color(0xFF141414),
        trackInactive = Color(0xFF33363A)
    )

    // ---------------------------------------------------------------- screens

    @Composable
    private fun SongsSample() {
        val palette = LocalJyPalette.current
        Column(Modifier.fillMaxSize().background(palette.background)) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 20.dp)) {
                Text("Songs", color = palette.textPrimary, fontSize = 26.sp)
            }
            songs.forEachIndexed { i, s ->
                SongItemRow(
                    song = s, isPlaying = i == 2, isCurrent = i == 2,
                    isSelecting = false, isSelected = false,
                    onClick = {}, onLongClick = {}, onMenuClick = {}
                )
            }
        }
    }

    @Composable
    private fun NowPlayingSample() {
        val palette = LocalJyPalette.current
        Box(Modifier.fillMaxSize().background(palette.background)) {
            NowPlayingSheet(
                isVisible = true,
                playerState = PlayerState(
                    currentSong = songs[4],
                    isPlaying = true,
                    currentPositionMs = 67000,
                    durationMs = 200000,
                    queue = songs,
                    queueIndex = 4
                ),
                onClose = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
                onSeek = {}, onToggleShuffle = {}, onCycleRepeat = {},
                onToggleLike = {}, onAddToPlaylist = {}, onOpenSpeed = {},
                onOptionsClick = {}, onOpenLyrics = {}, onOpenSleepTimer = {},
                onOpenEqualizer = {}, onOpenQueue = {}
            )
        }
    }

    // ---------------------------------------------------------------- theme mockups

    @Test
    fun themeGreenSongs() = shootTheme("theme_green_songs", greenTheme) { SongsSample() }

    @Test
    fun themeBlueSongs() = shootTheme("theme_blue_songs", blueTheme) { SongsSample() }

    @Test
    fun themeVioletSongs() = shootTheme("theme_violet_songs", violetTheme) { SongsSample() }

    @Test
    fun themeGraphiteSongs() = shootTheme("theme_graphite_songs", graphiteTheme) { SongsSample() }

    @Test
    fun themeGreenNowPlaying() = shootTheme("theme_green_now_playing", greenTheme) { NowPlayingSample() }

    @Test
    fun themeBlueNowPlaying() = shootTheme("theme_blue_now_playing", blueTheme) { NowPlayingSample() }

    @Test
    fun themeVioletNowPlaying() = shootTheme("theme_violet_now_playing", violetTheme) { NowPlayingSample() }

    @Test
    fun themeGraphiteNowPlaying() = shootTheme("theme_graphite_now_playing", graphiteTheme) { NowPlayingSample() }

    // ---------------------------------------------------------------- mini player variants

    @Composable
    private fun MiniPlayerSample(
        translucent: Boolean,
        showArt: Boolean = true,
        showArtist: Boolean = true,
        showNextButton: Boolean = true,
        showProgress: Boolean = true,
        minimal: Boolean = false
    ) {
        val palette = LocalJyPalette.current
        // The wash is bright where the bar sits, so a translucent bar actually shows it through:
        // over plain black a frosted bar looks identical to a solid one.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.background,
                            palette.surfaceHigh,
                            palette.accent.copy(alpha = 0.85f)
                        )
                    )
                )
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 18.dp)) {
                songs.take(4).forEachIndexed { i, s ->
                    SongItemRow(
                        song = s, isPlaying = false, isCurrent = i == 1,
                        isSelecting = false, isSelected = false,
                        onClick = {}, onLongClick = {}, onMenuClick = {}
                    )
                }
            }
            MiniPlayer(
                playerState = PlayerState(
                    currentSong = songs[4],
                    isPlaying = true,
                    currentPositionMs = 67000,
                    durationMs = 200000,
                    queue = songs,
                    queueIndex = 4
                ),
                onExpand = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
                translucent = translucent,
                showArt = showArt,
                showArtist = showArtist,
                showNextButton = showNextButton,
                showProgress = showProgress,
                minimal = minimal,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
            )
        }
    }

    @Test
    fun miniFloating() = shoot("mini_floating") {
        CompositionLocalProvider(LocalJyPalette provides greenTheme) { MiniPlayerSample(translucent = false) }
    }

    @Test
    fun miniFrosted() = shoot("mini_frosted") {
        CompositionLocalProvider(LocalJyPalette provides greenTheme) { MiniPlayerSample(translucent = true) }
    }

    // Progressively cleaner frosted bars: each one takes one more thing away.
    @Test
    fun miniCleanA() = shoot("mini_clean_a") {
        CompositionLocalProvider(LocalJyPalette provides greenTheme) {
            MiniPlayerSample(translucent = true, showNextButton = false)
        }
    }

    @Test
    fun miniCleanB() = shoot("mini_clean_b") {
        CompositionLocalProvider(LocalJyPalette provides greenTheme) {
            MiniPlayerSample(
                translucent = true,
                showNextButton = false,
                showArt = false,
                showArtist = false
            )
        }
    }

    @Test
    fun miniCleanC() = shoot("mini_clean_c") {
        CompositionLocalProvider(LocalJyPalette provides greenTheme) {
            MiniPlayerSample(translucent = true, minimal = true)
        }
    }

    // ---------------------------------------------------------------- the shipped bar

    /**
     * The app as it ships in 1.12: the real theme, the real rows, and MiniPlayer called exactly
     * the way HomeScreen calls it - no optional arguments at all - so this is what the bar does
     * in the app, not a variant of it.
     */
    @Test
    fun realAppSongs() = shoot("real_app_songs") {
        MyApplicationTheme {
            Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                    Text(
                        "Songs",
                        color = JYColor.TextPrimary,
                        fontSize = 26.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 20.dp)
                    )
                    repeat(3) {
                        songs.forEachIndexed { i, s ->
                            SongItemRow(
                                song = s, isPlaying = false, isCurrent = i == 1,
                                isSelecting = false, isSelected = false,
                                onClick = {}, onLongClick = {}, onMenuClick = {}
                            )
                        }
                    }
                }
                MiniPlayer(
                    playerState = PlayerState(
                        currentSong = songs[4],
                        isPlaying = true,
                        currentPositionMs = 67000,
                        durationMs = 200000,
                        queue = songs,
                        queueIndex = 4
                    ),
                    onExpand = {},
                    onTogglePlay = {},
                    onNext = {},
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)
                )
            }
        }
    }

    /** A stand-in profile photo, written to disk so the avatar goes through the app's own decode. */
    private fun writeTestPhoto(name: String): String {
        val file = File(rule.activity.cacheDir, name)
        val bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 240f, 240f,
            intArrayOf(0xFF6E8BFF.toInt(), 0xFF9B5CF6.toInt(), 0xFF2B1B4A.toInt()),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 240f, 240f, paint)
        paint.shader = null
        paint.color = 0xFFFFD9A8.toInt()
        canvas.drawCircle(120f, 96f, 44f, paint)
        paint.color = 0xFF1B1030.toInt()
        canvas.drawOval(android.graphics.RectF(48f, 150f, 192f, 280f), paint)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    /** The home header with the photo and the name set, on the real rows and the real bar. */
    @Test
    fun realAppProfileHeader() {
        val photo = writeTestPhoto("profile_photo.png")
        shoot("real_app_profile_header") {
            MyApplicationTheme {
                Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                    Column(Modifier.fillMaxSize()) {
                        HomeHeader(
                            greeting = "Good evening",
                            name = "Youssef",
                            avatarPath = photo,
                            isScanning = false,
                            isSearchVisible = false,
                            onAvatarClick = {},
                            onScanClick = {},
                            onSearchClick = {},
                            onEqualizerClick = {},
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        Column(Modifier.padding(horizontal = 8.dp)) {
                            songs.take(6).forEachIndexed { i, s ->
                                SongItemRow(
                                    song = s, isPlaying = false, isCurrent = i == 1,
                                    isSelecting = false, isSelected = false,
                                    onClick = {}, onLongClick = {}, onMenuClick = {}
                                )
                            }
                        }
                    }
                    MiniPlayer(
                        playerState = PlayerState(
                            currentSong = songs[4],
                            isPlaying = true,
                            currentPositionMs = 67000,
                            durationMs = 200000,
                            queue = songs,
                            queueIndex = 4
                        ),
                        onExpand = {},
                        onTogglePlay = {},
                        onNext = {},
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)
                    )
                }
            }
        }
    }

    /** The profile screen itself, with the photo and the name in place. */
    @Test
    fun realAppProfile() {
        val photo = writeTestPhoto("profile_photo_screen.png")
        shoot("real_app_profile") {
            MyApplicationTheme {
                ProfileScreen(
                    name = "Youssef",
                    avatarPath = photo,
                    onPickPhoto = {},
                    onRemovePhoto = {},
                    onSave = {},
                    onClose = {}
                )
            }
        }
    }

    /**
     * The Now Playing seek bar partway through a long track: fill, dot and both labels have to
     * agree. The song is 12:34 long and the position is 9:49, the case he reported.
     */
    @Test
    fun realAppSeekBar() {
        val long = Song(
            "7", "Medicine Bottle", "Unknown Artist",
            durationMs = 754_000, uriString = "", folderName = "Telegram"
        )
        shoot("real_app_seek_bar") {
            MyApplicationTheme {
                Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                    NowPlayingSheet(
                        isVisible = true,
                        playerState = PlayerState(
                            currentSong = long,
                            isPlaying = true,
                            currentPositionMs = 589_000,
                            durationMs = 754_000,
                            queue = listOf(long),
                            queueIndex = 0
                        ),
                        onClose = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
                        onSeek = {}, onToggleShuffle = {}, onCycleRepeat = {},
                        onToggleLike = {}, onAddToPlaylist = {}, onOpenSpeed = {},
                        onOptionsClick = {}, onOpenLyrics = {}, onOpenSleepTimer = {},
                        onOpenEqualizer = {}, onOpenQueue = {}
                    )
                }
            }
        }
    }

    /** The background-playback screen in the state he would see it: not allowed yet, two stops. */
    @Test
    fun realAppPlaybackHealth() = shoot("real_app_playback_health") {
        MyApplicationTheme {
            Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                PlaybackHealthDialog(
                    batteryExempt = false,
                    notificationsAllowed = true,
                    oemName = "Infinix",
                    stopCount = 2,
                    onRequestExemption = {},
                    onDismiss = {}
                )
            }
        }
    }

    /**
     * Now Playing with a real cover: the ambient background takes its colour, the cover is drawn
     * in slices that shift with the position, and the title block is in place.
     */
    @Test
    fun realAppNowPlayingArt() {
        val photo = writeTestPhoto("np_cover.png")
        val art = "file://" + photo
        val track = songs[4].copy(albumArtUri = art, artOverride = art)
        shoot("real_app_now_playing_art") {
            MyApplicationTheme {
                Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                    NowPlayingSheet(
                        isVisible = true,
                        playerState = PlayerState(
                            currentSong = track,
                            isPlaying = true,
                            currentPositionMs = 589_000,
                            durationMs = 754_000,
                            queue = listOf(track),
                            queueIndex = 0
                        ),
                        onClose = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
                        onSeek = {}, onToggleShuffle = {}, onCycleRepeat = {},
                        onToggleLike = {}, onAddToPlaylist = {}, onOpenSpeed = {},
                        onOptionsClick = {}, onOpenLyrics = {}, onOpenSleepTimer = {},
                        onOpenEqualizer = {}, onOpenQueue = {}
                    )
                }
            }
        }
    }

    /**
     * The same player with the app in Arabic, so the seek bar can be checked in the layout
     * direction it is actually used in: the fill grows from the left, the dot rides its end,
     * elapsed sits on the left and "-1:29" on the right.
     */
    @Test
    fun realAppNowPlayingRtl() {
        val photo = writeTestPhoto("np_cover_rtl.png")
        val art = "file://" + photo
        val track = songs[4].copy(albumArtUri = art, artOverride = art)
        shoot("real_app_now_playing_rtl") {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            MyApplicationTheme {
                Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                    NowPlayingSheet(
                        isVisible = true,
                        playerState = PlayerState(
                            currentSong = track,
                            isPlaying = true,
                            currentPositionMs = 589_000,
                            durationMs = 754_000,
                            queue = listOf(track),
                            queueIndex = 0
                        ),
                        onClose = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
                        onSeek = {}, onToggleShuffle = {}, onCycleRepeat = {},
                        onToggleLike = {}, onAddToPlaylist = {}, onOpenSpeed = {},
                        onOptionsClick = {}, onOpenLyrics = {}, onOpenSleepTimer = {},
                        onOpenEqualizer = {}, onOpenQueue = {}
                    )
                }
            }
        }
        }
    }

    // ---------------------------------------------------------------- existing shots

    @Test
    fun songsList() {
        shoot("songs_list") {
            Column(Modifier.fillMaxSize().background(PitchBlack)) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 20.dp)) {
                    Text("Songs", color = Color.White, fontSize = 26.sp)
                }
                songs.forEachIndexed { i, s ->
                    SongItemRow(
                        song = s, isPlaying = i == 2, isCurrent = i == 2,
                        isSelecting = false, isSelected = false,
                        onClick = {}, onLongClick = {}, onMenuClick = {}
                    )
                }
            }
        }
    }

    @Test
    fun selectionMode() {
        shoot("selection_mode") {
            Box(Modifier.fillMaxSize().background(PitchBlack)) {
                Column(Modifier.padding(top = 96.dp, start = 8.dp, end = 8.dp)) {
                    songs.forEachIndexed { i, s ->
                        SongItemRow(
                            song = s, isPlaying = false, isCurrent = false,
                            isSelecting = true, isSelected = i == 2 || i == 3,
                            onClick = {}, onLongClick = {}, onMenuClick = {}
                        )
                    }
                }
                SelectionTopBar(
                    selectedCount = 2, allSelected = false,
                    onSelectAll = {}, onClose = {},
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                SelectionActionBar(
                    onLike = {}, onPlayNext = {}, onAddTo = {}, onEdit = {},
                    onShare = {}, onHide = {}, onDelete = {},
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    @Test
    fun nowPlaying() {
        shoot("now_playing") {
            Box(Modifier.fillMaxSize().background(PitchBlack)) {
                NowPlayingSheet(
                    isVisible = true,
                    playerState = PlayerState(
                        currentSong = songs[4],
                        isPlaying = true,
                        currentPositionMs = 67000,
                        durationMs = 200000,
                        queue = songs,
                        queueIndex = 4
                    ),
                    onClose = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
                    onSeek = {}, onToggleShuffle = {}, onCycleRepeat = {},
                    onToggleLike = {}, onAddToPlaylist = {}, onOpenSpeed = {},
                    onOptionsClick = {}, onOpenLyrics = {}, onOpenSleepTimer = {},
                    onOpenEqualizer = {}, onOpenQueue = {}
                )
            }
        }
    }

    @Test
    fun lyricsScreen() {
        // A timed, translated song so the shot shows the focus line and the grey translation
        // under each line, not just a flat block of text.
        val timed = AutoLyrics(
            status = LyricsStatus.FOUND,
            source = "LRCLIB",
            trackName = "Blinding Lights",
            artistName = "The Weeknd",
            lines = listOf(
                LyricLine(0, "Yeah, I've been tryna call"),
                LyricLine(12000, "I've been on my own for long enough"),
                LyricLine(24000, "Maybe you can show me how to love"),
                LyricLine(36000, "I've been looking for somebody"),
                LyricLine(48000, "I've been drowning in the night")
            )
        )
        shoot("lyrics_screen") {
            Box(Modifier.fillMaxSize().background(PitchBlack), contentAlignment = Alignment.Center) {
                LyricsScreen(
                    song = songs[4],
                    state = AutoLyricsUiState(
                        auto = timed,
                        translation = listOf(
                            "أيوه، كنت بحاول أتصل",
                            "كنت لوحدي وقت طويل كفاية",
                            "ممكن توريني إزاي أحب",
                            "كنت بدور على حد",
                            "كنت غرقان في الليل"
                        ),
                        showTranslation = true
                    ),
                    positionMs = 26000,
                    isPlaying = true,
                    durationMs = 200000,
                    onTogglePlayPause = {},
                    onDismiss = {}, onTranslate = {}, onEdit = {},
                    onRetry = {},
                    onSearchAgain = {}, onSearchTitle = {}, onSearchArtist = {},
                    onSeek = null
                )
            }
        }
    }

    // ---------------------------------------------------------------- icon/text fix shots

    /** Home: header actions, tab chips, song rows with menu buttons, and the mini player. */
    @Test
    fun fixHome() = shoot("fix_home") {
        MyApplicationTheme {
            Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                Column(Modifier.fillMaxSize()) {
                    HomeHeader(
                        greeting = "Good evening",
                        name = "Youssef",
                        avatarPath = null,
                        isScanning = false,
                        isSearchVisible = false,
                        onAvatarClick = {},
                        onScanClick = {},
                        onSearchClick = {},
                        onEqualizerClick = {},
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Songs", "Top", "Playlists", "Artists").forEachIndexed { i, label ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (i == 0) JYColor.Accent else JYColor.SurfaceHigh)
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    label,
                                    color = if (i == 0) JYColor.OnAccent else JYColor.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Column(Modifier.padding(horizontal = 8.dp)) {
                        songs.forEachIndexed { i, song ->
                            SongItemRow(
                                song = song, isPlaying = i == 4, isCurrent = i == 4,
                                isSelecting = false, isSelected = false,
                                onClick = {}, onLongClick = {}, onMenuClick = {}
                            )
                        }
                    }
                }
                MiniPlayer(
                    playerState = PlayerState(
                        currentSong = songs[4], isPlaying = true,
                        currentPositionMs = 67000, durationMs = 200000,
                        queue = songs, queueIndex = 4
                    ),
                    onExpand = {}, onTogglePlay = {}, onNext = {},
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .navigationBarsPadding().padding(bottom = 8.dp)
                )
            }
        }
    }

    /** Playlist detail: back/delete, add/shuffle and the round play button. */
    @Test
    fun fixPlaylist() = shoot("fix_playlist") {
        MyApplicationTheme {
            DetailViewScreen(
                detailView = DetailView.PlaylistView("Night Drive", songs, playlistId = 1L),
                currentSongId = songs[4].id,
                isPlaying = true,
                isSelecting = false,
                selectedSongIds = emptySet(),
                onBack = {}, onPlayAll = {}, onSongClick = {},
                onSongLongClick = {}, onSongMenuClick = {},
                onDeletePlaylist = {}, onAddSongs = {}
            )
        }
    }

    /** Now Playing with shuffle and repeat on, so the active states show. */
    @Test
    fun fixNowPlaying() = shoot("fix_now_playing") {
        MyApplicationTheme {
            Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                NowPlayingSheet(
                    isVisible = true,
                    playerState = PlayerState(
                        currentSong = songs[4], isPlaying = true,
                        currentPositionMs = 67000, durationMs = 200000,
                        queue = songs, queueIndex = 4,
                        isShuffle = true,
                        repeatMode = com.example.data.model.RepeatMode.ALL
                    ),
                    onClose = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
                    onSeek = {}, onToggleShuffle = {}, onCycleRepeat = {},
                    onToggleLike = {}, onAddToPlaylist = {}, onOpenSpeed = {},
                    onOptionsClick = {}, onOpenLyrics = {}, onOpenSleepTimer = {},
                    onOpenEqualizer = {}, onOpenQueue = {}
                )
            }
        }
    }

    /** Queue sheet with upcoming entries and their move/remove buttons. */
    @Test
    fun fixQueue() = shoot("fix_queue") {
        MyApplicationTheme {
            Box(Modifier.fillMaxSize().background(JYColor.Background)) {
                QueueSheetContent(
                    queue = songs,
                    currentIndex = 1,
                    queueItemIds = songs.indices.map { (it + 1).toLong() },
                    onMove = { _, _ -> }, onRemove = {}
                )
            }
        }
    }

    /** Profile/settings with the Groq key field, masked, and its actions. */
    @Test
    fun fixProfileGroq() {
        val photo = writeTestPhoto("profile_photo_groq.png")
        shoot("fix_profile_groq") {
            MyApplicationTheme {
                ProfileScreen(
                    name = "Youssef",
                    avatarPath = photo,
                    onPickPhoto = {},
                    onRemovePhoto = {},
                    onSave = {},
                    onClose = {},
                    hasGroqKey = true,
                    groqKeyMessage = "المفتاح شغال",
                    groqKeyTesting = false,
                    onSaveGroqKey = {},
                    onClearGroqKey = {},
                    onTestGroqKey = {}
                )
            }
        }
    }
}
