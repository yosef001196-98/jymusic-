package com.example.data.lyrics

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Free, open lyrics lookup against LRCLIB (https://lrclib.net). No account, no key.
 *
 * LRCLIB asks clients to identify themselves in the User-Agent, to keep requests
 * sequential, and to honour 429 + Retry-After. All three are done here; the app
 * never retries in a loop.
 */
class LrclibClient(private val http: OkHttpClient) {

    companion object {
        private const val TAG = "LrclibClient"
        private const val BASE = "https://lrclib.net"
        const val SOURCE_NAME = "LRCLIB"

        // LRCLIB's requirement: name, version and a project link in the UA.
        private const val USER_AGENT =
            "JYMusic/1.0 (https://github.com/yosef001196-98/jymusic-)"
    }

    private sealed interface Fetch {
        data class Ok(val body: String) : Fetch
        data object NotFound : Fetch
        data class Failure(val message: String) : Fetch
    }

    /** One lyrics record as LRCLIB returns it. */
    private data class Record(
        val id: Long,
        val trackName: String,
        val artistName: String,
        val albumName: String,
        val durationSec: Int,
        val instrumental: Boolean,
        val plainLyrics: String?,
        val syncedLyrics: String?
    ) {
        fun toCandidate() = LyricsCandidate(
            id = id,
            trackName = trackName,
            artistName = artistName,
            albumName = albumName,
            durationSec = durationSec,
            instrumental = instrumental
        )
    }

    /**
     * Looks the song up and returns either real lyrics, "instrumental", "nothing found",
     * or a network problem. Never returns lyrics for a different song: every candidate
     * has to pass [LyricsMatcher].
     */
    suspend fun find(query: LyricsQuery): AutoLyrics = withContext(Dispatchers.IO) {
        val title = LyricsMatcher.searchTitle(query.title)
        val artist = LyricsMatcher.searchArtist(query.artist)
        if (title.isBlank()) {
            return@withContext AutoLyrics(
                status = LyricsStatus.NOT_FOUND,
                message = "اسم الأغنية فاضي، اكتبه من «تعديل بيانات الأغنية» الأول"
            )
        }

        // 1) Exact signature first: LRCLIB matches duration within ±2s, which is the
        //    safest possible match when the tags are right.
        val exact = getExact(title, artist, query.album, query.durationSec)
        when (exact) {
            is Fetch.Ok -> {
                val record = parseRecord(exact.body)
                if (record != null) {
                    val match = LyricsMatcher.score(query, record.toCandidate())
                    if (match != null) return@withContext record.toAutoLyrics(match)
                }
            }
            is Fetch.Failure -> return@withContext AutoLyrics(LyricsStatus.ERROR, message = exact.message)
            Fetch.NotFound -> Unit
        }

        // 2) Fuzzy search, then keep only candidates that pass the matcher.
        val searched = search(title, artist)
        when (searched) {
            is Fetch.Failure -> AutoLyrics(LyricsStatus.ERROR, message = searched.message)
            is Fetch.Ok -> {
                val records = parseRecords(searched.body)
                val best = LyricsMatcher.best(query, records.map { it.toCandidate() })
                if (best == null) {
                    notFound(query)
                } else {
                    val record = records.firstOrNull { it.id == best.candidate.id }
                    if (record == null) notFound(query) else record.toAutoLyrics(best)
                }
            }
            Fetch.NotFound -> notFound(query)
        }
    }

    private fun notFound(query: LyricsQuery): AutoLyrics = AutoLyrics(
        status = LyricsStatus.NOT_FOUND,
        trackName = query.title,
        artistName = query.artist
    )

    // ---------------------------------------------------------------- HTTP

    private fun getExact(title: String, artist: String, album: String, durationSec: Int): Fetch {
        val url = (BASE + "/api/get").toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("track_name", title)
            ?.addQueryParameter("artist_name", artist)
            ?.apply {
                if (album.isNotBlank() && !album.equals("Unknown Album", true)) {
                    addQueryParameter("album_name", album)
                }
                if (durationSec in 1..3600) addQueryParameter("duration", durationSec.toString())
            }
            ?.build() ?: return Fetch.Failure("مشكلة في اللينك")
        return call(url.toString())
    }

    private fun search(title: String, artist: String): Fetch {
        val url = (BASE + "/api/search").toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("track_name", title)
            ?.apply { if (artist.isNotBlank()) addQueryParameter("artist_name", artist) }
            ?.build() ?: return Fetch.Failure("مشكلة في اللينك")
        return call(url.toString())
    }

    private fun call(url: String): Fetch {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()

        return try {
            http.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> Fetch.Ok(response.body?.string().orEmpty())
                    response.code == 404 -> Fetch.NotFound
                    response.code == 429 -> {
                        val wait = response.header("Retry-After")?.toIntOrNull()
                        Fetch.Failure(
                            if (wait != null) "سيرفر الكلمات زحمة، جرّب بعد $wait ثانية"
                            else "سيرفر الكلمات زحمة، استنى شوية وجرّب تاني"
                        )
                    }
                    response.code == 503 -> Fetch.Failure("سيرفر الكلمات واقع دلوقتي، جرّب بعد شوية")
                    else -> Fetch.Failure("سيرفر الكلمات رجّع خطأ (${response.code})")
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "lyrics request failed: ${e.message}")
            Fetch.Failure("النت مش شغال، اتأكد من الاتصال وجرّب تاني")
        } catch (e: Exception) {
            Log.w(TAG, "lyrics request crashed: ${e.message}")
            Fetch.Failure("حصلت مشكلة وأنا بجيب الكلمات")
        }
    }

    // ---------------------------------------------------------------- JSON

    private fun parseRecord(body: String): Record? = try {
        recordFrom(JSONObject(body))
    } catch (e: Exception) {
        Log.w(TAG, "bad record: ${e.message}")
        null
    }

    private fun parseRecords(body: String): List<Record> = try {
        val array = JSONArray(body)
        (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { recordFrom(it) }
        }
    } catch (e: Exception) {
        Log.w(TAG, "bad search body: ${e.message}")
        emptyList()
    }

    private fun recordFrom(json: JSONObject): Record? {
        val trackName = json.optString("trackName").ifBlank { json.optString("name") }
        if (trackName.isBlank()) return null
        return Record(
            id = json.optLong("id"),
            trackName = trackName,
            artistName = json.optString("artistName"),
            albumName = json.optString("albumName"),
            durationSec = json.optDouble("duration", 0.0).toInt(),
            instrumental = json.optBoolean("instrumental", false),
            plainLyrics = json.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" },
            syncedLyrics = json.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    private fun Record.toAutoLyrics(match: MatchScore): AutoLyrics {
        val timedLines = LrcParser.parse(syncedLyrics)
        val plainLines = LrcParser.parsePlain(plainLyrics)
        val hasLyrics = timedLines.isNotEmpty() || plainLines.isNotEmpty()

        val status = when {
            instrumental -> LyricsStatus.INSTRUMENTAL
            !hasLyrics -> LyricsStatus.NOT_FOUND
            else -> LyricsStatus.FOUND
        }
        return AutoLyrics(
            status = status,
            source = SOURCE_NAME,
            trackName = trackName,
            artistName = artistName,
            albumName = albumName,
            durationSec = durationSec,
            plainLyrics = plainLyrics,
            syncedLyrics = syncedLyrics,
            lines = if (timedLines.isNotEmpty()) timedLines else plainLines,
            durationDiffSec = match.durationDiffSec,
            message = if (status == LyricsStatus.INSTRUMENTAL) "الأغنية دي موسيقى من غير كلام" else null
        )
    }
}
