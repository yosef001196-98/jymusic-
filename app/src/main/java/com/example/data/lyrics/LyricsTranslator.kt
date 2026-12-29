package com.example.data.lyrics

/**
 * The one place where lyrics are translated.
 *
 * Everything else in the app talks to this interface only, so the translation
 * engine can be swapped (Groq with the user's own key today, an on-device model tomorrow)
 * without touching the screen or the repository.
 */
interface LyricsTranslator {

    /** Stable id of this engine, used to invalidate cached translations. */
    val id: String

    /** Shown in the UI so the user knows what is doing the translating. */
    val displayName: String

    /**
     * Translates [lines] one-to-one: the result must have exactly the same number of
     * lines, in the same order, so the screen can put each translation under its line.
     */
    suspend fun translate(lines: List<String>, targetLanguage: String): TranslationResult
}

/**
 * @param lines translated lines; on failure it may hold a partial prefix
 * @param ok true only when every input line got a translation
 * @param message what to tell the user when [ok] is false
 */
data class TranslationResult(
    val lines: List<String> = emptyList(),
    val ok: Boolean = false,
    val message: String? = null
)
