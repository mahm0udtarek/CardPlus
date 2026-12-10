// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// Turns a looked-up word into the values for a CardPlus English note, and decides which of them
// would replace text the user already typed.
package com.ichi2.anki.english

/** One field to write: [index] in the note, [value] to put there, [replaces] when it was not empty. */
data class FieldFill(
    val index: Int,
    val field: String,
    val value: String,
    val replaces: String,
)

object EnglishAutoFill {
    /**
     * Builds the fills for [entry] against the note's [fieldNames] and their [current] values.
     * Fields that are already filled are returned with [FieldFill.replaces] set, so the caller can
     * ask before overwriting; fields with nothing to add are left out entirely.
     */
    fun plan(
        entry: WordEntry,
        fieldNames: List<String>,
        current: List<String>,
    ): List<FieldFill> {
        val values =
            mapOf(
                EnglishNoteType.IPA to entry.ipa,
                EnglishNoteType.PART_OF_SPEECH to entry.partOfSpeech,
                EnglishNoteType.DEFINITION to entry.definition,
                EnglishNoteType.EXAMPLES to entry.examplesText,
                EnglishNoteType.SYNONYMS to entry.synonymsText,
                EnglishNoteType.TRANSLATION to entry.translation,
                EnglishNoteType.CEFR to entry.cefr,
            )
        val fills = ArrayList<FieldFill>()
        for ((i, name) in fieldNames.withIndex()) {
            val value = values[name]?.trim().orEmpty()
            if (value.isEmpty()) continue
            val before = current.getOrNull(i).orEmpty().trim()
            if (before == value) continue
            fills.add(FieldFill(i, name, value, if (before.isEmpty()) "" else before))
        }
        return fills
    }

    /** The fills that can go in without asking, because the field was empty. */
    fun safe(fills: List<FieldFill>): List<FieldFill> = fills.filter { it.replaces.isEmpty() }

    /** The fills that would replace something the user typed. */
    fun replacing(fills: List<FieldFill>): List<FieldFill> = fills.filter { it.replaces.isNotEmpty() }

    /**
     * The answer side of a Basic note: the word with its IPA and part of speech, the definition,
     * then one example. Empty when the lookup found nothing worth showing.
     */
    fun basicBack(entry: WordEntry): String {
        val head = StringBuilder()
        head.append("<b>").append(entry.word).append("</b>")
        if (entry.ipa.isNotEmpty()) head.append(" ").append(entry.ipa)
        if (entry.partOfSpeech.isNotEmpty()) head.append(" (").append(entry.partOfSpeech).append(")")
        val parts = ArrayList<String>()
        parts.add(head.toString())
        if (entry.definition.isNotEmpty()) parts.add(entry.definition)
        entry.examples.firstOrNull()?.let { parts.add("<i>$it</i>") }
        return parts.joinToString("<br>")
    }
}
