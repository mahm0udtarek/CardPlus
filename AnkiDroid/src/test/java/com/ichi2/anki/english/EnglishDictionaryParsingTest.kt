// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.english

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The parsers are pure functions over a response body, so they can be pinned without a network.
 * The api.dictionaryapi.dev body below follows that API's documented array shape; the Wiktionary
 * body is trimmed from a live response.
 */
class EnglishDictionaryParsingTest {
    private val dictionaryApiBody =
        """
        [
          {
            "word": "bank",
            "phonetic": "/bæŋk/",
            "phonetics": [{"text": "/bæŋk/"}, {"text": "/beɪŋk/"}],
            "meanings": [
              {
                "partOfSpeech": "noun",
                "definitions": [
                  {"definition": "A financial institution.", "example": "I put the money in the bank.", "synonyms": ["institution"]},
                  {"definition": "The side of a river.", "example": "We sat on the bank."},
                  {"definition": "A third sense that should be dropped."}
                ],
                "synonyms": ["depository"]
              },
              {
                "partOfSpeech": "verb",
                "definitions": [{"definition": "To tilt an aircraft."}]
              }
            ]
          }
        ]
        """.trimIndent()

    private val wiktionaryBody =
        """
        {
          "en": [
            {
              "partOfSpeech": "Symbol",
              "language": "English",
              "definitions": [{"definition": "<span class=\"usage-label-sense\"></span>"}]
            },
            {
              "partOfSpeech": "Noun",
              "language": "English",
              "definitions": [
                {
                  "definition": "An <a rel=\"mw:WikiLink\" href=\"/wiki/institution\">institution</a> where one can place and borrow <a href=\"/wiki/money\">money</a>.",
                  "parsedExamples": [{"example": "I went to the <b>bank</b><span typeof=\"mw:Entity\">.</span>"}]
                },
                {"definition": "The edge of a river &amp; similar water."},
                {"definition": "A third sense that should be dropped."}
              ]
            }
          ]
        }
        """.trimIndent()

    @Test
    fun `cleans a tapped word`() {
        assertEquals("bank", EnglishDictionaryRepository.clean("  bank.  "))
        assertEquals("bank", EnglishDictionaryRepository.clean("\"bank\""))
        assertEquals("give up", EnglishDictionaryRepository.clean("give   up"))
        assertEquals("well-known", EnglishDictionaryRepository.clean("well-known"))
        assertEquals("", EnglishDictionaryRepository.clean(null))
        assertEquals("", EnglishDictionaryRepository.clean(" ... "))
    }

    @Test
    fun `parses the dictionary api entry`() {
        val entry = assertNotNull(EnglishDictionaryRepository.parseDictionaryApi("bank", dictionaryApiBody))

        assertEquals("bank", entry.word)
        assertEquals("/bæŋk/", entry.ipa)
        assertEquals("noun", entry.partOfSpeech, "the first meaning wins")
        assertEquals(listOf("A financial institution.", "The side of a river."), entry.definitions)
        assertEquals(listOf("I put the money in the bank.", "We sat on the bank."), entry.examples)
        assertTrue(entry.synonyms.containsAll(listOf("institution", "depository")), "both levels contribute: ${entry.synonyms}")
        assertEquals("dictionaryapi.dev", entry.source)
        assertTrue(entry.translation.isEmpty(), "the dictionary never translates")
    }

    @Test
    fun `a bad dictionary body is not an entry`() {
        assertNull(EnglishDictionaryRepository.parseDictionaryApi("bank", "[]"))
        assertNull(EnglishDictionaryRepository.parseDictionaryApi("bank", "<html>nope</html>"))
        assertNull(EnglishDictionaryRepository.parseDictionaryApi("bank", "[{\"word\":\"bank\"}]"))
    }

    @Test
    fun `parses the wiktionary entry and skips the symbol group`() {
        val entry = assertNotNull(EnglishDictionaryRepository.parseWiktionary("bank", wiktionaryBody))

        assertEquals("Noun", entry.partOfSpeech)
        assertEquals(2, entry.definitions.size, "capped at two: ${entry.definitions}")
        assertEquals("An institution where one can place and borrow money.", entry.definitions[0])
        assertEquals("The edge of a river & similar water.", entry.definitions[1])
        assertEquals(listOf("I went to the bank."), entry.examples)
        assertEquals("Wiktionary", entry.source)
        assertTrue(entry.ipa.isEmpty(), "wiktionary does not carry the IPA here")
    }

    @Test
    fun `a wiktionary body without a learner part of speech is not an entry`() {
        val body = "{\"en\":[{\"partOfSpeech\":\"Symbol\",\"definitions\":[{\"definition\":\"x\"}]}]}"
        assertNull(EnglishDictionaryRepository.parseWiktionary("x", body))
        assertNull(EnglishDictionaryRepository.parseWiktionary("x", "{}"))
    }

    @Test
    fun `strips markup and entities`() {
        assertEquals("a & b < c", EnglishDictionaryRepository.stripHtml("a &amp; b &lt; c"))
        assertEquals("it's fine", EnglishDictionaryRepository.stripHtml("it&#39;s fine"))
        assertEquals("it's fine", EnglishDictionaryRepository.stripHtml("it&#x27;s fine"))
        assertEquals("a b", EnglishDictionaryRepository.stripHtml("a <i> b"), "tags go, runs of space collapse")
        assertEquals("plain", EnglishDictionaryRepository.stripHtml("<b>plain</b>"))
    }
}
