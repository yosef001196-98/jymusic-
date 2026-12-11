package com.example.data.local

import android.content.Context

/**
 * How far the lyrics have to move to sit exactly on the music, per track, in milliseconds.
 *
 * A positive value means the words were running late, so the highlight is taken from a slightly
 * later position in the song. Kept per track because a bad offset in one song says nothing
 * about another.
 */
class LyricOffsetStore private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("jym_lyric_offset", Context.MODE_PRIVATE)

    fun offsetMs(songId: String): Int = prefs.getInt(songId, 0)

    fun setOffsetMs(songId: String, value: Int) {
        val clamped = value.coerceIn(MIN_MS, MAX_MS)
        if (clamped == 0) {
            prefs.edit().remove(songId).apply()
        } else {
            prefs.edit().putInt(songId, clamped).apply()
        }
    }

    companion object {
        const val MIN_MS = -5000
        const val MAX_MS = 5000
        const val STEP_MS = 500

        @Volatile
        private var instance: LyricOffsetStore? = null

        fun get(context: Context): LyricOffsetStore =
            instance ?: synchronized(this) {
                instance ?: LyricOffsetStore(context.applicationContext).also { instance = it }
            }
    }
}
