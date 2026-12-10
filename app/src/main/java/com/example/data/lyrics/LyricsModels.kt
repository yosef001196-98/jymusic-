package com.example.data.lyrics

/**
 * One line of lyrics.
 *
 * [startMs] is the line's timestamp in milliseconds, or [UNTIMED] when the source
 * only had plain (unsynced) lyrics.
 */
data class LyricLine(
    val startMs: Long,
    val text: String
) {
    val isTimed: Boolean get() = startMs >= 0L

    companion object {
        const val UNTIMED: Long = -1L
    }
}

enum class LyricsStatus {
    /** Lyrics were found and can be shown. */
    FOUND,

    /** The source says the track has no lyrics (instrumental). */
    INSTRUMENTAL,

    /** The source had nothing for this song. */
    NOT_FOUND,

    /** Network / server problem. Nothing can be said about the song. */
    ERROR
}

/**
 * The result of one automatic lyrics lookup for one song.
 *
 * [trackName], [artistName] and [albumName] are the values the source returned,
 * not the values from the device. The screen shows them so the user can see what
 * was actually matched instead of silently trusting it.
 */
data class AutoLyrics(
    val status: LyricsStatus,
    val source: String = "LRCLIB",
    val trackName: String = "",
    val artistName: String = "",
    val albumName: String = "",
    val durationSec: Int = 0,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
    val lines: List<LyricLine> = emptyList(),
    val durationDiffSec: Int = 0,
    val fromCache: Boolean = false,
    val message: String? = null
) {
    /** True when the lines carry timestamps and can follow playback. */
    val isTimed: Boolean get() = lines.any { it.isTimed }

    /**
     * The lines the screen shows and the translator translates, in order.
     * Timed lines win; otherwise the plain text is split.
     */
    val displayLines: List<String>
        get() = when {
            lines.isNotEmpty() -> lines.map { it.text }
            else -> plainLyrics
                ?.lineSequence()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toList()
                ?: emptyList()
        }
}
