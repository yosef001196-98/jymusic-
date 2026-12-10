package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lyrics.AutoLyrics
import com.example.data.lyrics.LyricLine
import com.example.data.lyrics.LyricsStatus
import com.example.data.media.PlayerState
import com.example.data.model.Song
import com.example.ui.components.LyricsScreen
import com.example.ui.components.NowPlayingSheet
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.SelectionTopBar
import com.example.ui.components.SongItemRow
import com.example.ui.theme.PitchBlack
import com.example.ui.viewmodel.AutoLyricsUiState
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
                    onDismiss = {}, onTranslate = {}, onEdit = {},
                    onWrongSong = {}, onRetry = {},
                    onSearchAgain = {}, onSearchTitle = {}, onSearchArtist = {},
                    onSeek = null
                )
            }
        }
    }
}
