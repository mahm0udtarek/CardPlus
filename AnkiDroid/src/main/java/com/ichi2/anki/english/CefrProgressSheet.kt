// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// The CEFR progress card: totals, then one tile per level that drills into a quiz or the browser.
package com.ichi2.anki.english

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ichi2.anki.CollectionManager.withCol
import com.ichi2.anki.QuizActivity
import com.ichi2.anki.R
import com.ichi2.anki.aigen.AiUi
import com.ichi2.anki.browser.toIntent
import com.ichi2.anki.common.destinations.BrowserDestination
import kotlinx.coroutines.launch

class CefrProgressSheet : BottomSheetDialogFragment() {
    private var column: LinearLayout? = null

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
        return scroll
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        lifecycleScope.launch {
            val progress =
                try {
                    withCol { CefrProgressQuery.load(this) }
                } catch (e: Exception) {
                    CefrProgress.empty()
                }
            column?.let { render(it, progress) }
        }
    }

    private fun render(
        body: LinearLayout,
        progress: CefrProgress,
    ) {
        val context = requireContext()
        body.removeAllViews()
        body.addView(AiUi.label(context, getString(R.string.ankiplus_cefr_title), 20f, AiUi.TEXT, true))

        if (progress.isEmpty) {
            body.addView(
                AiUi.label(context, getString(R.string.ankiplus_cefr_empty), 14f, AiUi.MUTED).apply {
                    setPadding(0, AiUi.dp(context, 10), 0, 0)
                },
            )
            return
        }

        val summary =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                background = AiUi.rounded(context, AiUi.BG, AiUi.STROKE, 16)
                setPadding(AiUi.dp(context, 14), AiUi.dp(context, 12), AiUi.dp(context, 14), AiUi.dp(context, 12))
                layoutParams =
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = AiUi.dp(context, 12)
                    }
            }
        summary.addView(stat(context, progress.total.toString(), getString(R.string.ankiplus_cefr_tracked)))
        summary.addView(stat(context, progress.learning.toString(), getString(R.string.ankiplus_cefr_learning)))
        summary.addView(stat(context, progress.mastered.toString(), getString(R.string.ankiplus_cefr_mastered)))
        body.addView(summary)

        for (level in progress.levels) {
            body.addView(tile(context, level))
        }
    }

    private fun stat(
        context: Context,
        value: String,
        caption: String,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(AiUi.label(context, value, 20f, AiUi.TEXT, true))
            addView(AiUi.label(context, caption, 11f, AiUi.MUTED))
        }

    /** One level: its id, the counts, a thin mastered bar, and the drill actions behind a tap. */
    private fun tile(
        context: Context,
        level: CefrLevelProgress,
    ): View {
        val card =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = AiUi.rounded(context, AiUi.SURFACE, AiUi.STROKE, 16)
                setPadding(AiUi.dp(context, 14), AiUi.dp(context, 12), AiUi.dp(context, 14), AiUi.dp(context, 12))
                isClickable = true
                isFocusable = true
                layoutParams =
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = AiUi.dp(context, 10)
                    }
                setOnClickListener { drill(context, level) }
            }
        val header =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
        header.addView(
            AiUi.label(context, level.level.id, 16f, AiUi.accent(context), true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            },
        )
        header.addView(
            AiUi.label(
                context,
                getString(R.string.ankiplus_cefr_level_detail, level.total, level.mastered),
                12f,
                AiUi.MUTED,
            ),
        )
        card.addView(header)
        card.addView(
            bar(context, level.percentMastered).apply {
                layoutParams =
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, AiUi.dp(context, 6)).apply {
                        topMargin = AiUi.dp(context, 8)
                    }
            },
        )
        return card
    }

    /** A 6dp track with the mastered share filled in teal. */
    private fun bar(
        context: Context,
        percent: Int,
    ): LinearLayout {
        val track =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                background = AiUi.rounded(context, AiUi.STROKE, AiUi.STROKE, 3)
            }
        if (percent > 0) {
            track.addView(
                View(context).apply {
                    background =
                        GradientDrawable().apply {
                            setColor(AiUi.accent(context))
                            cornerRadius = AiUi.dp(context, 3).toFloat()
                        }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, percent / 100f)
                },
            )
        }
        if (percent < 100) {
            track.addView(
                View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, (100 - percent) / 100f)
                },
            )
        }
        return track
    }

    private fun drill(
        context: Context,
        level: CefrLevelProgress,
    ) {
        val query = "tag:${level.level.tag}"
        MaterialAlertDialogBuilder(context)
            .setTitle(level.level.id)
            .setMessage(getString(R.string.ankiplus_cefr_level_detail, level.total, level.mastered))
            .setPositiveButton(getString(R.string.ankiplus_cefr_practice, level.level.id)) { _, _ ->
                startActivity(
                    Intent(context, QuizActivity::class.java).apply {
                        putExtra(QuizActivity.EXTRA_SEARCH, query)
                    },
                )
                dismiss()
            }.setNegativeButton(getString(R.string.ankiplus_cefr_review, level.level.id)) { _, _ ->
                startActivity(BrowserDestination.Search(query, allDecks = true).toIntent(context))
                dismiss()
            }.show()
    }

    companion object {
        private const val HAIRLINE = 0x14FFFFFF

        fun newInstance(): CefrProgressSheet = CefrProgressSheet()
    }
}
