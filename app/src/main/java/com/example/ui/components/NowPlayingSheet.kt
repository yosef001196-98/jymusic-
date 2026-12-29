package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.example.data.media.PlayerState
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.ui.theme.LocalJyPalette
import com.example.ui.theme.JYRadius
import com.example.ui.theme.JYSize
import com.example.ui.theme.JYSpace
import com.example.ui.theme.JYType
import kotlin.math.roundToInt
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * Now Playing.
 *
 * Layout follows the Spotify shape: top bar, big square artwork, song name with the
 * like button, thin seek bar, one transport row with a white circular play button,
 * and a row of quick actions at the bottom.
 *
 * Behaviour follows Lark Player: swipe the artwork left/right to change track,
 * swipe down anywhere to collapse, double tap the artwork to like,
 * tap the artwork to play/pause, drag the seek bar to scrub.
 */
@Composable
fun NowPlayingSheet(
    isVisible: Boolean,
    playerState: PlayerState,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenSpeed: () -> Unit,
    onOptionsClick: () -> Unit,
    onOpenLyrics: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {}
) {
    BackHandler(enabled = isVisible) { onClose() }

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(320, easing = FastOutSlowInEasing)
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(260, easing = FastOutSlowInEasing)
        )
    ) {
        val song = playerState.currentSong
        if (song != null) {
            NowPlayingContent(
                song = song,
                playerState = playerState,
                onClose = onClose,
                onTogglePlay = onTogglePlay,
                onNext = onNext,
                onPrevious = onPrevious,
                onSeek = onSeek,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onToggleLike = onToggleLike,
                onAddToPlaylist = onAddToPlaylist,
                onOpenSpeed = onOpenSpeed,
                onOptionsClick = onOptionsClick,
                onOpenLyrics = onOpenLyrics,
                onOpenSleepTimer = onOpenSleepTimer,
                onOpenEqualizer = onOpenEqualizer,
                onOpenQueue = onOpenQueue,
                onOpenArtist = onOpenArtist
            )
        }
    }
}

@Composable
private fun NowPlayingContent(
    song: Song,
    playerState: PlayerState,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenSpeed: () -> Unit,
    onOptionsClick: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {}
) {
    val palette = LocalJyPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // The cover art picks the ambient colour behind the screen, and it eases into the next
    // track's colour instead of snapping.
    var ambientTarget by remember { mutableStateOf(palette.accent) }
    val ambient by androidx.compose.animation.animateColorAsState(
        targetValue = ambientTarget,
        animationSpec = tween(durationMillis = 650),
        label = "ambientColour"
    )
    LaunchedEffect(song.albumArtUri) {
        val art = song.albumArtUri
        if (art.isNullOrEmpty()) {
            ambientTarget = palette.accent
        } else {
            try {
                val request = ImageRequest.Builder(context).data(art).allowHardware(false).build()
                val drawable = context.imageLoader.execute(request).drawable
                if (drawable is android.graphics.drawable.BitmapDrawable) {
                    androidx.palette.graphics.Palette.from(drawable.bitmap).generate { palette ->
                        val rgb = palette?.vibrantSwatch?.rgb
                            ?: palette?.dominantSwatch?.rgb
                            ?: palette?.mutedSwatch?.rgb
                        if (rgb != null) ambientTarget = Color(rgb)
                    }
                }
            } catch (e: Exception) {
                ambientTarget = palette.accent
            }
        }
    }

    // Drag down to collapse.
    var dragY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = dragY }
            .background(palette.background)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragY > 140.dp.toPx()) onClose()
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        dragY = (dragY + amount).coerceAtLeast(0f)
                    }
                )
            }
            .testTag("now_playing_screen")
    ) {
        if (!song.albumArtUri.isNullOrEmpty()) {
            AsyncImage(
                model = song.albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(60.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ambient.copy(alpha = 0.45f),
                        0.42f to palette.background.copy(alpha = 0.86f),
                        1f to palette.background
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = JYSpace.xxl)
        ) {
            TopBar(
                // "Unknown Album" is noise; the folder the file lives in says more.
                album = song.album.takeIf { it.isNotBlank() && !it.equals("Unknown Album", true) }
                    ?: song.folderName,
                sleepMinutes = playerState.sleepTimerMinutesRemaining,
                onClose = onClose,
                onOptionsClick = onOptionsClick
            )

            // Artwork takes whatever vertical space is left, always square.
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = JYSpace.l),
                contentAlignment = Alignment.Center
            ) {
                val side = if (maxWidth < maxHeight) maxWidth else maxHeight
                val artProgress = if (playerState.durationMs > 0L) {
                    (playerState.currentPositionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Artwork(
                    song = song,
                    side = side,
                    progress = artProgress,
                    ambient = ambient,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onTogglePlay = onTogglePlay,
                    onToggleLike = onToggleLike
                )
            }

            TitleRow(
                song = song,
                onToggleLike = onToggleLike,
                onAddToPlaylist = onAddToPlaylist,
                onOpenArtist = onOpenArtist,
                hapticTick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
            )

            Spacer(Modifier.height(JYSpace.m))

            SeekBar(
                positionMs = playerState.currentPositionMs,
                durationMs = playerState.durationMs,
                onSeek = onSeek
            )

            Spacer(Modifier.height(JYSpace.s))

            TransportRow(
                isPlaying = playerState.isPlaying,
                isBuffering = playerState.isBuffering,
                isShuffle = playerState.isShuffle,
                repeatMode = playerState.repeatMode,
                onTogglePlay = onTogglePlay,
                onNext = onNext,
                onPrevious = onPrevious,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                hapticTick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
            )

            Spacer(Modifier.height(JYSpace.l))

            QuickActionsRow(
                speed = playerState.speedSettings.speed,
                sleepMinutes = playerState.sleepTimerMinutesRemaining,
                onOpenSpeed = onOpenSpeed,
                onOpenSleepTimer = onOpenSleepTimer,
                onOpenLyrics = onOpenLyrics,
                onOpenEqualizer = onOpenEqualizer,
                onOpenQueue = onOpenQueue
            )

            Spacer(Modifier.height(JYSpace.l))
        }
    }
}

@Composable
private fun TopBar(
    album: String,
    sleepMinutes: Int?,
    onClose: () -> Unit,
    onOptionsClick: () -> Unit
) {
    val palette = LocalJyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(JYSize.topBar),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(JYSize.touch)
                .testTag("close_now_playing")
        ) {
            Icon(
                imageVector = JYIcons.ChevronDown,
                contentDescription = "Collapse",
                tint = palette.textPrimary,
                modifier = Modifier.size(28.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = album.ifBlank { "JY Music" },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier.size(JYSize.touch),
            contentAlignment = Alignment.Center
        ) {
            if (sleepMinutes != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(JYRadius.pill))
                        .background(palette.accentWash)
                        .padding(horizontal = JYSpace.s, vertical = JYSpace.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = JYIcons.Timer,
                        contentDescription = "Sleep timer",
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(JYSpace.xs))
                    Text(
                        text = "${sleepMinutes}m",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                }
            } else {
                IconButton(
                    onClick = onOptionsClick,
                    modifier = Modifier.testTag("now_playing_options")
                ) {
                    Icon(
                        imageVector = JYIcons.More,
                        contentDescription = "More options",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Artwork(
    song: Song,
    side: androidx.compose.ui.unit.Dp,
    progress: Float,
    ambient: Color,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: (Song) -> Unit
) {
    val palette = LocalJyPalette.current
    val haptic = LocalHapticFeedback.current
    var dragX by remember(song.id) { mutableFloatStateOf(0f) }
    val settle by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "artworkSwipe"
    )
    // A short, quiet push-in while the finger is down. It springs back on release.
    var artPressed by remember(song.id) { mutableStateOf(false) }
    val artScale by animateFloatAsState(
        targetValue = if (artPressed) 1.035f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "artPress"
    )

    Box(
        modifier = Modifier
            .size(side)
            .graphicsLayer {
                translationX = settle
                scaleX = artScale
                scaleY = artScale
            }
            .shadow(24.dp, RoundedCornerShape(JYRadius.art), spotColor = ambient)
            .clip(RoundedCornerShape(JYRadius.art))
            .background(palette.surfaceHighest)
            .pointerInput(song.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val threshold = 64.dp.toPx()
                        if (dragX < -threshold) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onNext()
                        } else if (dragX > threshold) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onPrevious()
                        }
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragX += amount
                    }
                )
            }
            .pointerInput(song.id) {
                detectTapGestures(
                    onPress = {
                        artPressed = true
                        tryAwaitRelease()
                        artPressed = false
                    },
                    onTap = { onTogglePlay() },
                    onDoubleTap = { onToggleLike(song) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val artBitmap = rememberArtBitmap(song.albumArtUri)
        when {
            artBitmap != null -> DriftingArtwork(
                image = artBitmap,
                progress = progress,
                contentDescription = song.title
            )

            !song.albumArtUri.isNullOrEmpty() -> AsyncImage(
                model = song.albumArtUri,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            else -> Icon(
                imageVector = JYIcons.MusicNote,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(side * 0.28f)
            )
        }
    }
}

@Composable
private fun TitleRow(
    song: Song,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    hapticTick: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    val palette = LocalJyPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // The title and artist slide in from the side when the track changes, so the
            // switch reads as a move rather than a jump. Short and shallow on purpose.
            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (slideInHorizontally(animationSpec = tween(durationMillis = 260)) { it / 7 } +
                        fadeIn(animationSpec = tween(durationMillis = 220)))
                        .togetherWith(
                            slideOutHorizontally(animationSpec = tween(durationMillis = 260)) { -it / 7 } +
                                fadeOut(animationSpec = tween(durationMillis = 150))
                        )
                },
                label = "titleSlide"
            ) { shown ->
                Column {
                    Text(
                        text = shown.title,
                        style = JYType.Display,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    // The artist name is a way in, not just a label: tapping it opens every
                    // track of that artist in the library.
                    Text(
                        text = shown.artist,
                        style = JYType.Artist,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable { onOpenArtist(shown.artist) }
                            .testTag("now_playing_artist")
                    )
                }
            }
        }

        val heartScale by animateFloatAsState(
            targetValue = if (song.isLiked) 1.12f else 1f,
            animationSpec = spring(dampingRatio = 0.4f, stiffness = 500f),
            label = "heartScale"
        )

        IconButton(
            onClick = {
                hapticTick()
                onToggleLike(song)
            },
            modifier = Modifier
                .size(JYSize.touch)
                .testTag("like_button")
        ) {
            Icon(
                imageVector = if (song.isLiked) JYIcons.HeartFilled else JYIcons.Heart,
                contentDescription = if (song.isLiked) "Remove from liked" else "Add to liked",
                tint = if (song.isLiked) palette.accent else palette.textPrimary,
                modifier = Modifier
                    .size(28.dp)
                    .scale(heartScale)
            )
        }

        IconButton(
            onClick = { onAddToPlaylist(song) },
            modifier = Modifier
                .size(JYSize.touch)
                .testTag("add_to_playlist_button")
        ) {
            Icon(
                imageVector = JYIcons.Plus,
                contentDescription = "Add to playlist",
                tint = palette.textSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit
) {
    val palette = LocalJyPalette.current
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(0f) }

    val total = durationMs.coerceAtLeast(0L)
    // A position past the duration (a bad header, a speed change) would otherwise push the fill
    // and the thumb to different places, so it is clamped once, here, for everything below.
    val safePosition = if (total > 0L) positionMs.coerceIn(0L, total) else positionMs.coerceAtLeast(0L)

    // The one value the whole bar reads: the green fill, the dot and both labels.
    val fraction = when {
        isDragging -> dragFraction
        total > 0L -> (safePosition.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }
    val shownPosition = if (isDragging) (dragFraction * total).toLong() else safePosition

    val thumbSize = 12.dp
    val thumbPx = with(density) { thumbSize.toPx() }

    fun fractionFor(x: Float): Float =
        if (barWidthPx > 0f) (x / barWidthPx).coerceIn(0f, 1f) else 0f

    // The bar is always left-to-right, whatever the app language: the fill grows from the
    // left, the thumb rides on its end, elapsed sits on the left and the remaining time on
    // the right. Without this the RTL layout anchors the fill on the right and pushes the
    // minus sign of the remaining time to the wrong side of the number.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat() }
                .pointerInput(total) {
                    if (total <= 0L) return@pointerInput
                    detectTapGestures { offset ->
                        onSeek((fractionFor(offset.x) * total).toLong())
                    }
                }
                .pointerInput(total) {
                    if (total <= 0L) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = fractionFor(offset.x)
                        },
                        onDragEnd = {
                            isDragging = false
                            onSeek((dragFraction * total).toLong())
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            dragFraction = fractionFor(dragFraction * barWidthPx + amount)
                        }
                    )
                }
                .testTag("seek_bar"),
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(JYSize.progressHeight)
            ) {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(color = palette.trackInactive, size = size, cornerRadius = radius)
                drawRoundRect(
                    color = palette.accent,
                    size = Size(size.width * fraction, size.height),
                    cornerRadius = radius
                )
            }
            // The dot is placed from the same fraction and the same width as the fill, so it always
            // sits on the end of the green line.
            Box(
                modifier = Modifier
                    .offset { IntOffset((barWidthPx * fraction - thumbPx / 2f).roundToInt(), 0) }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTime(shownPosition),
                style = JYType.RowMeta,
                color = palette.textSecondary
            )
            Text(
                text = "-" + formatTime((total - shownPosition).coerceAtLeast(0L)),
                style = JYType.RowMeta,
                color = palette.textSecondary
            )
        }
    }
    }
}

@Composable
private fun TransportRow(
    isPlaying: Boolean,
    isBuffering: Boolean,
    isShuffle: Boolean,
    repeatMode: RepeatMode,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    hapticTick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModeButton(
            icon = JYIcons.Shuffle,
            label = "Shuffle",
            active = isShuffle,
            onClick = {
                hapticTick()
                onToggleShuffle()
            },
            testTag = "shuffle_button"
        )

        StepButton(
            icon = JYIcons.Previous,
            label = "Previous track",
            onClick = {
                hapticTick()
                onPrevious()
            },
            testTag = "previous_button"
        )

        PlayPauseButton(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            onClick = onTogglePlay
        )

        StepButton(
            icon = JYIcons.Next,
            label = "Next track",
            onClick = {
                hapticTick()
                onNext()
            },
            testTag = "next_button"
        )

        ModeButton(
            icon = if (repeatMode == RepeatMode.ONE) JYIcons.RepeatOne else JYIcons.Repeat,
            label = "Repeat",
            active = repeatMode != RepeatMode.OFF,
            onClick = {
                hapticTick()
                onCycleRepeat()
            },
            testTag = "repeat_button"
        )
    }
}

@Composable
private fun ModeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalJyPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(JYSize.touch)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) palette.accent else palette.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) palette.accent else Color.Transparent)
        )
    }
}

@Composable
private fun StepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalJyPalette.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(JYSize.stepButton)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = palette.textPrimary,
            modifier = Modifier.size(JYSize.stepIcon)
        )
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalJyPalette.current
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "playButtonScale"
    )

    Box(
        modifier = Modifier
            .size(JYSize.playButton)
            .scale(scale)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                onClick()
            }
            .testTag("play_pause_button"),
        contentAlignment = Alignment.Center
    ) {
        if (isBuffering) {
            CircularProgressIndicator(
                color = palette.background,
                strokeWidth = 3.dp,
                modifier = Modifier.size(30.dp)
            )
        } else {
            Icon(
                imageVector = if (isPlaying) JYIcons.Pause else JYIcons.Play,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = palette.background,
                modifier = Modifier.size(JYSize.playIcon)
            )
        }
    }
}

@Composable
private fun QuickActionsRow(
    speed: Float,
    sleepMinutes: Int?,
    onOpenSpeed: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickAction(
            icon = JYIcons.Speed,
            label = if (speed == 1f) "Speed" else String.format("%.1fx", speed),
            highlighted = speed != 1f,
            onClick = onOpenSpeed,
            testTag = "speed_button"
        )
        QuickAction(
            icon = JYIcons.Timer,
            label = if (sleepMinutes != null) "${sleepMinutes}m" else "Timer",
            highlighted = sleepMinutes != null,
            onClick = onOpenSleepTimer,
            testTag = "sleep_timer_button"
        )
        QuickAction(
            icon = JYIcons.Queue,
            label = "Queue",
            highlighted = false,
            onClick = onOpenQueue,
            testTag = "queue_button"
        )
        QuickAction(
            icon = JYIcons.Lyrics,
            label = "Lyrics",
            highlighted = false,
            onClick = onOpenLyrics,
            testTag = "lyrics_button"
        )
        QuickAction(
            icon = JYIcons.Equalizer,
            label = "Equalizer",
            highlighted = false,
            onClick = onOpenEqualizer,
            testTag = "equalizer_button"
        )
    }
}

@Composable
private fun QuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalJyPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(width = 56.dp, height = 52.dp)
            .clip(RoundedCornerShape(JYRadius.card))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        // Icon only, Spotify-style; the label remains the accessibility description.
        // A changed speed still shows its value, because the number is the state.
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) palette.accent else palette.textSecondary,
            modifier = Modifier.size(24.dp)
        )
        if (highlighted && label.any { it.isDigit() }) {
            Text(
                text = label,
                style = JYType.Caption,
                color = palette.accent,
                maxLines = 1
            )
        }
    }
}

internal fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * The cover drifts a couple of dp sideways with the playback position, so the art moves
 * with the track. It is drawn 6% wider than the frame, which means no edge can ever be
 * exposed and there is nothing to step or notch: one bitmap, one draw call.
 */
@Composable
private fun DriftingArtwork(
    image: ImageBitmap,
    progress: Float,
    contentDescription: String?
) {
    val amplitude = with(androidx.compose.ui.platform.LocalDensity.current) { 2.dp.toPx() }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .semantics { this.contentDescription = contentDescription ?: "" }
    ) {
        val w = size.width.toInt()
        val h = size.height.toInt()
        if (w <= 0 || h <= 0) return@Canvas
        val bleed = (w * 0.06f).toInt()
        val dx = sin(progress * 2f * PI.toFloat()) * amplitude
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(-bleed + dx.toInt(), 0),
            dstSize = IntSize(w + bleed * 2, h)
        )
    }
}

/**
 * Decodes the cover once per uri at no more than 512px, off the main thread, so drawing
 * it is cheap and startup is not held up.
 */
@Composable
private fun rememberArtBitmap(uri: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri) {
        bitmap = if (uri.isNullOrEmpty()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    openArtStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    while (bounds.outWidth > 0 && bounds.outWidth / sample > 512) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    openArtStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                        ?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return bitmap
}

private fun openArtStream(context: Context, uri: String): InputStream? = runCatching {
    if (uri.startsWith("content://")) {
        context.contentResolver.openInputStream(Uri.parse(uri))
    } else {
        val path = Uri.parse(uri).path ?: uri
        FileInputStream(File(path))
    }
}.getOrNull()
