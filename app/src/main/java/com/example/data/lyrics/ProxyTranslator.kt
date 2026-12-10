package com.example.data.lyrics

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Egyptian-colloquial translation through the app's own proxy.
 *
 * The proxy is a Google Apps Script web app that holds the Groq key in its Script
 * Properties and does the talking to the model. So no key ships in the APK and the
 * user never pastes one. This class only knows the proxy's URL and the two shapes
 * it speaks:
 *
 *   request  {"target": "ar-EG", "lines": ["...", "..."]}
 *   answer   {"ok": true,  "lines": ["...", "..."]}
 *            {"ok": false, "error": "<short code>"}
 *
 * The answer must carry exactly one line per input line, in order, so the screen can
 * put each translation under its lyric line.
 */
class ProxyTranslator(
    private val http: OkHttpClient,
    private val endpoint: String = PROXY_URL
) : LyricsTranslator {

    companion object {
        private const val TAG = "ProxyTranslator"

        /** The deployed Apps Script web app. Public by link; it holds the key, not the app. */
        const val PROXY_URL =
            "https://script.google.com/macros/s/AKfycbzI1zpaOg66iXKDFB6gLmL6Eb8UljLHoKCdK-lyYCXH2ATPubbaGabgtxSp-JldcQM6/exec"

        private const val TARGET = "ar-EG"

        /** Under the proxy's own caps of 80 lines and 6000 characters per request. */
        private const val MAX_CHARS_PER_CHUNK = 3500
        private const val MAX_LINES_PER_CHUNK = 60

        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    /** Part of the cache key: a new engine id makes old cached translations miss. */
    override val id: String = "proxy:ar-eg:v1"

    override val displayName: String = "ترجمة أونلاين"

    private sealed interface Chunk {
        data class Ok(val lines: List<String>) : Chunk
        data class Fail(val message: String) : Chunk
    }

    override suspend fun translate(
        lines: List<String>,
        targetLanguage: String
    ): TranslationResult = withContext(Dispatchers.IO) {
        val cleaned = lines.map { it.trim() }
        if (cleaned.all { it.isEmpty() }) {
            return@withContext TranslationResult(cleaned, true, null)
        }

        val out = ArrayList<String>(cleaned.size)
        val ranges = LineChunker.chunkRanges(cleaned, MAX_CHARS_PER_CHUNK, MAX_LINES_PER_CHUNK)
        for (range in ranges) {
            val chunk = cleaned.subList(range.first, range.last + 1)
            when (val result = translateChunk(chunk)) {
                is Chunk.Ok -> out.addAll(result.lines)
                is Chunk.Fail -> return@withContext TranslationResult(
                    out,
                    false,
                    if (out.isEmpty()) result.message
                    else "${result.message} — اتعمم ${out.size} سطر بس"
                )
            }
        }
        TranslationResult(out, out.size == cleaned.size, null)
    }

    private fun translateChunk(lines: List<String>): Chunk {
        if (lines.isEmpty()) return Chunk.Ok(emptyList())

        val payload = JSONArray()
        lines.forEach { payload.put(it) }
        val body = JSONObject()
            .put("target", TARGET)
            .put("lines", payload)
            .toString()

        val request = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(JSON_MEDIA))
            .build()

        // Apps Script answers a POST with a redirect to the real payload host, so the
        // client has to follow it; OkHttp does that by default.
        val response = try {
            http.newCall(request).execute().use { call ->
                call.code to call.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            Log.w(TAG, "proxy call failed: ${e.message}")
            return Chunk.Fail("مفيش نت دلوقتي، جرّب تاني")
        }

        val (code, raw) = response
        if (code !in 200..299) {
            Log.w(TAG, "proxy answered $code")
            return Chunk.Fail("الترجمة رجّعت خطأ ($code)")
        }

        val json = try {
            JSONObject(raw)
        } catch (e: Exception) {
            Log.w(TAG, "unreadable proxy reply: ${e.message}")
            return Chunk.Fail("رد الترجمة مش مفهوم، جرّب تاني")
        }

        if (!json.optBoolean("ok", false)) {
            return Chunk.Fail(messageFor(json.optString("error")))
        }

        val translated = json.optJSONArray("lines")?.toStringList()
        if (translated == null || translated.size != lines.size) {
            return Chunk.Fail("الترجمة رجعت مش مظبوطة، جرّب تاني")
        }
        return Chunk.Ok(translated)
    }

    /** The proxy's error codes, said the way the rest of the lyrics screen talks. */
    private fun messageFor(error: String): String = when (error) {
        "rate_limited" -> "الترجمة مشغولة دلوقتي، استنى شوية وجرّب تاني"
        "upstream_busy" -> "وصلنا لحد الترجمة المجاني دلوقتي، جرّب بعد شوية"
        "too_long", "line_too_long" -> "الكلام طويل على الترجمة، جرّب أغنية أقصر"
        "not_configured", "upstream_auth" -> "الترجمة مش متظبطة على السيرفر، كلّم صاحب التطبيق"
        else -> "الترجمة مش شغالة دلوقتي، جرّب تاني"
    }

    private fun JSONArray.toStringList(): List<String>? {
        val out = ArrayList<String>(length())
        for (index in 0 until length()) {
            val value = opt(index)
            if (value !is String) return null
            out.add(value)
        }
        return out
    }
}
