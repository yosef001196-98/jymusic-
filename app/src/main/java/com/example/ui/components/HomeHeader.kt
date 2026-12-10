package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JYColor

/**
 * The home screen's top row: the profile avatar and the greeting on the left, the scan, search and
 * equalizer buttons on the right. Once the user sets a name it sits under the greeting, so the
 * header reads as theirs without adding a second bar.
 */
@Composable
fun HomeHeader(
    greeting: String,
    name: String,
    avatarPath: String?,
    isScanning: Boolean,
    isSearchVisible: Boolean,
    onAvatarClick: () -> Unit,
    onScanClick: () -> Unit,
    onSearchClick: () -> Unit,
    onEqualizerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            ProfileAvatar(path = avatarPath, size = 38.dp, onClick = onAvatarClick)
            Spacer(Modifier.width(10.dp))
            if (name.isBlank()) {
                Text(
                    text = greeting,
                    color = JYColor.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("home_greeting")
                )
            } else {
                Column {
                    Text(
                        text = greeting,
                        color = JYColor.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = name,
                        color = JYColor.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_profile_name")
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onScanClick, modifier = Modifier.size(40.dp).testTag("top_scan_btn")) {
                if (isScanning) {
                    CircularProgressIndicator(
                        color = JYColor.Accent,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = "Scan Media",
                        tint = JYColor.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            IconButton(onClick = onSearchClick, modifier = Modifier.size(40.dp).testTag("top_search_btn")) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = if (isSearchVisible) JYColor.Accent else JYColor.TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(onClick = onEqualizerClick, modifier = Modifier.size(40.dp).testTag("top_equalizer_btn")) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = "Equalizer",
                    tint = JYColor.Accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
