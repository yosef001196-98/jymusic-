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
 * Egyptian-colloquial translation through Groq's OpenAI-compatible API.
 *
 * The user pastes their own key in the app; no key is shipped in the APK.
 * The key never leaves the device except as the Authorization header to Groq.
 */
class GroqTranslator(
    private val http: OkHttpClient,
    private val apiKey: String,
    private val model: String = DEFAULT_MODEL
) : LyricsTranslator {

    companion object {
        private const val TAG = "GroqTranslator"
        private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"

        /** Free-tier friendly and strong in Arabic. Change it in the app if it retires. */
        const val DEFAULT_MODEL = "openai/gpt-oss-120b"

        private const val SYSTEM_PROMPT =
            "You translate song lyrics for an Egyptian teenager's music app. " +
                "Write in Egyptian colloquial Arabic (العامية المصرية) exactly as people speak it in Egypt every day. " +
                "Never Modern Standard Arabic, never a mix of the two, never formal news language. " +
                "Keep the meaning, the slang and the feeling. Keep it short and natural, like someone explaining the line to a friend. " +
                "Return one translated line for every input line, in the same order and the same count. " +
                "Do not add notes, titles or explanations. " +
                "Answer with JSON only, exactly this shape: {\"lines\": [\"...\", \"...\"]}"

        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    override val id: String = "groq:$model"

    override val displayName: String = "Groq · $model"

    private sealed interface Chunk {
        data class Ok(val lines: List<String>) : Chunk
        data class Fail(val message: String) : Chunk
    }

    override suspend fun translate(
        lines: List<String>,
        targetLanguage: String
    ): TranslationResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext TranslationResult(
                emptyList(),
                false,
                "محتاج تحط مفتاح Groq الأول (مجاني)"
            )
        }
        val cleaned = lines.map { it.trim() }
        if (cleaned.all { it.isEmpty() }) {
            return@withContext TranslationResult(cleaned, true, null)
        }

        val out = ArrayList<String>(cleaned.size)
        for (range in LineChunker.chunkRanges(cleaned)) {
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
        val userContent = JSONObject()
            .put("target_language", "Egyptian colloquial Arabic")
            .put("lines", payload)
            .toString()

        // First try structured JSON mode, then once more without the optional knobs:
        // some models reject response_format or reasoning_effort with a 400.
        var response = post(buildBody(userContent, structured = true))
        if (response.first == 400) {
            response = post(buildBody(userContent, structured = false))
        }
        val (code, body) = response

        when {
            code == 401 || code == 403 ->
                return Chunk.Fail("المفتاح مش مقبول، اتأكد إنه مفتاح Groq صحيح")
            code == 429 ->
                return Chunk.Fail("وصلت لحد الاستخدام المجاني دلوقتي، استنى شوية")
            code == 413 ->
                return Chunk.Fail("الكلام طويل على الترجمة، جرّب أغنية أقصر")
            code !in 200..299 ->
                return Chunk.Fail("الترجمة رجّعت خطأ ($code)")
        }

        val content = extractContent(body)
            ?: return Chunk.Fail("رد الترجمة مش مفهوم، جرّب تاني")
        val parsed = extractLines(content, lines.size)
            ?: return Chunk.Fail("الترجمة رجعت مش مظبوطة، جرّب تاني")
        return Chunk.Ok(parsed)
    }

    private fun buildBody(userContent: String, structured: Boolean): String {
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.4)
            .put("max_completion_tokens", 4000)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                    .put(JSONObject().put("role", "user").put("content", userContent))
            )
        if (structured) {
            body.put("response_format", JSONObject().put("type", "json_object"))
            body.put("reasoning_effort", "low")
        }
        return body.toString()
    }

    private fun post(body: String): Pair<Int, String> {
        val request = Request.Builder()
            .url(ENDPOINT)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        return try {
            http.newCall(request).execute().use { response ->
                response.code to response.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            Log.w(TAG, "translate failed: ${e.message}")
            -1 to ""
        }
    }

    private fun extractContent(body: String): String? = try {
        JSONObject(body)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .optString("content")
            .takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        Log.w(TAG, "bad chat body: ${e.message}")
        null
    }

    /**
     * Reads the translated lines out of the model's answer, tolerating the usual
     * variations: {"lines":[...]}, a bare array, or plain numbered lines.
     */
    private fun extractLines(content: String, expected: Int): List<String>? {
        val trimmed = content.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

        // 1) {"lines": [...]}
        if (trimmed.startsWith("{")) {
            try {
                val array = JSONObject(trimmed).optJSONArray("lines")
                val lines = array?.toStringList()
                if (lines != null && lines.size == expected) return lines
            } catch (e: Exception) {
                Log.w(TAG, "object parse failed: ${e.message}")
            }
        }

        // 2) A bare JSON array, anywhere in the answer.
        val start = trimmed.indexOf('[')
        val end = trimmed.lastIndexOf(']')
        if (start >= 0 && end > start) {
            try {
                val lines = JSONArray(trimmed.substring(start, end + 1)).toStringList()
                if (lines != null && lines.size == expected) return lines
            } catch (e: Exception) {
                Log.w(TAG, "array parse failed: ${e.message}")
            }
        }

        // 3) Plain lines, with or without "1." numbering.
        val plain = trimmed.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.replace(Regex("""^\d{1,3}[.)\-]\s*"""), "").trim('"', ' ', '“', '”') }
            .toList()
        return if (plain.size == expected) plain else null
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
