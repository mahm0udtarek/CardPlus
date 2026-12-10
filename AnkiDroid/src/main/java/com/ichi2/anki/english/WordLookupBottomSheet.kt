// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// The lookup sheet behind a tap on a word in the reviewer: the entry, offline pronunciation in a
// US or UK voice, and an optional AI translation when the user configured a provider.
package com.ichi2.anki.english

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ichi2.anki.CollectionManager.withCol
import com.ichi2.anki.R
import com.ichi2.anki.aigen.AiUi
import com.ichi2.anki.common.utils.android.showThemedToast
import kotlinx.coroutines.launch
import java.util.Locale

class WordLookupBottomSheet : BottomSheetDialogFragment() {
    private var column: LinearLayout? = null
    private var usButton: MaterialButton? = null
    private var ukButton: MaterialButton? = null
    private var entry: WordEntry? = null
    private var savedTo: String? = null
    private var word: String = ""
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var hasUs = false
    private var hasUk = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        word = arguments?.getString(ARG_WORD).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val context = requireContext()
        val scroll =
            ScrollView(context).apply {
                background = AiUi.rounded(context, AiUi.SURFACE, HAIRLINE, 20)
            }
        val body =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(AiUi.dp(context, 20), AiUi.dp(context, 18), AiUi.dp(context, 20), AiUi.dp(context, 24))
            }
        scroll.addView(body)
        column = body
        render(body)
        return scroll
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        startTts()
        lifecycleScope.launch {
            when (val result = EnglishDictionaryRepository(requireContext()).lookup(word)) {
                is LookupResult.Found -> {
                    entry = result.entry
                    column?.let { render(it) }
                }
                is LookupResult.NotFound -> column?.let { render(it) }
            }
        }
    }

    override fun onDestroyView() {
        // The system voice engine outlives a fragment if it is not shut down here.
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        usButton = null
        ukButton = null
        column = null
        super.onDestroyView()
    }

    private fun render(body: LinearLayout) {
        val context = requireContext()
        body.removeAllViews()
        usButton = null
        ukButton = null

        val shown = entry?.word?.ifEmpty { word } ?: word
        body.addView(AiUi.label(context, shown, 22f, AiUi.TEXT, true))
        val ipa = entry?.ipa.orEmpty()
        if (ipa.isNotEmpty()) {
            body.addView(
                AiUi.label(context, ipa, 14f, AiUi.MUTED).apply {
                    typeface = Typeface.MONOSPACE
                },
            )
        }

        val row =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, AiUi.dp(context, 10), 0, AiUi.dp(context, 6))
            }
        entry?.partOfSpeech?.takeIf { it.isNotEmpty() }?.let { row.addView(chip(context, it)) }
        usButton = speakButton(context, getString(R.string.ankiplus_english_voice_us), Locale.US).also { row.addView(it) }
        ukButton = speakButton(context, getString(R.string.ankiplus_english_voice_uk), Locale.UK).also { row.addView(it) }
        body.addView(row)
        applyVoiceState()

        val current = entry
        if (current == null) {
            body.addView(AiUi.label(context, getString(R.string.ankiplus_english_autofill_missing, word), 15f, AiUi.MUTED))
            return
        }
        if (current.definitions.isNotEmpty()) {
            body.addView(AiUi.heading(context, getString(R.string.ankiplus_english_definition)))
            current.definitions.forEachIndexed { index, definition ->
                body.addView(
                    AiUi.label(context, "${index + 1}. $definition", 15f, AiUi.TEXT).apply {
                        setPadding(0, AiUi.dp(context, 2), 0, AiUi.dp(context, 4))
                    },
                )
            }
        }
        current.examples.firstOrNull()?.let { example ->
            body.addView(AiUi.heading(context, getString(R.string.ankiplus_english_example)))
            body.addView(AiUi.label(context, example, 14f, AiUi.MUTED))
        }
        if (current.synonyms.isNotEmpty()) {
            body.addView(AiUi.heading(context, getString(R.string.ankiplus_english_synonyms)))
            body.addView(AiUi.label(context, current.synonymsText, 14f, AiUi.MUTED))
        }
        if (current.translation.isNotEmpty()) {
            body.addView(AiUi.heading(context, getString(R.string.ankiplus_english_translation)))
            body.addView(AiUi.label(context, current.translation, 16f, AiUi.TEXT))
        } else if (EnglishDictionaryRepository(requireContext()).aiConfigured()) {
            body.addView(
                button(context, getString(R.string.ankiplus_english_translate_ai)) {
                    translateWithAi(body)
                },
            )
        }
        addFooter(context, body, current)
    }

    /** The one action the sheet exists for: keep the word as a CardPlus English note. */
    private fun addFooter(
        context: Context,
        body: LinearLayout,
        entry: WordEntry,
    ) {
        val saved = savedTo
        val footer =
            button(
                context,
                if (saved ==
                    null
                ) {
                    getString(R.string.ankiplus_english_add_to_deck)
                } else {
                    getString(R.string.ankiplus_english_saved_to, saved)
                },
            ) {
                pickDeck(body, entry)
            }
        footer.isEnabled = saved == null
        footer.textSize = 14f
        footer.minHeight = AiUi.dp(context, 46)
        footer.backgroundTintList =
            android.content.res.ColorStateList
                .valueOf(AiUi.accent(context))
        footer.setTextColor(0xFF04141A.toInt())
        footer.layoutParams =
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = AiUi.dp(context, 18)
            }
        body.addView(footer)
    }

    private fun pickDeck(
        body: LinearLayout,
        entry: WordEntry,
    ) {
        lifecycleScope.launch {
            val names: List<String> =
                try {
                    withCol {
                        decks.allNamesAndIds(skipEmptyDefault = true, includeFiltered = false).map { it.name }
                    }
                } catch (e: Exception) {
                    emptyList()
                }
            val options: List<String> = (listOf(lastDeck()) + names).distinct().ifEmpty { listOf(EnglishNoteWriter.DEFAULT_DECK) }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.ankiplus_english_pick_deck))
                .setItems(options.toTypedArray()) { _, which ->
                    saveTo(options[which], body, entry)
                }.show()
        }
    }

    private fun saveTo(
        deckName: String,
        body: LinearLayout,
        entry: WordEntry,
    ) {
        lifecycleScope.launch {
            val saved =
                try {
                    withCol { EnglishNoteWriter.save(this, entry, deckName) }
                } catch (e: Exception) {
                    null
                }
            if (saved == null) {
                showThemedToast(requireContext(), getString(R.string.ankiplus_english_autofill_missing, entry.word), true)
                return@launch
            }
            setLastDeck(saved)
            savedTo = saved
            render(body)
        }
    }

    /** The deck the last save went to, so the next word does not ask again. */
    private fun lastDeck(): String =
        requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(PREF_LAST_DECK, null)
            ?: EnglishNoteWriter.DEFAULT_DECK

    private fun setLastDeck(name: String) {
        requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putString(PREF_LAST_DECK, name) }
    }

    private fun translateWithAi(body: LinearLayout) {
        val current = entry ?: return
        lifecycleScope.launch {
            val translated = EnglishDictionaryRepository(requireContext()).enrich(current)
            entry = translated
            render(body)
        }
    }

    private fun chip(
        context: Context,
        text: String,
    ): TextView =
        AiUi.label(context, text, 12f, AiUi.accent(context), true).apply {
            background = AiUi.rounded(context, TRANSPARENT, AiUi.STROKE, 10)
            setPadding(AiUi.dp(context, 10), AiUi.dp(context, 4), AiUi.dp(context, 10), AiUi.dp(context, 4))
            (layoutParams as? LinearLayout.LayoutParams)?.marginEnd = AiUi.dp(context, 8)
        }

    private fun speakButton(
        context: Context,
        text: String,
        locale: Locale,
    ): MaterialButton =
        button(context, text) { speak(locale) }.apply {
            textSize = 12f
            minHeight = AiUi.dp(context, 32)
            minimumWidth = 0
            setPadding(AiUi.dp(context, 10), 0, AiUi.dp(context, 10), 0)
        }

    private fun button(
        context: Context,
        text: String,
        onClick: () -> Unit,
    ): MaterialButton =
        MaterialButton(context).apply {
            this.text = text
            isAllCaps = false
            cornerRadius = AiUi.dp(context, 14)
            insetTop = 0
            insetBottom = 0
            textSize = 13f
            backgroundTintList =
                android.content.res.ColorStateList
                    .valueOf(AiUi.SURFACE)
            setTextColor(AiUi.TEXT)
            strokeColor =
                android.content.res.ColorStateList
                    .valueOf(AiUi.STROKE)
            strokeWidth = AiUi.dp(context, 1)
            layoutParams =
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = AiUi.dp(context, 8)
                }
            setOnClickListener { onClick() }
        }

    private fun startTts() {
        if (tts != null) return
        tts =
            TextToSpeech(requireContext()) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                val engine = tts
                if (ttsReady && engine != null) {
                    hasUs = engine.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE
                    hasUk = engine.isLanguageAvailable(Locale.UK) >= TextToSpeech.LANG_AVAILABLE
                }
                applyVoiceState()
            }
    }

    /** A device with neither voice installed keeps the buttons dim and inert instead of failing. */
    private fun applyVoiceState() {
        usButton?.let {
            it.isEnabled = ttsReady && hasUs
            it.alpha = if (it.isEnabled) 1f else 0.4f
        }
        ukButton?.let {
            it.isEnabled = ttsReady && hasUk
            it.alpha = if (it.isEnabled) 1f else 0.4f
        }
    }

    private fun speak(locale: Locale) {
        val engine = tts ?: return
        if (!ttsReady) return
        engine.language = locale
        engine.speak(entry?.word?.ifEmpty { word } ?: word, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE)
    }

    companion object {
        private const val ARG_WORD = "word"
        private const val UTTERANCE = "cardplus-english-word"
        private const val HAIRLINE = 0x14FFFFFF
        private const val PREFS = "cardplus_english"
        private const val PREF_LAST_DECK = "last_deck"
        private const val TRANSPARENT = 0x00000000

        fun newInstance(word: String): WordLookupBottomSheet =
            WordLookupBottomSheet().apply {
                arguments = Bundle().apply { putString(ARG_WORD, word) }
            }
    }
}
