// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// Keeps a CardPlus English note's cefr::A1 .. cefr::C2 tag in step with its CEFR field, so the
// level can be filtered in the deck list, the card browser and quiz mode like any other tag.
package com.ichi2.anki.english

import com.ichi2.anki.libanki.Note

object CefrTags {
    const val PREFIX = "cefr::"

    enum class Level(
        val id: String,
    ) {
        A1("A1"),
        A2("A2"),
        B1("B1"),
        B2("B2"),
        C1("C1"),
        C2("C2"),
        ;

        val tag: String get() = PREFIX + id

        companion object {
            private val PATTERN = Regex("(?i)\\b(A1|A2|B1|B2|C1|C2)\\b")

            /** The level named anywhere in [raw], so "b2" and "B2 (upper intermediate)" both work. */
            fun from(raw: String?): Level? {
                val found = PATTERN.find(raw ?: return null) ?: return null
                return entries.firstOrNull { it.id.equals(found.value, ignoreCase = true) }
            }
        }
    }

    fun tagFor(raw: String?): String? = Level.from(raw)?.tag

    fun isCefrTag(tag: String): Boolean = tag.startsWith(PREFIX, ignoreCase = true)

    /**
     * Makes [tags] carry exactly the level in [note]'s CEFR field, dropping any other cefr tag.
     * Notes of another note type, and notes with an empty or unrecognised CEFR value, are left
     * alone. Returns true when [tags] changed.
     */
    fun sync(
        note: Note,
        tags: MutableList<String>,
    ): Boolean {
        if (!note.notetype.name.equals(EnglishNoteType.NAME, ignoreCase = true)) return false
        val index = EnglishNoteType.fieldIndex(note.notetype, EnglishNoteType.CEFR)
        if (index < 0) return false
        val wanted = tagFor(note.fields.getOrNull(index))
        val before = tags.toList()
        tags.removeAll { isCefrTag(it) }
        if (wanted != null && tags.none { it.equals(wanted, ignoreCase = true) }) {
            tags.add(wanted)
        }
        return tags != before
    }
}
