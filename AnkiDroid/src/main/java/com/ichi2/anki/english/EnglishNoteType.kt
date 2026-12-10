// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// The built-in "CardPlus English" note type: eight fields, one card, and the
// Midnight Navy styling the rest of CardPlus uses. It is created on demand and
// never touches a note type the user already has: if a note type with this name
// exists, it is returned as it is, even when its fields differ.
package com.ichi2.anki.english

import com.ichi2.anki.libanki.Collection
import com.ichi2.anki.libanki.NotetypeJson
import com.ichi2.anki.libanki.Notetypes

object EnglishNoteType {
    const val NAME = "CardPlus English"

    const val WORD = "Word"
    const val IPA = "IPA"
    const val PART_OF_SPEECH = "PartOfSpeech"
    const val DEFINITION = "Definition"
    const val EXAMPLES = "Examples"
    const val SYNONYMS = "Synonyms"
    const val TRANSLATION = "Translation"
    const val CEFR = "CEFR"

    /** Field order of the note type. The first one is the sort field. */
    val fields = listOf(WORD, IPA, PART_OF_SPEECH, DEFINITION, EXAMPLES, SYNONYMS, TRANSLATION, CEFR)

    /**
     * What [ensure] found or made.
     *
     * [mismatchedFields] is the field list of an existing note type whose fields differ from
     * [fields]. Such a note type is never rewritten, so the caller can tell the user instead.
     */
    data class Provision(
        val notetype: NotetypeJson,
        val created: Boolean,
        val mismatchedFields: List<String> = emptyList(),
    ) {
        val matches: Boolean get() = mismatchedFields.isEmpty()
    }

    fun find(col: Collection): NotetypeJson? = col.notetypes.byName(NAME)

    /**
     * Returns the note type, creating it when it does not exist yet.
     *
     * Safe to call from any screen: creating the note type is the only write, and only when the
     * name is free.
     */
    fun ensure(col: Collection): Provision {
        find(col)?.let { existing ->
            val names = fieldNames(existing)
            return Provision(existing, created = false, mismatchedFields = if (names == fields) emptyList() else names)
        }
        val notetype = build(col)
        col.notetypes.add(notetype)
        return Provision(notetype, created = true)
    }

    fun fieldNames(notetype: NotetypeJson): List<String> = notetype.fields.map { it.name }

    /** Index of [name] in [notetype], or -1. */
    fun fieldIndex(
        notetype: NotetypeJson,
        name: String,
    ): Int = fieldNames(notetype).indexOfFirst { it.equals(name, ignoreCase = true) }

    private fun build(col: Collection): NotetypeJson {
        val notetype = col.notetypes.new(NAME)
        for (name in fields) {
            col.notetypes.addFieldLegacy(notetype, col.notetypes.newField(name))
        }
        notetype.sortf = 0
        notetype.css = CSS
        val template =
            Notetypes.newTemplate("Card 1").apply {
                qfmt = QUESTION
                afmt = ANSWER
            }
        col.notetypes.addTemplate(notetype, template)
        return notetype
    }

    private val QUESTION =
        """
        <div class="cp-front">
          <div class="cp-badge">{{CEFR}}</div>
          <div class="cp-word">{{Word}}</div>
          <div class="cp-ipa">{{IPA}}</div>
          <div class="cp-pos">{{PartOfSpeech}}</div>
          <div class="cp-hint">Tap to see the meaning</div>
        </div>
        """.trimIndent()

    private val ANSWER =
        """
        {{FrontSide}}
        <hr id=answer class="cp-rule">
        <div class="cp-answer">
          <div class="cp-section">
            <div class="cp-label">Definition</div>
            <div class="cp-def">{{Definition}}</div>
          </div>
          <div class="cp-section" dir="auto">
            <div class="cp-label">Translation</div>
            <div class="cp-translation">{{Translation}}</div>
          </div>
          <div class="cp-section cp-examples">
            <div class="cp-label">Examples</div>
            <div class="cp-example">{{Examples}}</div>
          </div>
          <div class="cp-synonyms">{{Synonyms}}</div>
        </div>
        <script>
        (function () {
          var word = document.querySelector(".cp-word");
          var box = document.querySelector(".cp-example");
          if (!word || !box) { return; }
          var text = (word.textContent || "").trim().replace(/[^A-Za-z'-]/g, "");
          if (text.length < 2) { return; }
          var re = new RegExp("\\b" + text + "\\b", "gi");
          box.innerHTML = box.innerHTML.replace(re, function (hit) {
            return '<span class="cp-hl">' + hit + '</span>';
          });
        })();
        </script>
        """.trimIndent()

    private val CSS =
        """
        .card {
          font-family: -apple-system, "Roboto", sans-serif;
          font-size: 18px;
          line-height: 1.45;
          text-align: center;
          padding: 20px 16px;
          color: #0B121E;
          background: #F2F6FC;
        }
        .nightMode .card, .card.nightMode {
          color: #E6EDF7;
          background: #131F33;
        }
        .cp-front { position: relative; padding-top: 26px; }
        .cp-badge {
          position: absolute;
          top: 0;
          right: 0;
          font-size: 11px;
          font-weight: 600;
          letter-spacing: 0.04em;
          padding: 3px 10px;
          border-radius: 999px;
          background: rgba(45, 212, 191, 0.16);
          color: #0F9D8A;
        }
        .nightMode .cp-badge { color: #2DD4BF; }
        .cp-word { font-size: 34px; font-weight: 700; line-height: 1.2; }
        .cp-ipa {
          margin-top: 6px;
          font-family: ui-monospace, "Roboto Mono", monospace;
          font-size: 14px;
          color: #64748B;
        }
        .nightMode .cp-ipa { color: #94A3B8; }
        .cp-pos {
          display: inline-block;
          margin-top: 10px;
          padding: 2px 10px;
          font-size: 12px;
          border-radius: 999px;
          border: 1px solid rgba(45, 212, 191, 0.35);
          color: #0F9D8A;
        }
        .nightMode .cp-pos { color: #2DD4BF; }
        .cp-hint { margin-top: 22px; font-size: 13px; color: #94A3B8; }
        .cp-rule {
          margin: 18px 0 4px;
          border: 0;
          border-top: 1px solid rgba(45, 212, 191, 0.25);
        }
        .cp-answer { text-align: left; }
        .cp-section { margin-top: 16px; }
        .cp-label {
          margin-bottom: 4px;
          font-size: 11px;
          letter-spacing: 0.08em;
          text-transform: uppercase;
          color: #94A3B8;
        }
        .cp-def, .cp-translation { font-size: 17px; }
        .cp-examples { border-left: 3px solid #2DD4BF; padding-left: 12px; }
        .cp-example { font-size: 15px; }
        .cp-hl { color: #2DD4BF; font-weight: 600; }
        .cp-synonyms { margin-top: 16px; font-size: 13px; color: #94A3B8; }
        """.trimIndent()
}
