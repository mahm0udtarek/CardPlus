// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.english

import com.ichi2.anki.libanki.Note
import com.ichi2.testutils.JvmTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CefrProgressTest : JvmTest() {
    private fun addWord(
        word: String,
        cefr: String,
    ): Note {
        val notetype = EnglishNoteType.ensure(col).notetype
        val note = col.newNote(notetype)
        note.setField(EnglishNoteType.fieldIndex(notetype, EnglishNoteType.WORD), word)
        note.setField(EnglishNoteType.fieldIndex(notetype, EnglishNoteType.CEFR), cefr)
        CefrTags.tagFor(cefr)?.let { note.setTagsFromStr(col, it) }
        col.addNote(note, col.decks.selected())
        return note
    }

    @Test
    fun `counts new cards as still being learned`() {
        addWord("bank", "B2")
        addWord("run", "B2")
        addWord("apple", "A1")

        val progress = CefrProgressQuery.load(col)

        assertEquals(3, progress.total)
        assertEquals(3, progress.learning, "a card that has never been reviewed is not mastered")
        assertEquals(0, progress.mastered)
        val b2 = progress.levels.first { it.level == CefrTags.Level.B2 }
        assertEquals(2, b2.total)
        assertEquals(0, b2.percentMastered)
        assertTrue(progress.levels.first { it.level == CefrTags.Level.C1 }.isEmpty)
    }

    @Test
    fun `a level with no cards does not divide by zero`() {
        val progress = CefrProgressQuery.load(col)

        assertTrue(progress.isEmpty)
        assertEquals(0, progress.total)
        assertEquals(0, progress.levels.first().percentMastered)
        assertEquals(6, progress.levels.size, "every level is listed even when empty")
    }

    @Test
    fun `mastered share rounds down`() {
        val level = CefrLevelProgress(CefrTags.Level.B1, total = 3, learning = 1, mastered = 2)

        assertEquals(66, level.percentMastered)
        assertEquals(CefrProgress.MASTERED_DAYS, 21, "three weeks is the mastered threshold")
    }
}
