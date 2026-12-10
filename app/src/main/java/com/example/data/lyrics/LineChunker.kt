package com.example.data.lyrics

/**
 * Splits lyric lines into index ranges small enough for one translation request,
 * always on line boundaries so the translation stays aligned with the lyrics.
 *
 * Pure Kotlin so it can be unit tested.
 */
object LineChunker {

    /**
     * @param maxChars soft cap on characters per chunk (plus the newline per line)
     * @param maxLines hard cap on lines per chunk
     */
    fun chunkRanges(
        lines: List<String>,
        maxChars: Int = 3500,
        maxLines: Int = 60
    ): List<IntRange> {
        if (lines.isEmpty()) return emptyList()
        val ranges = ArrayList<IntRange>()
        var start = 0
        var chars = 0
        var count = 0

        for (index in lines.indices) {
            val cost = lines[index].length + 1
            if (count > 0 && (chars + cost > maxChars || count >= maxLines)) {
                ranges.add(start until index)
                start = index
                chars = 0
                count = 0
            }
            chars += cost
            count++
        }
        if (count > 0) ranges.add(start until lines.size)
        return ranges
    }
}
