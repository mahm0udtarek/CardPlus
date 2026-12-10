// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// Turns a looked-up word into a saved CardPlus English note.
package com.ichi2.anki.english

import com.ichi2.anki.libanki.Collection
import com.ichi2.anki.libanki.Note
import com.ichi2.anki.libanki.NotetypeJson

object EnglishNoteWriter {
    /** Where a word goes unless the user picked another deck. */
    const val DEFAULT_DECK = "English Vocabulary"

    /** Saves [entry] into [deckName], creating the deck and the note type when they are missing. */
    fun save(
        col: Collection,
        entry: WordEntry,
        deckName: String,
    ): String {
        val name = deckName.ifBlank { DEFAULT_DECK }
        val notetype = EnglishNoteType.ensure(col).notetype
        val deckId = col.decks.id(name)
        val note = col.newNote(notetype)
        fill(note, notetype, entry)
        CefrTags.tagFor(entry.cefr)?.let { note.setTagsFromStr(col, it) }
        col.addNote(note, deckId)
        return name
    }

    /** Writes the entry into a fresh note. Fields with nothing to say are left empty. */
    fun fill(
        note: Note,
        notetype: NotetypeJson,
        entry: WordEntry,
    ) {
        val values =
            mapOf(
                EnglishNoteType.WORD to entry.word,
                EnglishNoteType.IPA to entry.ipa,
                EnglishNoteType.PART_OF_SPEECH to entry.partOfSpeech,
                EnglishNoteType.DEFINITION to entry.definition,
                EnglishNoteType.EXAMPLES to entry.examplesText,
                EnglishNoteType.SYNONYMS to entry.synonymsText,
                EnglishNoteType.TRANSLATION to entry.translation,
                EnglishNoteType.CEFR to entry.cefr,
            )
        for ((field, value) in values) {
            val index = EnglishNoteType.fieldIndex(notetype, field)
            if (index >= 0 && value.isNotEmpty()) {
                note.setField(index, value)
            }
        }
    }
}
