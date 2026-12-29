package com.example

import com.example.data.lyrics.GroqTranslator
import com.example.data.lyrics.ManualTranslationCache
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GroqTranslatorTest {

    private fun clientReturning(code: Int, body: String, seenAuth: (String?) -> Unit = {}): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                seenAuth(chain.request().header("Authorization"))
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("test")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

    private fun chatBody(content: String): String =
        """{"choices":[{"message":{"content":${org.json.JSONObject.quote(content)}}}]}"""

    @Test
    fun `no key means nothing is sent and the message says what to do`() = runBlocking {
        var called = false
        val translator = GroqTranslator(clientReturning(200, "{}") { called = true }) { null }
        val result = translator.translate(listOf("hello"), "ar-EG")
        assertFalse(result.ok)
        assertEquals(GroqTranslator.MISSING_KEY_MESSAGE, result.message)
        assertFalse(called)
    }

    @Test
    fun `lines come back one to one and blanks stay blank`() = runBlocking {
        var auth: String? = null
        val translator = GroqTranslator(
            clientReturning(200, chatBody("""{"lines":["أهلا","","مع السلامة"]}""")) { auth = it }
        ) { "test-key" }
        val result = translator.translate(listOf("hello", "", "goodbye"), "ar-EG")
        assertTrue(result.ok)
        assertEquals(listOf("أهلا", "", "مع السلامة"), result.lines)
        assertEquals("Bearer test-key", auth)
    }

    @Test
    fun `wrong line count is a failure, never shown misaligned`() = runBlocking {
        val translator = GroqTranslator(
            clientReturning(200, chatBody("""{"lines":["واحد بس"]}"""))
        ) { "test-key" }
        val result = translator.translate(listOf("one", "two"), "ar-EG")
        assertFalse(result.ok)
        assertTrue(result.lines.isEmpty())
    }

    @Test
    fun `bad key and rate limit get clear messages`() = runBlocking {
        val badKey = GroqTranslator(clientReturning(401, "{}")) { "test-key" }
            .translate(listOf("hello"), "ar-EG")
        assertFalse(badKey.ok)
        assertTrue(badKey.message!!.contains("مفتاح Groq"))

        val limited = GroqTranslator(clientReturning(429, "{}")) { "test-key" }
            .translate(listOf("hello"), "ar-EG")
        assertFalse(limited.ok)
        assertTrue(limited.message!!.contains("حد Groq"))
    }

    @Test
    fun `manual cache key changes when one word changes`() {
        val a = ManualTranslationCache.cacheKey("groq", listOf("hello world", "again"))
        val b = ManualTranslationCache.cacheKey("groq", listOf("hello world", "again"))
        val c = ManualTranslationCache.cacheKey("groq", listOf("hello world!", "again"))
        assertEquals(a, b)
        assertNotEquals(a, c)
    }
}
