// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.english

import com.ichi2.anki.libanki.Note
import com.ichi2.testutils.JvmTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EnglishNoteTypeTest : JvmTest() {
    @Test
    fun `creates the note type with the eight fields in order`() {
        val provision = EnglishNoteType.ensure(col)

        assertTrue(provision.created)
        assertTrue(provision.matches)
        assertEquals(
            listOf("Word", "IPA", "PartOfSpeech", "Definition", "Examples", "Synonyms", "Translation", "CEFR"),
            EnglishNoteType.fieldNames(provision.notetype),
        )
        assertEquals(0, provision.notetype.sortf, "Word is the sort field")
        assertEquals(1, provision.notetype.templates.size, "one card")
        assertTrue(
            provision.notetype.templates[0]
                .qfmt
                .contains("{{Word}}"),
        )
        assertTrue(provision.notetype.css.contains("#131F33"), "night surface is part of the styling")
        assertTrue(provision.notetype.css.contains("#2DD4BF"), "teal accent is part of the styling")
    }

    @Test
    fun `asking twice reuses the note type it made`() {
        val first = EnglishNoteType.ensure(col)
        val second = EnglishNoteType.ensure(col)

        assertFalse(second.created)
        assertEquals(first.notetype.id, second.notetype.id)
        assertEquals(1, col.notetypes.allNamesAndIds().count { it.name == EnglishNoteType.NAME })
    }

    @Test
    fun `an existing note type with other fields is left alone`() {
        addStandardNoteType(EnglishNoteType.NAME, arrayOf("Front", "Back"), "{{Front}}", "{{Back}}")

        val provision = EnglishNoteType.ensure(col)

        assertFalse(provision.created)
        assertFalse(provision.matches)
        assertEquals(listOf("Front", "Back"), provision.mismatchedFields)
        assertEquals(
            listOf("Front", "Back"),
            EnglishNoteType.fieldNames(provision.notetype),
            "the note type the user has is not rewritten",
        )
    }

    @Test
    fun `no other note type is created or changed`() {
        val before =
            col.notetypes
                .allNamesAndIds()
                .map { it.name }
                .toSet()

        EnglishNoteType.ensure(col)

        val after =
            col.notetypes
                .allNamesAndIds()
                .map { it.name }
                .toSet()
        assertEquals(before + EnglishNoteType.NAME, after)
    }

    @Test
    fun `a level in the field becomes the cefr tag`() {
        val note = englishNote(cefr = "B2")
        val tags = mutableListOf<String>()

        assertTrue(CefrTags.sync(note, tags))
        assertEquals(listOf("cefr::B2"), tags)
    }

    @Test
    fun `the level is read however it is written`() {
        assertEquals(CefrTags.Level.C1, CefrTags.Level.from("c1"))
        assertEquals(CefrTags.Level.A2, CefrTags.Level.from(" A2 "))
        assertEquals(CefrTags.Level.B1, CefrTags.Level.from("B1 (intermediate)"))
        assertNull(CefrTags.Level.from(""))
        assertNull(CefrTags.Level.from("Z9"))
    }

    @Test
    fun `changing the level replaces the old tag and keeps the other tags`() {
        val note = englishNote(cefr = "C1")
        val tags = mutableListOf("cefr::A1", "chapter::3")

        assertTrue(CefrTags.sync(note, tags))
        assertEquals(listOf("chapter::3", "cefr::C1"), tags)
    }

    @Test
    fun `an empty level drops the tag`() {
        val note = englishNote(cefr = "")
        val tags = mutableListOf("cefr::A1")

        assertTrue(CefrTags.sync(note, tags))
        assertTrue(tags.isEmpty())
    }

    @Test
    fun `a note of another note type keeps its tags`() {
        val note = addBasicNote("front", "back")
        val tags = mutableListOf("cefr::A1")

        assertFalse(CefrTags.sync(note, tags))
        assertEquals(listOf("cefr::A1"), tags)
    }

    private fun englishNote(cefr: String): Note {
        EnglishNoteType.ensure(col)
        val notetype = requireNotNull(col.notetypes.byName(EnglishNoteType.NAME))
        return col.newNote(notetype).apply {
            setField(EnglishNoteType.fields.indexOf(EnglishNoteType.WORD), "bank")
            setField(EnglishNoteType.fields.indexOf(EnglishNoteType.CEFR), cefr)
        }
    }
}
