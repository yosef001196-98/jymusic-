package com.example.data.media

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager

/**
 * Keeps the system from ending playback. Android's own battery optimisation is the first thing to
 * get out of the way; a few phone makers go further and kill background audio regardless, so the
 * app can name the maker and ask for the exemption instead of sending the user into settings blind.
 */
object PlaybackGuard {

    private const val PREFS = "jy_playback_diag"

    // Makers whose battery managers are known to stop background audio even with a foreground
    // service running.
    private val AGGRESSIVE = listOf(
        "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "vivo", "iqoo",
        "oneplus", "infinix", "tecno", "itel", "meizu", "asus", "lenovo", "motorola"
    )

    fun isExempt(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun notificationsAllowed(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    /** The maker's name when its battery manager is known to kill background audio. */
    fun aggressiveOem(): String? {
        val name = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        val hit = AGGRESSIVE.firstOrNull { name.contains(it) } ?: return null
        return hit.replaceFirstChar { it.uppercase() }
    }

    /** Opens the system's own "don't optimise this app" prompt, with a settings fallback. */
    @SuppressLint("BatteryLife")
    fun requestExemption(context: Context) {
        val direct = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(direct)
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
    }

    /** How many times playback has stopped without the user asking. */
    fun stopCount(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("stop_count", 0)

    fun noteStop(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.edit().putInt("stop_count", prefs.getInt("stop_count", 0) + 1).apply()
        } catch (_: Throwable) {
        }
    }
}
