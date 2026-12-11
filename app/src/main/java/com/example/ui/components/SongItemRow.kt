package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Song
import com.example.ui.theme.LocalJyPalette
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.SurfaceDark3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongItemRow(
    song: Song,
    isPlaying: Boolean,
    isCurrent: Boolean,
    isSelecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    onLikeClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalJyPalette.current
    val haptic = LocalHapticFeedback.current

    val backgroundColor by animateColorAsState(
        targetValue = when {
            isSelected -> palette.accent.copy(alpha = 0.15f)
            isCurrent -> palette.surface
            else -> Color.Transparent
        },
        label = "bgColor"
    )

    val borderColor = if (isSelected) palette.accent else Color.Transparent

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("song_item_${song.id}")
    ) {
        if (isSelecting) {
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) palette.accent else palette.textSecondary,
                modifier = Modifier.padding(end = 12.dp).size(26.dp)
            )
        }

        // Thumbnail Art. A track with no cover of its own gets a tint of its own instead of a
        // flat grey square, so a list of them still reads as a row of different songs.
        val thumbTint = remember(song.id) { placeholderTint(song.id) }
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(thumbTint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            if (!song.albumArtUri.isNullOrEmpty()) {
                AsyncImage(
                    model = song.albumArtUri,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = thumbTint.copy(alpha = 0.85f),
                    modifier = Modifier.size(24.dp)
                )
            }

        }

        Spacer(modifier = Modifier.width(12.dp))

        // Title & Artist
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The row has no heart button any more, so the liked state is marked here.
                if (song.isLiked) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Liked",
                        tint = palette.accent,
                        modifier = Modifier.padding(end = 6.dp).size(13.dp)
                    )
                }
                Text(
                    text = song.title,
                    color = if (isCurrent) palette.accent else palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (song.artist.isBlank() || song.artist.startsWith("Unknown", ignoreCase = true) || song.artist == "<unknown>")
                    song.folderName else song.artist,
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A steady colour per track, worked out from its own id so it never changes between runs. */
private fun placeholderTint(seed: String): androidx.compose.ui.graphics.Color {
    val hash = seed.fold(17) { acc, c -> acc * 31 + c.code }
    val hue = (((hash % 360) + 360) % 360) / 360f
    // Straight hue to rgb, no colour-space helpers: one value in, one stable colour out.
    val h = hue * 6f
    val sector = h.toInt()
    val f = h - sector
    val q = 1f - f
    val (r, g, b) = when (sector % 6) {
        0 -> Triple(1f, f, 0f)
        1 -> Triple(q, 1f, 0f)
        2 -> Triple(0f, 1f, f)
        3 -> Triple(0f, q, 1f)
        4 -> Triple(f, 0f, 1f)
        else -> Triple(1f, 0f, q)
    }
    return androidx.compose.ui.graphics.Color(
        red = 0.25f + r * 0.55f,
        green = 0.25f + g * 0.55f,
        blue = 0.25f + b * 0.55f
    )
}
