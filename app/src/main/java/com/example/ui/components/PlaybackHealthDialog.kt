package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Why playback can stop on its own, and the one switch that fixes it. Kept inside the app so the
 * user is not sent hunting through settings by hand.
 */
@Composable
fun PlaybackHealthDialog(
    batteryExempt: Boolean,
    notificationsAllowed: Boolean,
    oemName: String?,
    stopCount: Int,
    onRequestExemption: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfaceDark2,
            border = androidx.compose.foundation.BorderStroke(1.dp, SurfaceBorder),
            modifier = Modifier.fillMaxWidth().testTag("playback_health_dialog")
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = "Background playback",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "If a song stops by itself while the phone is in your hand, the system " +
                        "ended the player in the background.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(16.dp))
                HealthRow(
                    label = "Background play allowed",
                    value = if (batteryExempt) "Yes" else "No",
                    good = batteryExempt
                )
                HealthRow(
                    label = "Playback notification",
                    value = if (notificationsAllowed) "Shown" else "Blocked",
                    good = notificationsAllowed
                )
                if (stopCount > 0) {
                    HealthRow(
                        label = "Stopped on its own",
                        value = "$stopCount time${if (stopCount == 1) "" else "s"}",
                        good = false
                    )
                }
                if (oemName != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "$oemName's battery manager is known to close background audio. " +
                            "The setting below is what stops it.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(18.dp))
                if (!batteryExempt) {
                    Button(
                        onClick = onRequestExemption,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandGreen,
                            contentColor = PitchBlack
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().testTag("allow_background_playback")
                    ) {
                        Text("Allow background playback", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                } else {
                    Text(
                        text = "Already allowed. Nothing to change here.",
                        color = BrandGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Close", color = TextSecondary, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun HealthRow(label: String, value: String, good: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = if (good) BrandGreen else TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
