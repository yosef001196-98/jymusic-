package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Song
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Shows the song that is playing and the songs after it. Upcoming songs can be moved up or
 * down and removed. Indexes passed to the callbacks are positions in the full queue.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<Song>,
    currentIndex: Int,
    queueItemIds: List<Long> = emptyList(),
    onDismiss: () -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onRemove: (index: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark2
    ) {
        QueueSheetContent(queue, currentIndex, queueItemIds, onMove, onRemove)
    }
}

/** The queue list itself, split out so screenshot tests can render it without the sheet window. */
@Composable
fun QueueSheetContent(
    queue: List<Song>,
    currentIndex: Int,
    queueItemIds: List<Long> = emptyList(),
    onMove: (from: Int, to: Int) -> Unit,
    onRemove: (index: Int) -> Unit
) {
    val current = queue.getOrNull(currentIndex)
    val firstUpcoming = currentIndex + 1
    Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .testTag("queue_sheet")
        ) {
            Text(
                text = "Now",
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            if (current != null) {
                Text(
                    text = current.title,
                    color = BrandGreen,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = current.artist,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }
            Text(
                text = "Next up",
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            if (firstUpcoming >= queue.size) {
                Text(
                    text = "—",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                    itemsIndexed(
                        items = queue.subList(firstUpcoming, queue.size),
                        key = { offset, song -> "${song.id}#${offset}" }
                    ) { offset, song ->
                        val index = firstUpcoming + offset
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                                Text(
                                    text = song.title,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onMove(index, index - 1) },
                                enabled = index > firstUpcoming,
                                modifier = Modifier.size(48.dp).testTag("queue_up_$index")
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", tint = TextSecondary, modifier = Modifier.size(24.dp))
                            }
                            IconButton(
                                onClick = { onMove(index, index + 1) },
                                enabled = index < queue.size - 1,
                                modifier = Modifier.size(48.dp).testTag("queue_down_$index")
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", tint = TextSecondary, modifier = Modifier.size(24.dp))
                            }
                            IconButton(
                                onClick = { onRemove(index) },
                                modifier = Modifier.size(48.dp).testTag("queue_remove_$index")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove from queue", tint = TextSecondary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        }
}
