package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.update.ReleaseBuild
import com.example.data.update.UpdatePhase
import com.example.data.update.UpdateUiState
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.SurfaceDark3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

/**
 * The update card, in the same shape as the app's other dialogs: dark surface, one green button,
 * the accent only where it means "act here".
 *
 * It shows one of six states and never a spinner without a way out: checking and downloading can
 * be cancelled, every failure has a retry, and a finished download offers Install again.
 */
@Composable
fun UpdateSheet(
    state: UpdateUiState,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenPermission: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfaceDark2,
            border = androidx.compose.foundation.BorderStroke(1.dp, SurfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("update_dialog")
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = BrandGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleFor(state),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = subtitleFor(state),
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                when (state.phase) {
                    UpdatePhase.CHECKING -> CheckingRow()

                    UpdatePhase.AVAILABLE -> {
                        state.build?.let { build -> NotesBlock(build) }
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryButton(
                            label = "Download update",
                            tag = "update_download_btn",
                            onClick = onDownload
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Android will ask you to confirm the install. Nothing installs on its own.",
                            color = TextTertiary,
                            fontSize = 11.sp
                        )
                        SecondaryButton(label = "Not now", tag = "update_later_btn", onClick = onDismiss)
                    }

                    UpdatePhase.DOWNLOADING -> {
                        DownloadProgress(state)
                        Spacer(modifier = Modifier.height(12.dp))
                        SecondaryButton(
                            label = "Cancel download",
                            tag = "update_cancel_btn",
                            onClick = onCancelDownload
                        )
                    }

                    UpdatePhase.READY -> {
                        Text(
                            text = "Downloaded. The system installer opens next, and the install is yours to confirm.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        state.message?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = it, color = TextSecondary, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryButton(label = "Install", tag = "update_install_btn", onClick = onInstall)
                        SecondaryButton(label = "Close", tag = "update_close_btn", onClick = onDismiss)
                    }

                    UpdatePhase.NEEDS_PERMISSION -> {
                        Text(
                            text = state.message
                                ?: "Android needs your permission before JY Music can install the update.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryButton(
                            label = "Open settings",
                            tag = "update_permission_btn",
                            onClick = onOpenPermission
                        )
                        SecondaryButton(
                            label = "I allowed it - install now",
                            tag = "update_install_btn",
                            onClick = onInstall
                        )
                        SecondaryButton(label = "Close", tag = "update_close_btn", onClick = onDismiss)
                    }

                    UpdatePhase.INCOMPATIBLE -> {
                        Text(
                            text = state.message
                                ?: "Android won't install this build over the copy on this phone.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        SecondaryButton(label = "Close", tag = "update_close_btn", onClick = onDismiss)
                    }

                    UpdatePhase.UP_TO_DATE -> {
                        Text(
                            text = "JY Music is up to date.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        SecondaryButton(label = "Close", tag = "update_close_btn", onClick = onDismiss)
                    }

                    UpdatePhase.ERROR -> {
                        Text(
                            text = state.message ?: "The update check didn't work. Try again.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryButton(label = "Try again", tag = "update_retry_btn", onClick = onRetry)
                        SecondaryButton(label = "Close", tag = "update_close_btn", onClick = onDismiss)
                    }

                    UpdatePhase.IDLE -> {
                        PrimaryButton(label = "Check for updates", tag = "update_check_btn", onClick = onRetry)
                        SecondaryButton(label = "Close", tag = "update_close_btn", onClick = onDismiss)
                    }
                }
            }
        }
    }
}

private fun titleFor(state: UpdateUiState): String = when (state.phase) {
    UpdatePhase.CHECKING -> "Checking for updates"
    UpdatePhase.AVAILABLE -> "Update available"
    UpdatePhase.DOWNLOADING -> "Downloading update"
    UpdatePhase.READY -> "Ready to install"
    UpdatePhase.NEEDS_PERMISSION -> "One more step"
    UpdatePhase.INCOMPATIBLE -> "Can't install over this copy"
    UpdatePhase.UP_TO_DATE -> "Up to date"
    UpdatePhase.ERROR -> "Update check failed"
    UpdatePhase.IDLE -> "Updates"
}

private fun subtitleFor(state: UpdateUiState): String {
    val build = state.build
    return when {
        build != null && state.phase != UpdatePhase.UP_TO_DATE ->
            "JY Music ${build.versionName}" +
                (if (build.versionCode > 0) " (build ${build.versionCode})" else "") +
                " - you have ${state.currentVersionName}"
        else -> "You have JY Music ${state.currentVersionName} (build ${state.currentVersionCode})"
    }
}

@Composable
private fun CheckingRow() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            color = BrandGreen,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = "Looking at GitHub for a newer build...", color = TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun NotesBlock(build: ReleaseBuild) {
    val notes = build.notes
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 170.dp)
            .verticalScroll(rememberScrollState())
            .background(SurfaceDark3, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(
            text = if (notes.isBlank()) "A newer build is published." else notes,
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        if (build.sizeBytes > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatBytes(build.sizeBytes),
                color = TextTertiary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun DownloadProgress(state: UpdateUiState) {
    val progress = state.progress
    Column(modifier = Modifier.fillMaxWidth()) {
        if (progress == null) {
            LinearProgressIndicator(
                color = BrandGreen,
                trackColor = SurfaceDark3,
                modifier = Modifier.fillMaxWidth().height(4.dp).testTag("update_progress_indeterminate")
            )
        } else {
            LinearProgressIndicator(
                progress = { progress },
                color = BrandGreen,
                trackColor = SurfaceDark3,
                modifier = Modifier.fillMaxWidth().height(4.dp).testTag("update_progress")
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (state.totalBytes > 0) {
                "${formatBytes(state.downloadedBytes)} of ${formatBytes(state.totalBytes)}"
            } else {
                formatBytes(state.downloadedBytes)
            },
            color = TextSecondary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun PrimaryButton(label: String, tag: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = PitchBlack),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().height(44.dp).testTag(tag)
    ) {
        Text(text = label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun SecondaryButton(label: String, tag: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(40.dp).testTag(tag)
    ) {
        Text(text = label, color = TextSecondary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
    }
}

/** Sizes as a person reads them: 26.9 MB, 812 KB. */
internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.0f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.1f GB".format(mb / 1024.0)
}
