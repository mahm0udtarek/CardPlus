// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.english

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EnglishAutoFillTest {
    private val names = EnglishNoteType.fields

    private val entry =
        WordEntry(
            word = "bank",
            ipa = "/bæŋk/",
            partOfSpeech = "noun",
            definitions = listOf("A financial institution.", "The side of a river."),
            examples = listOf("I put the money in the bank.", "We sat on the bank."),
            synonyms = listOf("depository", "institution"),
            translation = "بنك",
            cefr = "A2",
        )

    private fun values(
        word: String = "bank",
        ipa: String = "",
        definition: String = "",
        translation: String = "",
    ): List<String> = listOf(word, ipa, "", definition, "", "", translation, "")

    @Test
    fun `fills every empty field`() {
        val fills = EnglishAutoFill.plan(entry, names, values())

        assertEquals(
            listOf("IPA", "PartOfSpeech", "Definition", "Examples", "Synonyms", "Translation", "CEFR"),
            fills.map { it.field },
        )
        assertTrue(EnglishAutoFill.replacing(fills).isEmpty(), "nothing was typed, so nothing is replaced")
        assertEquals("A financial institution.", fills.first { it.field == "Definition" }.value)
        assertEquals("I put the money in the bank.\nWe sat on the bank.", fills.first { it.field == "Examples" }.value)
        assertEquals("بنك", fills.first { it.field == "Translation" }.value)
        assertEquals(7, fills.first { it.field == "CEFR" }.index, "indices follow the note type")
    }

    @Test
    fun `keeps what the user typed out of the safe set`() {
        val fills = EnglishAutoFill.plan(entry, names, values(ipa = "/my own/", translation = "مصرف"))

        val replacing = EnglishAutoFill.replacing(fills)
        assertEquals(listOf("IPA", "Translation"), replacing.map { it.field })
        assertEquals("/my own/", replacing.first { it.field == "IPA" }.replaces)
        assertTrue(EnglishAutoFill.safe(fills).none { it.field == "IPA" }, "the typed IPA is not in the safe set")
    }

    @Test
    fun `leaves the word field alone and skips fields with nothing to add`() {
        val bare = WordEntry(word = "bank", definitions = listOf("A financial institution."))
        val fills = EnglishAutoFill.plan(bare, names, values())

        assertEquals(listOf("Definition"), fills.map { it.field })
        assertTrue(fills.none { it.field == "Word" }, "the word is already there")
    }

    @Test
    fun `an entry that matches the field adds nothing`() {
        val fills = EnglishAutoFill.plan(entry, names, values(ipa = "/bæŋk/"))

        assertTrue(fills.none { it.field == "IPA" }, "same value, nothing to do")
    }

    @Test
    fun `formats a basic note answer`() {
        assertEquals(
            "<b>bank</b> /bæŋk/ (noun)<br>A financial institution.<br><i>I put the money in the bank.</i>",
            EnglishAutoFill.basicBack(entry),
        )
        val bare = WordEntry(word = "run")
        assertEquals("<b>run</b>", EnglishAutoFill.basicBack(bare), "nothing to add means nothing added")
    }

    @Test
    fun `a note type with fewer fields than the entry does not crash`() {
        val fills = EnglishAutoFill.plan(entry, listOf("Word", "Definition"), values())

        assertEquals(listOf("Definition"), fills.map { it.field })
    }
}
