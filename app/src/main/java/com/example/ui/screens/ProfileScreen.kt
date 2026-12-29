package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ProfileAvatar
import com.example.ui.theme.JYColor

/**
 * The user's own profile: a photo and a name, both kept on the phone. Nothing here leaves the
 * device, and nothing here needs an account.
 */
@Composable
fun ProfileScreen(
    name: String,
    avatarPath: String?,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: (String) -> Unit,
    onClose: () -> Unit,
    hasGroqKey: Boolean = false,
    groqKeyMessage: String? = null,
    groqKeyTesting: Boolean = false,
    onSaveGroqKey: (String) -> Unit = {},
    onClearGroqKey: () -> Unit = {},
    onTestGroqKey: () -> Unit = {}
) {
    var editedName by remember(name) { mutableStateOf(name) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JYColor.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("profile_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = JYColor.TextPrimary)
            }
            Spacer(Modifier.width(8.dp))
            Text("Profile", color = JYColor.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            ProfileAvatar(path = avatarPath, size = 112.dp, onClick = onPickPhoto)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPickPhoto) {
                    Text(
                        text = if (avatarPath == null) "Add photo" else "Change photo",
                        color = JYColor.Accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                if (avatarPath != null) {
                    TextButton(onClick = onRemovePhoto) {
                        Text("Remove photo", color = JYColor.TextSecondary, fontSize = 14.sp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "Your name",
                color = JYColor.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = editedName,
                onValueChange = { editedName = it },
                singleLine = true,
                placeholder = { Text("Name on the home screen", color = JYColor.TextTertiary) },
                modifier = Modifier.fillMaxWidth().testTag("profile_name_field"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = JYColor.Accent,
                    unfocusedBorderColor = JYColor.Hairline,
                    focusedContainerColor = JYColor.SurfaceHigh,
                    unfocusedContainerColor = JYColor.SurfaceHigh,
                    cursorColor = JYColor.Accent
                )
            )

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    onSave(editedName.trim())
                    onClose()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = JYColor.Accent,
                    contentColor = JYColor.OnAccent
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("profile_save")
            ) {
                Text("Save", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Spacer(Modifier.height(28.dp))
            GroqKeySection(
                hasKey = hasGroqKey,
                message = groqKeyMessage,
                testing = groqKeyTesting,
                onSave = onSaveGroqKey,
                onClear = onClearGroqKey,
                onTest = onTestGroqKey
            )
        }
    }
}

/**
 * The user's own Groq key for lyric translation. The field is masked, the saved key
 * is never shown back, and the only words here are the ones needed to act.
 */
@Composable
private fun GroqKeySection(
    hasKey: Boolean,
    message: String?,
    testing: Boolean,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onTest: () -> Unit
) {
    var editedKey by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Groq API key",
            color = JYColor.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = editedKey,
            onValueChange = { editedKey = it },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            placeholder = {
                Text(
                    if (hasKey) "••••••••" else "gsk_…",
                    color = JYColor.TextTertiary
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("groq_key_field"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = JYColor.Accent,
                unfocusedBorderColor = JYColor.Hairline,
                focusedContainerColor = JYColor.SurfaceHigh,
                unfocusedContainerColor = JYColor.SurfaceHigh,
                cursorColor = JYColor.Accent
            )
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    onSave(editedKey.trim())
                    editedKey = ""
                },
                enabled = editedKey.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JYColor.Accent,
                    contentColor = JYColor.OnAccent
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.height(44.dp).testTag("groq_key_save")
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = onTest,
                enabled = hasKey && !testing,
                modifier = Modifier.height(44.dp).testTag("groq_key_test")
            ) {
                Text(
                    if (testing) "بيختبر…" else "اختبار",
                    color = JYColor.Accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            if (hasKey) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.height(44.dp).testTag("groq_key_clear")
                ) {
                    Text("مسح", color = JYColor.TextSecondary, fontSize = 14.sp)
                }
            }
        }
        if (message != null) {
            Spacer(Modifier.height(4.dp))
            Text(text = message, color = JYColor.TextSecondary, fontSize = 12.sp)
        }
    }
}
