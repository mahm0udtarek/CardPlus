// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.english

import com.ichi2.testutils.JvmTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EnglishNoteWriterTest : JvmTest() {
    private val entry =
        WordEntry(
            word = "bank",
            ipa = "/bæŋk/",
            partOfSpeech = "noun",
            definitions = listOf("A financial institution."),
            examples = listOf("I put the money in the bank."),
            synonyms = listOf("depository"),
            translation = "بنك",
            cefr = "A2",
        )

    @Test
    fun `saves the word into the deck and tags it`() {
        val deck = EnglishNoteWriter.save(col, entry, EnglishNoteWriter.DEFAULT_DECK)

        assertEquals("English Vocabulary", deck)
        val notetype = requireNotNull(EnglishNoteType.find(col))
        val notes = col.findNotes("tag:cefr::A2")
        assertEquals(1, notes.size, "the CEFR tag follows the note")
        val note = col.getNote(notes.first())
        assertEquals(EnglishNoteType.NAME, note.notetype.name)
        assertEquals(
            listOf("bank", "/bæŋk/", "noun", "A financial institution.", "I put the money in the bank.", "depository", "بنك", "A2"),
            note.fields,
        )
        assertEquals(1, col.decks.allNamesAndIds().count { it.name == "English Vocabulary" }, "one deck, not a new one each time")
        assertTrue(notetype.fields.isNotEmpty())
    }

    @Test
    fun `saving twice reuses the deck and the note type`() {
        EnglishNoteWriter.save(col, entry, "My Words")
        EnglishNoteWriter.save(col, entry.copy(word = "run"), "My Words")

        assertEquals(2, col.findNotes("tag:cefr::A2").size)
        assertEquals(1, col.decks.allNamesAndIds().count { it.name == "My Words" })
        assertEquals(1, col.notetypes.all().count { it.name == EnglishNoteType.NAME })
    }

    @Test
    fun `an empty deck name falls back to the default deck`() {
        val deck = EnglishNoteWriter.save(col, entry, "  ")

        assertEquals(EnglishNoteWriter.DEFAULT_DECK, deck)
    }
}
