package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import com.example.data.model.Song
import java.io.File

/**
 * Makes one of his own tracks the phone's ringtone.
 *
 * Android only lets an app change that setting after the user grants "modify system settings",
 * so the caller asks for it first (see [canWrite] and [permissionIntent]) and this runs after.
 * Every failure comes back as a sentence the screen can show, never as a silent no-op.
 */
object RingtoneSetter {

    private const val TAG = "RingtoneSetter"

    fun canWrite(context: Context): Boolean = Settings.System.canWrite(context)

    /** The one system screen that grants the permission this needs. */
    fun permissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Sets [song] as the ringtone. Returns null when it worked, or a short message saying why not.
     */
    fun setAsRingtone(context: Context, song: Song): String? {
        if (!canWrite(context)) {
            return "محتاج إذن «تعديل إعدادات النظام» الأول"
        }
        return try {
            val uri = playableUri(context, song)
                ?: return "مش لاقي ملف الأغنية"
            RingtoneManager.setActualDefaultRingtoneUri(
                context,
                RingtoneManager.TYPE_RINGTONE,
                uri
            )
            null
        } catch (e: Exception) {
            Log.w(TAG, "Could not set ringtone", e)
            "مش قادر أظبط النغمة: ${e.javaClass.simpleName}"
        }
    }

    /**
     * The system ringtone player reads the file as the system, so a private file:// path is no
     * use. A MediaStore audio uri already works; anything else is copied into the phone's
     * Ringtones folder and handed back as a MediaStore uri.
     */
    private fun playableUri(context: Context, song: Song): Uri? {
        val source = Uri.parse(song.uriString)
        if (source.scheme == "content") return source

        val file = File(source.path ?: return null)
        if (!file.exists()) return null

        return try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "${song.title}.${file.extension.ifBlank { "mp3" }}")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/*")
                put(MediaStore.Audio.Media.IS_RINGTONE, true)
                put(MediaStore.Audio.Media.IS_MUSIC, false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Audio.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_RINGTONES
                    )
                }
            }
            val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val target = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(target)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            target
        } catch (e: Exception) {
            Log.w(TAG, "Could not copy the track into Ringtones", e)
            null
        }
    }
}
