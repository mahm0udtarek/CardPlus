// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// Finds the word under a tap in the reviewer's WebView, and offers a Look up item on the text
// selection menu. Nothing here decides when to look up; the viewer owns that.
package com.ichi2.anki.english

import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.WebView
import timber.log.Timber

object ReviewerWordLookup {
    /** Longest string that is still a word: guards against a selection of a whole paragraph. */
    private const val MAX_WORD_LENGTH = 40

    /**
     * JavaScript that returns the word under ([x], [y]) in the card, or an empty string when the
     * point is not on text. Runs in the card's own document, so it sees whatever the template
     * rendered. Never throws: a broken card must not break the reviewer.
     */
    fun script(
        x: Float,
        y: Float,
    ): String =
        """
        (function () {
          try {
            var x = $x;
            var y = $y;
            if (!document.elementFromPoint(x, y)) { return ""; }
            if (!document.caretRangeFromPoint) { return ""; }
            var range = document.caretRangeFromPoint(x, y);
            if (!range || !range.startContainer || range.startContainer.nodeType !== 3) { return ""; }
            var text = range.startContainer.nodeValue || "";
            var isWordChar = function (ch) { return /[A-Za-z'\u2019-]/.test(ch); };
            var start = range.startOffset;
            var end = range.startOffset;
            while (start > 0 && isWordChar(text.charAt(start - 1))) { start--; }
            while (end < text.length && isWordChar(text.charAt(end))) { end++; }
            return text.substring(start, end);
          } catch (e) {
            return "";
          }
        })()
        """.trimIndent()

    /** Reads what [evaluateJavascript] handed back: a JSON string, or "null" when nothing was found. */
    fun parse(json: String?): String? {
        if (json.isNullOrBlank() || json.trim() == "null") return null
        val raw = json.trim().removeSurrounding("\"").replace("\\\"", "\"")
        val word = EnglishDictionaryRepository.clean(raw)
        if (word.isEmpty() || word.length > MAX_WORD_LENGTH) return null
        if (word.none { it.isLetter() }) return null
        return word
    }

    /**
     * Installs [selectionCallback] on [webView]. The setter is called reflectively because the
     * Kotlin compiler on this SDK does not expose WebView.setCustomSelectionActionModeCallback as
     * a callable member, and a missing selection menu is a lost feature, not a broken reviewer.
     */
    fun attachSelectionMenu(
        webView: WebView,
        title: String,
        onWord: (String) -> Unit,
    ) {
        try {
            WebView::class
                .java
                .getMethod("setCustomSelectionActionModeCallback", ActionMode.Callback::class.java)
                .invoke(webView, selectionCallback(webView, title, onWord))
        } catch (e: Exception) {
            // A stable tag so a bug report shows this line: the reviewer keeps working without
            // the selection item, and the answer-side tap path is unaffected.
            Timber.tag(TAG).w(e, "could not add the Look up item to the selection menu")
        }
    }

    /**
     * Adds "Look up" to the WebView's text selection menu. Long press is the path that cannot
     * collide with the reveal tap or the swipe gestures, so it works on both sides of the card.
     * The selected text is read from the page itself, because the selection menu does not carry it.
     */
    fun selectionCallback(
        webView: WebView,
        title: String,
        onWord: (String) -> Unit,
    ): ActionMode.Callback {
        val itemId = View.generateViewId()
        return object : ActionMode.Callback {
            override fun onCreateActionMode(
                mode: ActionMode,
                menu: Menu,
            ): Boolean = true

            override fun onPrepareActionMode(
                mode: ActionMode,
                menu: Menu,
            ): Boolean {
                if (menu.findItem(itemId) != null) return false
                menu.add(Menu.NONE, itemId, 100, title)
                return true
            }

            override fun onActionItemClicked(
                mode: ActionMode,
                item: MenuItem,
            ): Boolean {
                if (item.itemId != itemId) return false
                mode.finish()
                webView.evaluateJavascript("(function(){try{return String(window.getSelection());}catch(e){return \"\";}})()") { result ->
                    parse(result)?.let(onWord)
                }
                return true
            }

            override fun onDestroyActionMode(mode: ActionMode) {
                // nothing to release
            }
        }
    }

    private const val TAG = "CardPlusLookup"
}
