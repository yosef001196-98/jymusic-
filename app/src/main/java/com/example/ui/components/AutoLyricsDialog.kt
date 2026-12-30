package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LyricLine
import com.example.data.lyrics.LyricsStatus
import com.example.data.model.Song
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.SurfaceDark3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.AutoLyricsUiState
import com.example.ui.viewmodel.AutoLyricsViewModel

/**
 * Automatic lyrics for one song: found lyrics (timed when the source has them),
 * an honest "nothing found" state, and an optional Egyptian-Arabic translation.
 *
 * Self-contained on purpose: it is its own screen and only needs the song plus a way
 * to save lyrics the user types, so it does not depend on the player UI layout.
 *
 * @param positionMs current playback position when this song is the one playing;
 *   null when it is not, in which case nothing is highlighted.
 * @param onSaveManualLyrics stores text the user typed in the existing manual editor.
 */
@Composable
fun AutoLyricsDialog(
    song: Song,
    manualLyrics: String?,
    positionMs: Long?,
    onDismiss: () -> Unit,
    onSaveManualLyrics: (String) -> Unit,
    onSeek: ((Long) -> Unit)? = null,
    fontScale: Float = 1f,
    onFontScaleChange: (Float) -> Unit = {},
    offsetMs: Int = 0,
    onOffsetChange: (Int) -> Unit = {},
    isPlaying: Boolean = false,
    durationMs: Long = 0L,
    onTogglePlayPause: (() -> Unit)? = null
) {
    val viewModel: AutoLyricsViewModel = viewModel(
        key = "auto-lyrics-${song.id}",
        factory = AutoLyricsViewModel.factory(song, manualLyrics)
    )
    val state by viewModel.state.collectAsState()
    var showEditor by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        LyricsScreen(
            song = song,
            state = state,
            positionMs = positionMs,
            onDismiss = onDismiss,
            onTranslate = viewModel::toggleTranslation,
            onEdit = { showEditor = true },
            onRetry = { viewModel.refresh(force = true) },
            onSearchAgain = viewModel::searchAgain,
            onSearchTitle = viewModel::updateSearchTitle,
            onSearchArtist = viewModel::updateSearchArtist,
            onSeek = onSeek,
            fontScale = fontScale,
            onFontScaleChange = onFontScaleChange,
            offsetMs = offsetMs,
            onOffsetChange = onOffsetChange,
            isPlaying = isPlaying,
            durationMs = durationMs,
            onTogglePlayPause = onTogglePlayPause
        )
    }

    if (showEditor) {
        // The app's existing manual editor, unchanged: what the user types there is
        // stored as their own lyrics and is never replaced by an automatic lookup.
        LyricsDialog(
            songTitle = song.title,
            initialLyrics = state.manualLyrics ?: state.auto?.plainLyrics,
            onDismiss = { showEditor = false },
            onSave = { text ->
                onSaveManualLyrics(text)
                viewModel.onManualLyricsSaved(text)
            }
        )
    }
}

/**
 * The lyrics screen itself, without the dialog window around it, so it can also be rendered
 * on its own (the screenshot test does exactly that).
 */
@Composable
internal fun LyricsScreen(
    song: Song,
    state: AutoLyricsUiState,
    positionMs: Long?,
    onDismiss: () -> Unit,
    onTranslate: () -> Unit,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onSearchAgain: () -> Unit,
    onSearchTitle: (String) -> Unit,
    onSearchArtist: (String) -> Unit,
    onSeek: ((Long) -> Unit)?,
    fontScale: Float = 1f,
    onFontScaleChange: (Float) -> Unit = {},
    offsetMs: Int = 0,
    onOffsetChange: (Int) -> Unit = {},
    isPlaying: Boolean = false,
    durationMs: Long = 0L,
    onTogglePlayPause: (() -> Unit)? = null
) {
    // Full screen: tapping the lyrics fills the whole screen with the words,
    // no card in the middle. The X in the header (and system back) closes it.
    Surface(
        color = SurfaceDark2,
        modifier = Modifier
            .fillMaxSize()
            .testTag("auto_lyrics_dialog")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp)) {
            MiniPlayerHeader(
                song = song,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = if (durationMs > 0) durationMs else song.durationMs,
                onTogglePlayPause = onTogglePlayPause,
                onDismiss = onDismiss
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.hasManual -> ManualBody(
                        text = state.manualLyrics.orEmpty(),
                        translation = state.translation,
                        showTranslation = state.showTranslation
                    )
                    state.loading -> LoadingBody()
                    else -> AutoBody(
                        state = state,
                        positionMs = positionMs,
                        onSeek = onSeek,
                        onSearch = onSearchAgain,
                        onTitle = onSearchTitle,
                        onArtist = onSearchArtist,
                        onEdit = onEdit,
                        fontScale = fontScale,
                        offsetMs = offsetMs
                    )
                }
            }

            state.message?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = ErrorRed,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            state.translationMessage?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

        }
        // Floating pill at the bottom right, within thumb reach: translation only.
        val hasText = state.hasManual || state.auto?.displayLines?.isNotEmpty() == true
        if (hasText) {
            Surface(
                color = Color(0xFF333333),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, SurfaceBorder),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 22.dp)
            ) {
                IconButton(
                    onClick = onTranslate,
                    enabled = !state.translating,
                    modifier = Modifier.size(52.dp).testTag("lyrics_translate_pill")
                ) {
                    if (state.translating) {
                        CircularProgressIndicator(color = TextPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(
                            Icons.Default.Translate,
                            contentDescription = if (state.showTranslation) "اقفل الترجمة" else "ترجم",
                            tint = if (state.showTranslation) BrandGreen else TextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun MiniPlayerHeader(
    song: Song,
    isPlaying: Boolean,
    positionMs: Long?,
    durationMs: Long,
    onTogglePlayPause: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceDark3),
                contentAlignment = Alignment.Center
            ) {
                if (!song.albumArtUri.isNullOrEmpty()) {
                    AsyncImage(
                        model = song.albumArtUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(26.dp))
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = song.artist,
                    color = TextSecondary,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(8.dp))
                // Thin progress line under the names, like a mini player.
                val fraction = if (positionMs != null && durationMs > 0) {
                    (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x33FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(BrandGreen)
                    )
                }
            }
            if (onTogglePlayPause != null) {
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(52.dp)) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                        tint = TextPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
        // Small chevron to close, centred under the mini player.
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "اقفل", tint = TextTertiary, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun LoadingBody() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = BrandGreen, modifier = Modifier.size(28.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("بندوّر على الكلمات…", color = TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun ManualBody(
    text: String,
    translation: List<String>?,
    showTranslation: Boolean
) {
    val lines = remember(text) {
        LrcParser.parsePlain(text).map { LyricLine(LyricLine.UNTIMED, it.text) }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        LyricsList(
            lines = lines,
            translation = translation,
            showTranslation = showTranslation,
            activeIndex = -1,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AutoBody(
    state: AutoLyricsUiState,
    positionMs: Long?,
    onSeek: ((Long) -> Unit)?,
    onSearch: () -> Unit,
    onTitle: (String) -> Unit,
    onArtist: (String) -> Unit,
    onEdit: () -> Unit,
    fontScale: Float = 1f,
    offsetMs: Int = 0
) {
    val auto = state.auto

    if (auto == null) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("لسه مجبتناش كلمات", color = TextSecondary, fontSize = 13.sp)
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        when (auto.status) {
            LyricsStatus.FOUND -> {
                val lines = remember(auto) {
                    if (auto.lines.isNotEmpty()) auto.lines
                    else LrcParser.parsePlain(auto.plainLyrics)
                }
                val activeIndex = remember(positionMs, lines, offsetMs) {
                    if (positionMs != null && auto.isTimed) {
                        // The offset only moves the words, never the music.
                        LrcParser.activeIndex(lines, positionMs + offsetMs)
                    } else {
                        -1
                    }
                }
                SourceRow(
                    source = auto.source,
                    trackName = auto.trackName,
                    artistName = auto.artistName,
                    durationDiffSec = auto.durationDiffSec,
                    fromCache = auto.fromCache
                )
                Spacer(modifier = Modifier.height(6.dp))
                LyricsList(
                    lines = lines,
                    translation = state.translation,
                    showTranslation = state.showTranslation,
                    activeIndex = activeIndex,
                    onSeek = onSeek,
                    fontScale = fontScale,
                    modifier = Modifier.weight(1f)
                )
                if (state.showSearch) {
                    // "Wrong song?" was tapped: keep the lyrics on screen and offer the
                    // manual search underneath. The panel is capped and scrolls inside itself,
                    // so the words keep their room even on a short screen or a large font.
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        SearchFields(state, onSearch, onTitle, onArtist, onEdit)
                    }
                }
            }

            LyricsStatus.INSTRUMENTAL -> CenteredNote(
                title = "الأغنية دي من غير كلام",
                body = "المصدر بيقول إنها موسيقى. مفيش كلمات تتحط."
            )

            LyricsStatus.NOT_FOUND -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                CenteredNote(
                    title = "ملقيتش كلمات للأغنية دي",
                    body = "دورت على «${auto.trackName.ifBlank { "؟" }}» ومفيش نتيجة مطابقة. " +
                        "أحسن من إني أوريك كلمات غلط: جرّب تعدّل الاسم أو اسم المطرب تحت، " +
                        "أو اكتب الكلمات بإيدك."
                )
                Spacer(modifier = Modifier.height(12.dp))
                SearchFields(state, onSearch, onTitle, onArtist, onEdit)
            }

            LyricsStatus.ERROR -> Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                CenteredNote(
                    title = "معرفتش أجيب الكلمات",
                    body = auto.message ?: "حصلت مشكلة في النت. جرّب تاني."
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = onSearch) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = BrandGreen)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("جرّب تاني", color = BrandGreen)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchFields(
    state: AutoLyricsUiState,
    onSearch: () -> Unit,
    onTitle: (String) -> Unit,
    onArtist: (String) -> Unit,
    onEdit: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = state.searchTitle,
            onValueChange = onTitle,
            singleLine = true,
            label = { Text("اسم الأغنية", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = state.searchArtist,
            onValueChange = onArtist,
            singleLine = true,
            label = { Text("اسم المطرب", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors()
        )
        Spacer(modifier = Modifier.height(2.dp))
        // The full-width green button that used to sit here repeated the same action as
        // "wrong song?" with the same words, so searching is a compact action now, and the
        // manual editor lives beside it where it belongs.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onSearch) {
                Icon(Icons.Default.Search, contentDescription = null, tint = BrandGreen, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("دوّر بالاسم ده", color = BrandGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("عدّل بإيدك", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SourceRow(
    source: String,
    trackName: String,
    artistName: String,
    durationDiffSec: Int,
    fromCache: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (durationDiffSec > 2) {
            Text(
                text = "المدة مختلفة $durationDiffSec ثانية — نفس الأغنية؟",
                color = Color(0xFFFFB74D),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun LyricsList(
    lines: List<LyricLine>,
    translation: List<String>?,
    showTranslation: Boolean,
    activeIndex: Int,
    modifier: Modifier = Modifier.fillMaxSize(),
    onSeek: ((Long) -> Unit)? = null,
    fontScale: Float = 1f
) {
    if (lines.isEmpty()) {
        CenteredNote("مفيش كلام أعرضه", "المصدر رجّع نتيجة فاضية.")
        return
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (activeIndex < 0) return@LaunchedEffect
        // Only scroll when the current line has left the comfortable band, so the list glides
        // instead of re-centering on every line and jumping under the reader.
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) {
            listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
            return@LaunchedEffect
        }
        val first = visible.first().index
        val last = visible.last().index
        if (activeIndex <= first || activeIndex >= last) {
            listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.testTag("auto_lyrics_list")
    ) {
        itemsIndexed(lines) { index, line ->
            val isActive = index == activeIndex
            // Animated so the highlight travels between lines instead of snapping.
            val emphasis by animateFloatAsState(
                targetValue = if (isActive) 1f else 0f,
                animationSpec = tween(durationMillis = 220),
                label = "line_emphasis"
            )
            val lineColor by animateColorAsState(
                targetValue = when {
                    isActive -> Color.White
                    activeIndex >= 0 -> Color(0xFFBDBDBD)
                    else -> Color(0xFFD6D6D6)
                },
                animationSpec = tween(durationMillis = 220),
                label = "line_color"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        // Only lines that carry a real timestamp can be tapped to seek.
                        if (onSeek != null && line.isTimed) Modifier.clickable { onSeek(line.startMs) }
                        else Modifier
                    )
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    text = line.text,
                    color = lineColor,
                    fontSize = ((22f + 2f * emphasis) * fontScale).sp,
                    lineHeight = ((30f + 4f * emphasis) * fontScale).sp,
                    fontWeight = if (emphasis > 0.5f) FontWeight.Bold else FontWeight.Normal
                )
                if (showTranslation) {
                    val translated = translation?.getOrNull(index)
                    if (!translated.isNullOrBlank()) {
                        Text(
                            text = translated,
                            color = TextSecondary,
                            fontSize = (15f * fontScale).sp,
                            lineHeight = (21f * fontScale).sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(96.dp)) }
    }
}

@Composable
private fun CenteredNote(title: String, body: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            color = TextSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = BrandGreen,
    unfocusedBorderColor = SurfaceBorder,
    focusedContainerColor = SurfaceDark3,
    unfocusedContainerColor = SurfaceDark3,
    focusedLabelColor = TextSecondary,
    unfocusedLabelColor = TextTertiary
)
