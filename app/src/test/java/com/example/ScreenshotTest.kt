package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.data.model.Song
import com.example.ui.components.AutoLyricsDialog
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.SelectionTopBar
import com.example.ui.components.SongItemRow
import com.example.ui.theme.PitchBlack
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders key screens to PNG files that CI uploads as an artifact. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    private val songs = listOf(
        Song("1", "Red-Headed-League-Chapter-1", "Unknown Artist", durationMs = 241000, uriString = "", folderName = "Telegram", isLiked = true),
        Song("2", "Sid-1", "Unknown Artist", durationMs = 180000, uriString = "", folderName = "Telegram"),
        Song("3", "Lucifer-Effect-Preface", "Philip Zimbardo", durationMs = 300000, uriString = "", folderName = "Telegram"),
        Song("4", "AUD-20261208-WA0012", "Unknown Artist", durationMs = 95000, uriString = "", folderName = "WhatsApp Audio"),
        Song("5", "Blinding Lights", "The Weeknd", durationMs = 200000, uriString = "", folderName = "Music", isLiked = true),
        Song("6", "Shape of You", "Ed Sheeran", durationMs = 233000, uriString = "", folderName = "Music")
    )

    private fun dir() = File(System.getProperty("user.dir"), "build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        try {
            // Infinite animations would keep Compose "busy" forever, so drive the clock by hand.
            rule.mainClock.autoAdvance = false
            rule.setContent(content)
            rule.mainClock.advanceTimeBy(1000)
            val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
            File(dir(), "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: Throwable) {
            File(dir(), "${name}_error.txt").writeText(e.stackTraceToString())
        }
    }

    @Test
    fun songsList() {
        shoot("songs_list") {
            Column(Modifier.fillMaxSize().background(PitchBlack).padding(horizontal = 8.dp, vertical = 16.dp)) {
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
                Column(Modifier.padding(top = 120.dp, start = 8.dp, end = 8.dp)) {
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
                    onAddTo = {}, onPlayNext = {}, onShare = {}, onHide = {}, onDelete = {},
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    @Test
    fun lyricsScreen() {
        // Best effort: the lyrics screen is a dialog window with its own view model.
        shoot("lyrics_screen") {
            Box(Modifier.fillMaxSize().background(PitchBlack)) {
                AutoLyricsDialog(
                    song = songs[4],
                    manualLyrics = "Yeah, I've been tryna call\nI've been on my own for long enough\nMaybe you can show me how to love",
                    positionMs = null,
                    onDismiss = {},
                    onSaveManualLyrics = {}
                )
            }
        }
    }
}
