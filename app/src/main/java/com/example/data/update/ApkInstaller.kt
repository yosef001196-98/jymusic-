package com.example.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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

    /** Why a downloaded file cannot be installed on this phone. */
    enum class Problem {
        /** The file is not a readable package at all. */
        NOT_AN_APK,

        /** A package for a different app. */
        WRONG_APP,

        /** The same version or an older one: installing it would be a downgrade. */
        NOT_NEWER,

        /** Signed with a different key than the app on the phone, so Android will refuse it. */
        DIFFERENT_SIGNATURE
    }

    /** True when Android will let this app hand an APK to the installer at all. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** The per-app "install unknown apps" screen, where the user flips the switch. */
    fun unknownSourcesSettings(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Checks the downloaded file before Android is asked to install it: right package, a higher
     * version code, and the same signing certificate as the app already on the phone. Android
     * would refuse the last case with a bare "App not installed"; this turns it into a sentence.
     * Anything unexpected while reading the file is treated as fine and left to the installer.
     */
    fun inspect(context: Context, apk: File): Problem? = try {
        inspectOrNull(context, apk)
    } catch (e: Exception) {
        null
    }

    private fun inspectOrNull(context: Context, apk: File): Problem? {
        if (!apk.isFile) return Problem.NOT_AN_APK
        val pm = context.packageManager
        val archive = archiveInfo(pm, apk.absolutePath) ?: return Problem.NOT_AN_APK
        if (archive.packageName != context.packageName) return Problem.WRONG_APP

        val installed = try {
            installedInfo(pm, context.packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            return null
        }

        @Suppress("DEPRECATION")
        if (archive.versionCode <= installed.versionCode) return Problem.NOT_NEWER

        val mine = firstSigner(installed)
        val theirs = firstSigner(archive)
        if (mine != null && theirs != null && !mine.contentEquals(theirs)) {
            return Problem.DIFFERENT_SIGNATURE
        }
        return null
    }

    private fun archiveInfo(pm: PackageManager, path: String): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                path,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
        }

    private fun installedInfo(pm: PackageManager, packageName: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }

    private fun firstSigner(info: PackageInfo): ByteArray? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }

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
