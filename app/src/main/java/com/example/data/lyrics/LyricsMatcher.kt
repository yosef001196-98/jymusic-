package com.example.data.lyrics

import kotlin.math.abs

/** What the device knows about the song we are looking for. */
data class LyricsQuery(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSec: Int = 0
)

/** One record as the source returned it. */
data class LyricsCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Int,
    val instrumental: Boolean
)

/** How well one candidate matches the song, and why. */
data class MatchScore(
    val candidate: LyricsCandidate,
    val titleSimilarity: Double,
    val artistSimilarity: Double,
    val durationDiffSec: Int,
    val total: Double
)

/**
 * Decides whether a lyrics record really belongs to the song on the device.
 *
 * Showing the wrong song's lyrics is worse than showing nothing, so the rules are
 * strict: a weak title, a weak artist, or a duration that is too far off rejects the
 * candidate outright. Pure Kotlin so it can be unit tested.
 */
object LyricsMatcher {

    private val BRACKETS = Regex("""[\(\[\{][^\)\]\}]*[\)\]\}]""")
    private val FEAT = Regex("""\s+(?:feat\.?|ft\.?|featuring|with)\s+.*$""", RegexOption.IGNORE_CASE)
    private val NOISE_SUFFIX = Regex(
        """\s+-\s+(?:remaster(?:ed)?(?:\s+\d{4})?|radio edit|single version|album version|""" +
            """official\s+(?:audio|video|music\s+video)|lyric\s+video|live.*|demo|bonus track|""" +
            """mono|stereo|explicit|clean|from\s+.*|instrumental).*$""",
        RegexOption.IGNORE_CASE
    )
    private val PUNCT = Regex("""[^\p{L}\p{N}\s]""")
    private val UNKNOWN_ARTISTS = setOf(
        "", "unknown", "unknown artist", "<unknown>", "غير معروف", "artist", "no artist"
    )

    /** Title as it should be sent to the source: noise stripped, original case kept. */
    fun searchTitle(raw: String): String = raw
        .replace(FEAT, " ")
        .replace(BRACKETS, " ")
        .replace(NOISE_SUFFIX, " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .trim('-', '–', '—', ' ')
        .trim()

    /** Artist as it should be sent to the source: first listed artist only. */
    fun searchArtist(raw: String): String = raw
        .replace(FEAT, " ")
        .replace(BRACKETS, " ")
        .substringBefore(',')
        .substringBefore(" & ")
        .substringBefore(" and ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    fun normalizeTitle(raw: String): String {
        var s = raw.lowercase().trim()
        s = s.replace(FEAT, " ")
        s = s.replace(BRACKETS, " ")
        s = s.replace(NOISE_SUFFIX, " ")
        s = PUNCT.replace(s, " ")
        return s.split(' ').filter { it.isNotBlank() }.joinToString(" ")
    }

    fun normalizeArtist(raw: String): String {
        var s = raw.lowercase().trim()
        s = s.replace(FEAT, " ")
        s = s.replace(BRACKETS, " ")
        s = s.substringBefore(',')
        s = s.substringBefore(" & ")
        s = s.substringBefore(" and ")
        s = PUNCT.replace(s, " ")
        s = s.split(' ').filter { it.isNotBlank() }.joinToString(" ")
        return s.removePrefix("the ").trim()
    }

    fun isUnknownArtist(raw: String): Boolean =
        raw.trim().lowercase() in UNKNOWN_ARTISTS

    /**
     * 0.0 (nothing in common) to 1.0 (same string).
     * Token overlap, plus how much of the shorter name is contained in the longer one,
     * plus a small bonus when one string starts with the other.
     */
    fun similarity(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        if (a == b) return 1.0
        val ta = a.split(' ').filter { it.isNotBlank() }.toSet()
        val tb = b.split(' ').filter { it.isNotBlank() }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0.0
        val shared = ta.intersect(tb).size.toDouble()
        val union = ta.union(tb).size.toDouble()
        val jaccard = shared / union
        val containment = if (shared == 0.0) 0.0 else shared / minOf(ta.size, tb.size).toDouble()
        val prefixBonus = if (a.startsWith(b) || b.startsWith(a)) 0.15 else 0.0
        return (0.60 * jaccard + 0.40 * containment + prefixBonus).coerceIn(0.0, 1.0)
    }

    /** Returns null when the candidate is not this song. */
    fun score(query: LyricsQuery, candidate: LyricsCandidate): MatchScore? {
        val queryTitle = normalizeTitle(query.title)
        val candidateTitle = normalizeTitle(candidate.trackName)
        if (queryTitle.isBlank() || candidateTitle.isBlank()) return null

        val titleSimilarity = similarity(queryTitle, candidateTitle)
        if (titleSimilarity < 0.55) return null

        val artistKnown = !isUnknownArtist(query.artist)
        val artistSimilarity = if (artistKnown) {
            similarity(normalizeArtist(query.artist), normalizeArtist(candidate.artistName))
        } else {
            0.0
        }

        val hasDuration = query.durationSec > 0 && candidate.durationSec > 0
        val diff = if (hasDuration) abs(query.durationSec - candidate.durationSec) else 0

        if (artistKnown) {
            if (artistSimilarity < 0.40) return null
        } else {
            // No usable artist on the device: the title has to be nearly exact and the
            // length has to agree, otherwise we would be guessing.
            if (titleSimilarity < 0.95) return null
            if (hasDuration && diff > 3) return null
        }

        if (hasDuration) {
            if (diff > 12) return null
            if (diff > 6 && titleSimilarity < 0.90) return null
        }

        val durationScore = when {
            !hasDuration -> 0.60
            diff <= 2 -> 1.00
            diff <= 6 -> 0.60
            else -> 0.25
        }
        val artistPart = if (artistKnown) artistSimilarity else 0.50
        val total = 0.55 * titleSimilarity + 0.30 * artistPart + 0.15 * durationScore

        return MatchScore(
            candidate = candidate,
            titleSimilarity = titleSimilarity,
            artistSimilarity = artistSimilarity,
            durationDiffSec = diff,
            total = total
        )
    }

    /** Best acceptable candidate, or null when none is good enough. */
    fun best(query: LyricsQuery, candidates: List<LyricsCandidate>): MatchScore? =
        candidates.mapNotNull { score(query, it) }.maxByOrNull { it.total }
}
