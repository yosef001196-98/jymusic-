package com.example.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Hands a downloaded APK to Android's own package installer.
 *
 * There is no silent install here: Android does not allow an app to install a package on its own,
 * and it should not. The user sees the system installer and taps Install themselves.
 */
object ApkInstaller {

    const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    /** True when the installer was opened. False when this phone has nothing to open it with. */
    fun open(context: Context, apk: File): Boolean {
        if (!apk.isFile) return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: IllegalArgumentException) {
            // FileProvider refused the path: it is outside the folders it shares.
            false
        }
    }
}
