package com.example.data.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Egyptian-colloquial translation straight through the user's own Groq API key.
 *
 * There is no shared proxy any more: without a key the user typed into settings,
 * nothing is sent anywhere and the screen says so. With a key, lyric lines go to
 * Groq's official OpenAI-compatible chat completions endpoint and nowhere else.
 * The key is only ever placed in the Authorization header; it is never logged.
 *
 * The model is asked for a JSON object with exactly one translated line per input
 * line, in order, so each translation can sit under its lyric line. A reply with
 * the wrong number of lines is treated as a failure rather than shown misaligned.
 */
class GroqTranslator(
    private val http: OkHttpClient,
    private val endpoint: String = ENDPOINT,
    private val model: String = MODEL,
    // Last so callers can pass it as a trailing lambda: GroqTranslator(http) { keyStore.readKey() }
    private val apiKeyProvider: () -> String?
) : LyricsTranslator {

    companion object {
        const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"

        /** Current Groq production model, checked against console.groq.com/docs. */
        const val MODEL = "llama-3.3-70b-versatile"

        const val MISSING_KEY_MESSAGE =
            "حط مفتاح Groq في الإعدادات الأول عشان الترجمة تشتغل"

        private const val MAX_CHARS_PER_CHUNK = 3000
        private const val MAX_LINES_PER_CHUNK = 40
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        private val SYSTEM_PROMPT = """
            You translate song lyrics into Egyptian Arabic (Masri dialect, Arabic script).
            You receive a JSON object: {"lines": ["...", "..."]}.
            Reply with ONLY a JSON object: {"lines": ["...", "..."]}.
            Rules:
            - Exactly the same number of lines, in the same order. Never merge, split,
              add, or drop a line.
            - An empty input line stays an empty string.
            - Translate the meaning the way an Egyptian would say it, not word by word.
            - Keep names of people and places as they are, written in Arabic if natural.
            - No explanations, no notes, no markdown.
        """.trimIndent()
    }

    override val id: String = "groq:$model:ar-eg:v1"
    override val displayName: String = "Groq"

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
        val apiKey = apiKeyProvider()?.trim().takeUnless { it.isNullOrEmpty() }
            ?: return@withContext TranslationResult(emptyList(), false, MISSING_KEY_MESSAGE)

        val out = ArrayList<String>(cleaned.size)
        val ranges = LineChunker.chunkRanges(cleaned, MAX_CHARS_PER_CHUNK, MAX_LINES_PER_CHUNK)
        for (range in ranges) {
            currentCoroutineContext().ensureActive()
            val chunk = cleaned.subList(range.first, range.last + 1)
            when (val result = translateChunk(chunk, apiKey)) {
                is Chunk.Ok -> out.addAll(result.lines)
                is Chunk.Fail -> return@withContext TranslationResult(
                    out,
                    false,
                    if (out.isEmpty()) result.message
                    else "${result.message} — اترجم ${out.size} سطر بس"
                )
            }
        }
        TranslationResult(out, out.size == cleaned.size, null)
    }

    /** One tiny request so settings can tell the user whether the key works. */
    suspend fun testKey(): TranslationResult = translate(listOf("Hello, my friend"), "ar-EG")

    private fun translateChunk(lines: List<String>, apiKey: String): Chunk {
        if (lines.isEmpty()) return Chunk.Ok(emptyList())
        if (lines.all { it.isEmpty() }) return Chunk.Ok(lines)

        val input = JSONObject().put("lines", JSONArray(lines))
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.2)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                    .put(JSONObject().put("role", "user").put("content", input.toString()))
            )
            .toString()

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()

        val (code, raw) = try {
            http.newCall(request).execute().use { response ->
                response.code to response.body?.string().orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            return Chunk.Fail("مفيش نت دلوقتي، جرّب تاني")
        }

        if (code !in 200..299) return Chunk.Fail(messageForHttp(code))

        val content = runCatching {
            JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }.getOrNull() ?: return Chunk.Fail("رد Groq مش مفهوم، جرّب تاني")

        val translated = parseLines(content)
        if (translated == null || translated.size != lines.size) {
            return Chunk.Fail("الترجمة رجعت بعدد سطور غلط، جرّب تاني")
        }
        // Blank lines must stay blank even if the model filled them in.
        return Chunk.Ok(lines.mapIndexed { index, line ->
            if (line.isEmpty()) "" else translated[index].trim()
        })
    }

    private fun messageForHttp(code: Int): String = when (code) {
        401, 403 -> "مفتاح Groq مش شغال، اتأكد منه في الإعدادات"
        429 -> "وصلت لحد Groq دلوقتي، استنى شوية وجرّب تاني"
        400, 404, 422 -> "Groq رفض الطلب ($code)، جرّب تاني"
        in 500..599 -> "Groq عنده مشكلة دلوقتي ($code)، جرّب بعد شوية"
        else -> "الترجمة رجّعت خطأ ($code)"
    }

        /** Parses the model's {"lines": [...]} reply; null when it is not that shape. */
        fun parseLines(content: String): List<String>? {
            val trimmed = content.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val array = runCatching { JSONObject(trimmed).optJSONArray("lines") }.getOrNull()
                ?: return null
            val out = ArrayList<String>(array.length())
            for (index in 0 until array.length()) {
                val value = array.opt(index)
                if (value !is String) return null
                out.add(value)
            }
            return out
        }
}
