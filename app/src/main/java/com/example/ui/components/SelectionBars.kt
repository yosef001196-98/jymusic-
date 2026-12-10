package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/** Top bar of multi-select mode: back arrow, "N Selected" and a Select all toggle. */
@Composable
fun SelectionTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onSelectAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PitchBlack)
            .statusBarsPadding()
            .testTag("selection_top_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp)
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Exit selection", tint = TextPrimary)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$selectedCount Selected",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectAll() }
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = if (allSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = BrandGreen,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(14.dp))
            Text("Select all", color = BrandGreen, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

/** Bottom action bar of multi-select mode. */
@Composable
fun SelectionActionBar(
    onLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddTo: () -> Unit,
    onEdit: () -> Unit,
    onCover: () -> Unit,
    onShare: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(SurfaceDark2)
            .padding(top = 12.dp, bottom = 10.dp)
            .testTag("selection_bar")
    ) {
        BarAction(Icons.Default.Favorite, "Like", onLike)
        BarAction(Icons.Default.PlaylistPlay, "Next", onPlayNext)
        BarAction(Icons.Default.PlaylistAdd, "Add", onAddTo)
        BarAction(Icons.Default.Edit, "Edit", onEdit)
        BarAction(Icons.Default.Image, "Cover", onCover)
        BarAction(Icons.Default.Share, "Share", onShare)
        BarAction(Icons.Default.VisibilityOff, "Hide", onHide)
        BarAction(Icons.Default.Delete, "Delete", onDelete, tint = Color(0xFFFF6B6B))
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = BrandGreen) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = TextSecondary, fontSize = 10.sp, maxLines = 1)
    }
}
