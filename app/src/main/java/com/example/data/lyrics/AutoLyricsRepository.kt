package com.example.data.lyrics

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.AutoLyricsEntity
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/**
 * Automatic lyrics for the player: lookup, local cache and translation.
 *
 * Two rules this class is built around:
 *  1. It never writes to `songs_meta.lyrics`. That column belongs to the user, and
 *     anything they typed there wins. Automatic lyrics live in `auto_lyrics`.
 *  2. A miss is cached too, so a song with no lyrics does not hit the network on
 *     every open, but a miss older than [NOT_FOUND_TTL_MS] is looked up again.
 */
class AutoLyricsRepository(context: Context) {

    companion object {
        private const val TAG = "AutoLyricsRepository"
        private const val PREFS = "jy_auto_lyrics_prefs"
        private const val KEY_GROQ = "groq_api_key"
        private const val KEY_MODEL = "groq_model"
        private const val NOT_FOUND_TTL_MS = 3L * 24 * 60 * 60 * 1000
        private const val TARGET_LANGUAGE = "ar-EG"
    }

    private val appContext = context.applicationContext
    private val dao = AppDatabase.getDatabase(appContext).autoLyricsDao()
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private val lrclib = LrclibClient(http)

    // ------------------------------------------------------------------ settings

    var groqApiKey: String
        get() = prefs.getString(KEY_GROQ, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_GROQ, value.trim()).apply()
        }

    var groqModel: String
        get() = prefs.getString(KEY_MODEL, GroqTranslator.DEFAULT_MODEL)
            ?.takeIf { it.isNotBlank() }
            ?: GroqTranslator.DEFAULT_MODEL
        set(value) {
            val clean = value.trim().ifBlank { GroqTranslator.DEFAULT_MODEL }
            prefs.edit().putString(KEY_MODEL, clean).apply()
        }

    fun hasGroqKey(): Boolean = groqApiKey.isNotBlank()

    /** The swappable translation piece. Today Groq; swap this one line for another engine. */
    private fun translator(): LyricsTranslator {
        val key = groqApiKey
        return if (key.isBlank()) DisabledTranslator
        else GroqTranslator(http, key, groqModel)
    }

    // ------------------------------------------------------------------ lookup

    suspend fun load(
        song: Song,
        titleOverride: String? = null,
        artistOverride: String? = null,
        forceRefresh: Boolean = false
    ): AutoLyrics = withContext(Dispatchers.IO) {
        val title = titleOverride?.trim().takeUnless { it.isNullOrBlank() } ?: song.title
        var artist = artistOverride?.trim().takeUnless { it.isNullOrBlank() } ?: song.artist
        var searchTitle = title

        // Files often carry "Artist - Title" in the title tag with no artist at all.
        // Split it only when the artist is genuinely unknown.
        if (LyricsMatcher.isUnknownArtist(artist) && searchTitle.contains(" - ")) {
            val left = searchTitle.substringBefore(" - ").trim()
            val right = searchTitle.substringAfter(" - ").trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                artist = left
                searchTitle = right
            }
        }

        val durationSec = (song.durationMs / 1000L).toInt().coerceIn(0, 3600)
        val queryKey = queryKey(searchTitle, artist, durationSec)

        if (!forceRefresh) {
            val cached = dao.get(song.id)
            if (cached != null && cached.queryKey == queryKey && !isStaleMiss(cached)) {
                return@withContext cached.toAutoLyrics(fromCache = true)
            }
        }

        val query = LyricsQuery(
            title = searchTitle,
            artist = artist,
            album = song.album,
            durationSec = durationSec
        )
        val result = lrclib.find(query)

        // Only remember results that mean something. A network error is not a fact
        // about the song, so it must not be cached as "no lyrics".
        if (result.status != LyricsStatus.ERROR) {
            runCatching {
                dao.upsert(
                    AutoLyricsEntity(
                        songId = song.id,
                        queryKey = queryKey,
                        status = result.status.name.lowercase(),
                        source = result.source,
                        trackName = result.trackName,
                        artistName = result.artistName,
                        albumName = result.albumName,
                        durationSec = result.durationSec,
                        durationDiffSec = result.durationDiffSec,
                        plainLyrics = result.plainLyrics,
                        syncedLyrics = result.syncedLyrics,
                        fetchedAt = System.currentTimeMillis(),
                        translatedLang = null,
                        translatedBy = null,
                        translatedLinesJson = null
                    )
                )
            }.onFailure { Log.w(TAG, "cache write failed: ${it.message}") }
        }
        result
    }

    suspend fun clearCache(songId: String) = withContext(Dispatchers.IO) {
        dao.delete(songId)
    }

    // ------------------------------------------------------------------ translation

    /**
     * Translates the lyrics of [song], reusing a cached translation when it was made
     * by the same engine for the same language.
     */
    suspend fun translate(
        song: Song,
        auto: AutoLyrics,
        lines: List<String>
    ): TranslationResult = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext TranslationResult(emptyList(), false, "مفيش كلام أترجمه")
        val engine = translator()
        if (engine is DisabledTranslator) {
            return@withContext TranslationResult(
                emptyList(),
                false,
                "الترجمة محتاجة مفتاح Groq — هاته من console.groq.com/keys وحطه هنا"
            )
        }

        val cached = readCachedTranslation(song.id, auto, engine, lines.size)
        if (cached != null) return@withContext TranslationResult(cached, true, null)

        val result = engine.translate(lines, TARGET_LANGUAGE)
        if (result.ok && result.lines.size == lines.size) {
            runCatching {
                dao.saveTranslation(
                    songId = song.id,
                    lang = TARGET_LANGUAGE,
                    by = engine.id,
                    json = JSONArray(result.lines).toString()
                )
            }.onFailure { Log.w(TAG, "translation cache write failed: ${it.message}") }
        }
        result
    }

    /** Translates lines that are not stored lyrics (text the user typed), with no cache. */
    suspend fun translatePlain(lines: List<String>): TranslationResult = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext TranslationResult(emptyList(), false, "مفيش كلام أترجمه")
        val engine = translator()
        if (engine is DisabledTranslator) {
            return@withContext TranslationResult(
                emptyList(),
                false,
                "الترجمة محتاجة مفتاح Groq — هاته من console.groq.com/keys وحطه هنا"
            )
        }
        engine.translate(lines, TARGET_LANGUAGE)
    }

    private suspend fun readCachedTranslation(
        songId: String,
        auto: AutoLyrics,
        engine: LyricsTranslator,
        expected: Int
    ): List<String>? {
        val row = dao.get(songId) ?: return null
        if (row.translatedLang != TARGET_LANGUAGE) return null
        if (row.translatedBy != engine.id) return null
        val json = row.translatedLinesJson ?: return null
        return runCatching {
            val array = JSONArray(json)
            val out = ArrayList<String>(array.length())
            for (index in 0 until array.length()) out.add(array.optString(index))
            if (out.size == expected && auto.status == LyricsStatus.FOUND) out else null
        }.getOrNull()
    }

    // ------------------------------------------------------------------ helpers

    private fun queryKey(title: String, artist: String, durationSec: Int): String =
        "${title.lowercase().trim()}|${artist.lowercase().trim()}|$durationSec"

    private fun isStaleMiss(entity: AutoLyricsEntity): Boolean {
        if (entity.status != "not_found") return false
        return System.currentTimeMillis() - entity.fetchedAt > NOT_FOUND_TTL_MS
    }

    private fun AutoLyricsEntity.toAutoLyrics(fromCache: Boolean): AutoLyrics {
        val status = when (this.status) {
            "found" -> LyricsStatus.FOUND
            "instrumental" -> LyricsStatus.INSTRUMENTAL
            else -> LyricsStatus.NOT_FOUND
        }
        val timed = LrcParser.parse(syncedLyrics)
        val plain = LrcParser.parsePlain(plainLyrics)
        return AutoLyrics(
            status = status,
            source = source,
            trackName = trackName,
            artistName = artistName,
            albumName = albumName,
            durationSec = durationSec,
            plainLyrics = plainLyrics,
            syncedLyrics = syncedLyrics,
            lines = if (timed.isNotEmpty()) timed else plain,
            durationDiffSec = durationDiffSec,
            fromCache = fromCache
        )
    }
}
