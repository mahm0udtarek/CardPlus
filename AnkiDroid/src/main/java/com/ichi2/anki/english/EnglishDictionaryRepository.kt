// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// Looks an English word up: a free dictionary first, then the user's own AI provider for the
// fields a dictionary cannot give (translation, CEFR level). Nothing here touches the collection;
// callers decide what to do with the result.
package com.ichi2.anki.english

import android.content.Context
import android.util.LruCache
import androidx.core.content.edit
import com.ichi2.anki.aigen.AiClient
import com.ichi2.anki.aigen.AiException
import com.ichi2.anki.aigen.AiSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** One word, ready to go into a CardPlus English note. */
data class WordEntry(
    val word: String,
    val ipa: String = "",
    val partOfSpeech: String = "",
    val definitions: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val translation: String = "",
    val cefr: String = "",
    /** Where the definition came from: a dictionary name, or "AI" when only the provider had it. */
    val source: String = "",
) {
    val definition: String get() = definitions.firstOrNull().orEmpty()

    /** Examples joined for the Examples field, one per line. */
    val examplesText: String get() = examples.joinToString("\n")

    /** Synonyms as a comma separated line. */
    val synonymsText: String get() = synonyms.joinToString(", ")

    val isEmpty: Boolean get() = definitions.isEmpty() && translation.isEmpty()
}

sealed interface LookupResult {
    data class Found(
        val entry: WordEntry,
    ) : LookupResult

    /** The word was not found anywhere. [aiConfigured] says whether enrichment could still help. */
    data class NotFound(
        val word: String,
        val aiConfigured: Boolean,
    ) : LookupResult
}

/**
 * Two tiers: a free dictionary that needs no setup, then the AI provider the user configured for
 * the study generator, which fills the translation, the CEFR level and, if needed, the rest.
 */
class EnglishDictionaryRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val settings by lazy { AiSettings(appContext) }
    private val http by lazy {
        OkHttpClient
            .Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
    private val cache = LruCache<String, WordEntry>(CACHE_SIZE)

    fun aiConfigured(): Boolean = settings.isReady()

    /**
     * Looks [word] up. Multi word phrases go straight to AI when one is configured, because the
     * free dictionaries only know single words. Safe to call from a coroutine on any dispatcher.
     */
    suspend fun lookup(
        word: String,
        useAi: Boolean = true,
    ): LookupResult {
        val clean = clean(word)
        if (clean.isEmpty()) return LookupResult.NotFound(clean, aiConfigured())
        cache.get(clean.lowercase())?.let { return LookupResult.Found(it) }
        val wantsAi = useAi && aiConfigured()
        val phrase = clean.contains(' ')

        var entry = if (phrase) null else fromDictionary(clean)
        if (entry == null && wantsAi) {
            entry = fromAi(clean)
        }
        if (entry == null) return LookupResult.NotFound(clean, aiConfigured())
        if (wantsAi && entry.translation.isEmpty()) {
            entry = fromAi(clean, entry) ?: entry
        }
        cache.put(clean.lowercase(), entry)
        return LookupResult.Found(entry)
    }

    /** Fills only what [entry] is missing, using the AI provider. Returns it unchanged when AI is off. */
    suspend fun enrich(entry: WordEntry): WordEntry {
        if (!aiConfigured()) return entry
        val enriched = fromAi(entry.word, entry) ?: return entry
        cache.put(entry.word.lowercase(), enriched)
        return enriched
    }

    // --- dictionaries -------------------------------------------------------------------------

    private suspend fun fromDictionary(word: String): WordEntry? {
        dictionaryApi(word)?.let { return it }
        return wiktionary(word)
    }

    /** api.dictionaryapi.dev: the richest source (IPA, examples, synonyms) when it answers. */
    private suspend fun dictionaryApi(word: String): WordEntry? {
        val body = getWithRetry("$DICTIONARY_API/${URLEncoder.encode(word, "UTF-8")}") ?: return null
        return parseDictionaryApi(word, body)
    }

    /** en.wiktionary.org REST: no key, and it answers where the other one is blocked. */
    private suspend fun wiktionary(word: String): WordEntry? {
        val url = "$WIKTIONARY_API/${URLEncoder.encode(word.replace(' ', '_'), "UTF-8")}"
        val body = getWithRetry(url, WIKTIONARY_UA) ?: return null
        return parseWiktionary(word, body)
    }

    /** One retry after [RETRY_DELAY_MS] on a server error or a dropped connection. */
    private suspend fun getWithRetry(
        url: String,
        userAgent: String = DEFAULT_UA,
    ): String? {
        repeat(2) { attempt ->
            if (attempt > 0) delay(RETRY_DELAY_MS)
            val body =
                try {
                    fetch(url, userAgent)
                } catch (e: IOException) {
                    return@repeat
                }
            if (body != null) return body
        }
        return null
    }

    private suspend fun fetch(
        url: String,
        userAgent: String,
    ): String? =
        withContext(Dispatchers.IO) {
            http
                .newCall(
                    Request
                        .Builder()
                        .url(url)
                        .header("Accept", "application/json")
                        .header("User-Agent", userAgent)
                        .build(),
                ).execute()
                .use { response -> if (response.isSuccessful) response.body.string() else null }
        }

    // --- AI -----------------------------------------------------------------------------------

    /** Asks the configured provider for what a dictionary cannot give. Null on any failure. */
    private suspend fun fromAi(
        word: String,
        base: WordEntry? = null,
    ): WordEntry? {
        val client = AiClient(settings.config())
        val reply =
            try {
                client.complete(
                    system = SYSTEM,
                    user = userPrompt(word, nativeLanguage(), base),
                    jsonMode = true,
                    retries = 1,
                )
            } catch (e: AiException) {
                return null
            } catch (e: IOException) {
                return null
            }
        val json = extractJson(reply.text) ?: return null
        val examples = strings(json.optJSONArray("examples"))
        val synonyms = strings(json.optJSONArray("synonyms"))
        val definitions =
            base?.definitions.orEmpty().ifEmpty {
                listOfNotNull(json.optString("definition").trim().takeIf { it.isNotEmpty() })
            }
        val entry =
            WordEntry(
                word = word,
                ipa = base?.ipa.orEmpty().ifEmpty { json.optString("ipa").trim() },
                partOfSpeech = base?.partOfSpeech.orEmpty().ifEmpty { json.optString("partOfSpeech").trim() },
                definitions = definitions,
                examples = base?.examples.orEmpty().ifEmpty { examples },
                synonyms = base?.synonyms.orEmpty().ifEmpty { synonyms },
                translation = json.optString("translation").trim(),
                cefr =
                    CefrTags.Level
                        .from(json.optString("cefr"))
                        ?.id
                        .orEmpty(),
                source = base?.source?.ifEmpty { "AI" } ?: "AI",
            )
        return entry.takeUnless { it.isEmpty }
    }

    private fun strings(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until array.length()) {
            array
                .optString(i)
                .trim()
                .takeIf { it.isNotEmpty() }
                ?.let { out.add(it) }
        }
        return out
    }

    private fun extractJson(text: String): JSONObject? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            JSONObject(text.substring(start, end + 1))
        } catch (e: Exception) {
            null
        }
    }

    // --- settings -----------------------------------------------------------------------------

    /** The language the translation goes into. Defaults to Arabic, as the spec asks. */
    fun nativeLanguage(): String =
        appContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(PREF_LANGUAGE, null)
            ?: DEFAULT_LANGUAGE

    fun setNativeLanguage(language: String) {
        appContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putString(PREF_LANGUAGE, language) }
        cache.evictAll()
    }

    companion object {
        private const val DICTIONARY_API = "https://api.dictionaryapi.dev/api/v2/entries/en"
        private const val WIKTIONARY_API = "https://en.wiktionary.org/api/rest_v1/page/definition"
        private const val WIKTIONARY_UA = "CardPlus/1.0 (AnkiDroid fork; English learner dictionary)"
        private const val DEFAULT_UA = "CardPlus/1.0 (AnkiDroid fork)"
        private const val CACHE_SIZE = 64
        private const val RETRY_DELAY_MS = 700L
        private const val MAX_DEFINITIONS = 2
        private const val MAX_EXAMPLES = 2
        private const val MAX_SYNONYMS = 6
        private const val PREFS = "cardplus_english"
        private const val PREF_LANGUAGE = "native_language"
        const val DEFAULT_LANGUAGE = "Arabic"

        private const val SYSTEM =
            "You are a concise English learner's dictionary. Reply with one JSON object and nothing else."

        private val TAGS = Regex("<[^>]+>")
        private val ENTITIES =
            mapOf(
                "&amp;" to "&",
                "&lt;" to "<",
                "&gt;" to ">",
                "&quot;" to "\"",
                "&#39;" to "'",
                "&#x27;" to "'",
                "&nbsp;" to " ",
            )
        private val NUMERIC_ENTITY = Regex("&#(x?)([0-9a-fA-F]+);")

        /** Parts of speech worth showing a learner; Wiktionary also has "Symbol" and "Letter". */
        private val WANTED_POS =
            setOf(
                "noun",
                "verb",
                "adjective",
                "adverb",
                "pronoun",
                "preposition",
                "conjunction",
                "interjection",
                "determiner",
                "numeral",
                "article",
            )

        private fun userPrompt(
            word: String,
            language: String,
            base: WordEntry?,
        ): String {
            val known =
                if (base == null) {
                    ""
                } else {
                    " The dictionary already has: definition \"" +
                        base.definition.take(160) +
                        "\", part of speech \"" +
                        base.partOfSpeech +
                        "\". Keep it and only fill the empty fields."
                }
            return "Word: \"$word\".$known Reply with JSON of this exact shape: " +
                "{\"translation\": \"the meaning in $language, one short line\", " +
                "\"cefr\": \"one of A1, A2, B1, B2, C1, C2\", " +
                "\"ipa\": \"IPA without slashes, empty if unsure\", " +
                "\"partOfSpeech\": \"noun, verb, adjective...\", " +
                "\"definition\": \"one clear English definition, empty if unknown\", " +
                "\"examples\": [\"two natural sentences that use the word\"], " +
                "\"synonyms\": [\"up to four single words\"]}. " +
                "No markdown, no code fences, no commentary."
        }

        /** Trims, drops surrounding punctuation, and collapses inner spaces. */
        fun clean(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return ""
            val stripped = trimmed.trim { !it.isLetterOrDigit() && it != ' ' && it != '-' && it != '\'' }
            return stripped.replace(Regex("\\s+"), " ")
        }

        /** Wiktionary hands back HTML; the note fields are plain text. */
        fun stripHtml(html: String): String {
            var text = TAGS.replace(html, "")
            text =
                NUMERIC_ENTITY.replace(text) { match ->
                    val hex = match.groupValues[1] == "x"
                    val code = match.groupValues[2].toIntOrNull(if (hex) 16 else 10)
                    if (code == null || code <= 0) match.value else String(Character.toChars(code))
                }
            for ((entity, plain) in ENTITIES) {
                text = text.replace(entity, plain)
            }
            return text.replace(Regex("\\s+"), " ").trim()
        }

        /** Parses the api.dictionaryapi.dev array. Null when it holds no usable definition. */
        fun parseDictionaryApi(
            word: String,
            body: String,
        ): WordEntry? =
            try {
                val entries = JSONArray(body)
                if (entries.length() == 0) return null
                var ipa = ""
                val pos = LinkedHashSet<String>()
                val definitions = ArrayList<String>()
                val examples = ArrayList<String>()
                val synonyms = LinkedHashSet<String>()
                for (i in 0 until entries.length()) {
                    val entry = entries.optJSONObject(i) ?: continue
                    if (ipa.isEmpty()) ipa = phonetic(entry)
                    val meanings = entry.optJSONArray("meanings") ?: JSONArray()
                    for (m in 0 until meanings.length()) {
                        val meaning = meanings.optJSONObject(m) ?: continue
                        meaning.optString("partOfSpeech").takeIf { it.isNotEmpty() }?.let { pos.add(it) }
                        addStrings(meaning.optJSONArray("synonyms"), synonyms)
                        val defs = meaning.optJSONArray("definitions") ?: JSONArray()
                        for (d in 0 until defs.length()) {
                            val def = defs.optJSONObject(d) ?: continue
                            def.optString("definition").takeIf { it.isNotEmpty() }?.let {
                                if (definitions.size < MAX_DEFINITIONS && it !in definitions) definitions.add(it.trim())
                            }
                            def.optString("example").takeIf { it.isNotEmpty() }?.let {
                                if (examples.size < MAX_EXAMPLES && it !in examples) examples.add(it.trim())
                            }
                            addStrings(def.optJSONArray("synonyms"), synonyms)
                        }
                    }
                }
                if (definitions.isEmpty()) {
                    null
                } else {
                    WordEntry(
                        word = word,
                        ipa = ipa,
                        partOfSpeech = pos.firstOrNull().orEmpty(),
                        definitions = definitions,
                        examples = examples,
                        synonyms = synonyms.take(MAX_SYNONYMS),
                        source = "dictionaryapi.dev",
                    )
                }
            } catch (e: Exception) {
                null
            }

        private fun phonetic(entry: JSONObject): String {
            entry.optString("phonetic").takeIf { it.isNotEmpty() }?.let { return it }
            val phonetics = entry.optJSONArray("phonetics") ?: return ""
            for (p in 0 until phonetics.length()) {
                phonetics
                    .optJSONObject(p)
                    ?.optString("text")
                    .orEmpty()
                    .takeIf { it.isNotEmpty() }
                    ?.let { return it }
            }
            return ""
        }

        private fun addStrings(
            array: JSONArray?,
            into: MutableSet<String>,
        ) {
            if (array == null) return
            for (i in 0 until array.length()) {
                array.optString(i).takeIf { it.isNotEmpty() }?.let { into.add(it.trim()) }
            }
        }

        /** Parses the Wiktionary REST body, keeping the learner-facing parts of speech. */
        fun parseWiktionary(
            word: String,
            body: String,
        ): WordEntry? =
            try {
                val root = JSONObject(body)
                val groups = root.optJSONArray("en") ?: return null
                var pos = ""
                val definitions = ArrayList<String>()
                val examples = ArrayList<String>()
                for (g in 0 until groups.length()) {
                    val group = groups.optJSONObject(g) ?: continue
                    val partOfSpeech = group.optString("partOfSpeech")
                    if (partOfSpeech.lowercase() !in WANTED_POS) continue
                    if (pos.isEmpty()) pos = partOfSpeech
                    val defs = group.optJSONArray("definitions") ?: JSONArray()
                    for (d in 0 until defs.length()) {
                        if (definitions.size >= MAX_DEFINITIONS) break
                        val def = defs.optJSONObject(d) ?: continue
                        val text = stripHtml(def.optString("definition"))
                        if (text.isEmpty() || text.endsWith(":")) continue
                        if (definitions.none { it == text }) definitions.add(text)
                        val parsed = def.optJSONArray("parsedExamples") ?: def.optJSONArray("examples")
                        if (parsed != null && examples.size < MAX_EXAMPLES) {
                            for (e in 0 until parsed.length()) {
                                if (examples.size >= MAX_EXAMPLES) break
                                val raw =
                                    if (parsed.optJSONObject(e) != null) {
                                        parsed.optJSONObject(e)?.optString("example").orEmpty()
                                    } else {
                                        parsed.optString(e)
                                    }
                                val text2 = stripHtml(raw)
                                if (text2.isNotEmpty() && examples.none { it == text2 }) examples.add(text2)
                            }
                        }
                    }
                }
                if (definitions.isEmpty()) {
                    null
                } else {
                    WordEntry(
                        word = word,
                        partOfSpeech = pos,
                        definitions = definitions,
                        examples = examples,
                        source = "Wiktionary",
                    )
                }
            } catch (e: Exception) {
                null
            }
    }
}
