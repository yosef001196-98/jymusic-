package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JYColor

/**
 * The profile photo, decoded once per path. The file is a small square the app wrote itself, so
 * reading it on the spot is cheaper than starting an image loader for one avatar.
 */
@Composable
fun rememberAvatarBitmap(path: String?): ImageBitmap? = remember(path) {
    if (path.isNullOrBlank()) {
        null
    } else {
        runCatching {
            val file = java.io.File(path)
            if (file.exists()) {
                android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap()
            } else {
                null
            }
        }.getOrNull()
    }
}

/**
 * A round avatar: the user's photo when there is one, a person glyph until then.
 * Tapping it opens the profile.
 */
@Composable
fun ProfileAvatar(
    path: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val bitmap = rememberAvatarBitmap(path)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(JYColor.SurfaceHighest)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("profile_avatar"),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = "Profile",
                tint = JYColor.TextSecondary,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}
