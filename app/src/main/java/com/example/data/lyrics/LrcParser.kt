package com.example.data.lyrics

/**
 * Parses LRC text ("[mm:ss.xx] a line") into [LyricLine]s.
 *
 * Pure Kotlin on purpose: no Android classes, so it can be unit tested on the JVM.
 */
object LrcParser {

    private val TIME_TAG = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    /**
     * Returns the timed lines of [synced], sorted by time, blanks dropped.
     * A line can carry several timestamps ("[00:10.00][01:20.00] chorus"), and each
     * one becomes its own line so the highlight follows the repeats.
     */
    fun parse(synced: String?): List<LyricLine> {
        if (synced.isNullOrBlank()) return emptyList()
        val offsetMs = OFFSET_TAG.find(synced)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val out = ArrayList<LyricLine>()

        for (rawLine in synced.lineSequence()) {
            val tags = TIME_TAG.findAll(rawLine).toList()
            if (tags.isEmpty()) continue
            val text = rawLine.replace(TIME_TAG, "").trim()
            if (text.isEmpty()) continue
            for (tag in tags) {
                val minutes = tag.groupValues[1].toLongOrNull() ?: continue
                val seconds = tag.groupValues[2].toLongOrNull() ?: continue
                val fractionMs = when (val fraction = tag.groupValues[3]) {
                    "" -> 0L
                    else -> when (fraction.length) {
                        1 -> (fraction.toLongOrNull() ?: 0L) * 100L
                        2 -> (fraction.toLongOrNull() ?: 0L) * 10L
                        else -> fraction.take(3).toLongOrNull() ?: 0L
                    }
                }
                val startMs = minutes * 60_000L + seconds * 1_000L + fractionMs - offsetMs
                out.add(LyricLine(startMs.coerceAtLeast(0L), text))
            }
        }
        return out.sortedBy { it.startMs }
    }

    /** Splits plain (unsynced) lyrics into untimed lines, blanks dropped. */
    fun parsePlain(plain: String?): List<LyricLine> {
        if (plain.isNullOrBlank()) return emptyList()
        return plain.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { LyricLine(LyricLine.UNTIMED, it) }
            .toList()
    }

    /**
     * Index of the line that is playing at [positionMs], or -1 before the first one.
     * Only meaningful for timed lines.
     */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || !lines.first().isTimed) return -1
        var low = 0
        var high = lines.size - 1
        var answer = -1
        while (low <= high) {
            val mid = (low + high) / 2
            if (lines[mid].startMs <= positionMs) {
                answer = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return answer
    }
}
