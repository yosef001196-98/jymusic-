package com.example.data.media

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A plain text log of everything that can end playback without a crash: audio focus changes,
 * player errors, the service being created or destroyed, the task being swiped away, and any
 * uncaught exception. It is written to the app's own folder and can be shared from the app, so a
 * stop can be diagnosed instead of guessed at.
 */
object PlaybackLog {

    private const val FILE_NAME = "playback-log.txt"
    private const val MAX_BYTES = 300_000

    @Synchronized
    fun log(context: Context, tag: String, message: String) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists() && file.length() > MAX_BYTES) file.delete()
            val stamp = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            file.appendText("$stamp [$tag] $message\n")
        } catch (_: Throwable) {
            // A logger that crashes the app is worse than no logger.
        }
    }

    /** Logs the environment once, so a log makes sense on its own. */
    fun logEnvironment(context: Context) {
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = power?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val lowRam = am?.isLowRamDevice ?: false
        log(
            context, "env",
            "device=${Build.MANUFACTURER} ${Build.MODEL} android=${Build.VERSION.SDK_INT} " +
                "lowRam=$lowRam notifications=$notification ignoringBatteryOptimizations=$ignoringBattery"
        )
    }

    private const val PREFS = "jy_playback_diag"

    /** Remembers why playback last stopped, so the app can show it after the fact. */
    fun recordStopReason(context: Context, reason: String) {
        val stamp = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date())
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("last_stop", "$stamp  $reason").apply()
        } catch (_: Throwable) {
        }
        PlaybackGuard.noteStop(context)
        log(context, "stop", reason)
    }

    fun lastStopReason(context: Context): String? = try {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last_stop", null)
    } catch (_: Throwable) {
        null
    }

    /** Records any crash with its stack trace before the process goes down. */
    fun installCrashHandler(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                log(app, "crash", "uncaught on ${thread.name}: ${throwable.javaClass.name}: ${throwable.message}")
                throwable.stackTrace.take(25).forEach { log(app, "crash", "    at $it") }
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** The whole log, newest last, capped so it can be shared as text. */
    fun read(context: Context): String {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return "No playback events recorded yet."
        val text = try {
            file.readText()
        } catch (e: Throwable) {
            return "Could not read the playback log: ${e.message}"
        }
        val trimmed = if (text.length > 24_000) text.takeLast(24_000) else text
        return "JY Music playback log\n\n$trimmed"
    }

    /** Opens the share sheet with the log as text, so no file access is needed anywhere. */
    fun share(context: Context) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "JY Music playback log")
            putExtra(Intent.EXTRA_TEXT, read(context))
        }
        val chooser = Intent.createChooser(send, "Share playback log")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
