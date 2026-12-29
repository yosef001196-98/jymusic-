package com.example.data.lyrics

import android.content.Context
import org.json.JSONArray
import java.security.MessageDigest

/**
 * Cache for translations of lyrics the user typed themselves.
 *
 * Keyed by a SHA-256 hash of the exact lines plus the engine id, so editing one
 * word misses the cache and retranslates, while reopening the same text costs no
 * network, no quota and no data. Only the newest [MAX_ENTRIES] translations are
 * kept, so the cache cannot grow without bound.
 */
class ManualTranslationCache(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(engineId: String, lines: List<String>): List<String>? {
        val key = cacheKey(engineId, lines)
        val raw = prefs.getString(key, null) ?: return null
        val parsed = runCatching {
            val array = JSONArray(raw)
            List(array.length()) { array.optString(it) }
        }.getOrNull()
        return parsed?.takeIf { it.size == lines.size }
    }

    fun put(engineId: String, lines: List<String>, translated: List<String>) {
        if (translated.size != lines.size) return
        val key = cacheKey(engineId, lines)
        val order = readOrder().filter { it != key } + key
        val editor = prefs.edit().putString(key, JSONArray(translated).toString())
        // Drop the oldest entries past the cap, from storage and from the order list.
        val kept = order.takeLast(MAX_ENTRIES)
        order.dropLast(MAX_ENTRIES).forEach { editor.remove(it) }
        editor.putString(KEY_ORDER, JSONArray(kept).toString()).apply()
    }

    private fun readOrder(): List<String> {
        val raw = prefs.getString(KEY_ORDER, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { array.optString(it) }.filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "jy_manual_translation_cache"
        private const val KEY_ORDER = "__order__"
        private const val MAX_ENTRIES = 20

        /** Stable hash of engine + lines; the lines themselves are not the key. */
        fun cacheKey(engineId: String, lines: List<String>): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(engineId.toByteArray(Charsets.UTF_8))
            lines.forEach { line ->
                digest.update(0)
                digest.update(line.toByteArray(Charsets.UTF_8))
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        /** Short fingerprint used to tie a cached song translation to its exact lines. */
        fun linesFingerprint(lines: List<String>): String =
            cacheKey("lines", lines).take(16)
    }
}
