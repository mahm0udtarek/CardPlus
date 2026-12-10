// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// Which word a finger is on, for a plain TextView. The reviewer asks its page instead; this is
// for the quiz screen, which builds ordinary TextViews.
package com.ichi2.anki.english

import android.widget.TextView

object WordUnderTap {
    /** The word at ([x], [y]) inside [textView], cleaned, or null when the point is not on one. */
    fun wordAt(
        textView: TextView,
        x: Float,
        y: Float,
    ): String? {
        val layout = textView.layout ?: return null
        val text = textView.text ?: return null
        if (text.isEmpty()) return null
        val line = layout.getLineForVertical(y.toInt())
        if (line < 0 || line >= layout.lineCount) return null
        val offset = layout.getOffsetForHorizontal(line, x)
        if (offset < 0 || offset > text.length) return null
        var start = offset
        var end = offset
        while (start > 0 && isWordChar(text[start - 1])) start--
        while (end < text.length && isWordChar(text[end])) end++
        if (start == end) return null
        return EnglishDictionaryRepository.clean(text.subSequence(start, end).toString()).takeIf { it.isNotEmpty() }
    }

    private fun isWordChar(ch: Char): Boolean = ch.isLetter() || ch == '\'' || ch == '-' || ch == '\u2019'
}
