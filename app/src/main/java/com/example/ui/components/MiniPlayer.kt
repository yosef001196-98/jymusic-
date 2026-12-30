package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.media.PlayerState
import com.example.ui.theme.LocalJyPalette
import com.example.ui.theme.JYRadius
import com.example.ui.theme.JYSize
import com.example.ui.theme.JYSpace
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * Persistent mini player, Spotify shape with Lark Player behaviour:
 * rounded card, artwork on the left, thin progress line along the bottom,
 * tap to open Now Playing, swipe up to open it, swipe left/right to skip.
 */
@Composable
fun MiniPlayer(
    playerState: PlayerState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
    onNext: (() -> Unit)? = null,
    onPrevious: (() -> Unit)? = null,
    // Frosted bar: what is behind it shows through instead of a solid card. Ships on.
    translucent: Boolean = true,
    // Which parts of the bar are shown. These defaults are the bar the app ships:
    // artwork, title, artist, play/pause and the thin progress line, no next button.
    showArt: Boolean = true,
    showArtist: Boolean = true,
    showNextButton: Boolean = false,
    showProgress: Boolean = true,
    // The minimum: one pill, play/pause on the left, the title beside it, nothing else.
    minimal: Boolean = false
) {
    val palette = LocalJyPalette.current
    val song = playerState.currentSong ?: return

    val progress = if (playerState.durationMs > 0) {
        (playerState.currentPositionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    var dragY by remember { mutableFloatStateOf(0f) }
    var swipeX by remember { mutableFloatStateOf(0f) }

    if (minimal) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = JYSpace.l, vertical = JYSpace.xs)
                .clip(RoundedCornerShape(JYRadius.pill))
                .background(palette.surfaceHigh.copy(alpha = 0.72f))
                .clickable(onClick = onExpand)
                .padding(horizontal = JYSpace.s, vertical = JYSpace.xs)
                .testTag("mini_player"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(JYSize.touch)
                    .clip(RoundedCornerShape(JYRadius.pill))
                    .clickable(onClick = onTogglePlay)
                    .testTag("mini_play_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playerState.isPlaying) JYIcons.Pause else JYIcons.Play,
                    contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(JYSize.miniPlayIcon)
                )
            }
            Spacer(Modifier.width(JYSpace.s))
            Text(
                text = song.title,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JYSpace.s, vertical = JYSpace.xs)
            .graphicsLayer { translationY = dragY }
            .clip(RoundedCornerShape(JYRadius.mini))
            .background(if (translucent) palette.surfaceHigh.copy(alpha = 0.72f) else palette.surfaceHigh)
            .border(1.dp, palette.hairline, RoundedCornerShape(JYRadius.mini))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragY < -48.dp.toPx()) onExpand()
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        dragY = (dragY + amount).coerceIn(-72.dp.toPx(), 0f)
                    }
                )
            }
            .pointerInput(onNext, onPrevious) {
                if (onNext != null || onPrevious != null) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val threshold = 56.dp.toPx()
                            if (swipeX < -threshold) onNext?.invoke()
                            else if (swipeX > threshold) onPrevious?.invoke()
                            swipeX = 0f
                        },
                        onDragCancel = { swipeX = 0f },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            swipeX += amount
                        }
                    )
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onExpand() })
            }
            .testTag("mini_player")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = JYSpace.s, end = JYSpace.xs, top = JYSpace.s, bottom = JYSpace.s),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showArt) {
                Box(
                    modifier = Modifier
                        .size(JYSize.miniArt)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (!song.albumArtUri.isNullOrEmpty()) {
                        AsyncImage(
                            model = song.albumArtUri,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().fillMaxHeight()
                        )
                    } else {
                        Icon(
                            imageVector = JYIcons.MusicNote,
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.width(JYSpace.m))
            } else {
                Spacer(Modifier.width(JYSpace.s))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showArtist) {
                    Text(
                        text = song.artist,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showNextButton && onNext != null) {
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(JYSize.touch)
                        .testTag("mini_next_button")
                ) {
                    Icon(
                        imageVector = JYIcons.Next,
                        contentDescription = "Next track",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(JYSize.touch)
                    .clip(RoundedCornerShape(JYRadius.pill))
                    .background(palette.accent)
                    .clickable(onClick = onTogglePlay)
                    .testTag("mini_play_button"),
                contentAlignment = Alignment.Center
            ) {
                if (playerState.isBuffering) {
                    CircularProgressIndicator(
                        color = palette.onAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (playerState.isPlaying) JYIcons.Pause else JYIcons.Play,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = palette.onAccent,
                        modifier = Modifier.size(JYSize.miniPlayIcon)
                    )
                }
            }
        }

        // Progress line pinned to the bottom edge of the card.
        if (showProgress) {
            // Left-to-right like the full seek bar, so the line fills the same way in Arabic.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(JYSize.miniProgressHeight)
                        .background(palette.trackInactive)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(palette.accent)
                    )
                }
            }
        }
    }
}
