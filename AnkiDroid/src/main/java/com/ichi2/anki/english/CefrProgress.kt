// SPDX-License-Identifier: GPL-3.0-or-later
// CardPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// How much of each CEFR level the user actually knows: cards carrying cefr::A1 .. cefr::C2,
// split into cards still being learned and cards that have stuck.
package com.ichi2.anki.english

import com.ichi2.anki.libanki.Collection

/** One level's numbers. A card is mastered once its interval has grown past [MASTERED_DAYS]. */
data class CefrLevelProgress(
    val level: CefrTags.Level,
    val total: Int,
    val learning: Int,
    val mastered: Int,
) {
    val percentMastered: Int get() = if (total == 0) 0 else mastered * 100 / total

    val isEmpty: Boolean get() = total == 0
}

data class CefrProgress(
    val levels: List<CefrLevelProgress>,
) {
    val total: Int get() = levels.sumOf { it.total }
    val learning: Int get() = levels.sumOf { it.learning }
    val mastered: Int get() = levels.sumOf { it.mastered }
    val isEmpty: Boolean get() = total == 0

    companion object {
        /** Anki's own rule of thumb for "this card is known": an interval of three weeks or more. */
        const val MASTERED_DAYS = 21

        fun empty(): CefrProgress = CefrProgress(CefrTags.Level.entries.map { CefrLevelProgress(it, 0, 0, 0) })
    }
}

object CefrProgressQuery {
    /** Reads every level in one pass over the collection. Call it inside withCol. */
    fun load(col: Collection): CefrProgress =
        CefrProgress(
            CefrTags.Level.entries.map { level ->
                val ids = col.findCards("tag:${level.tag}")
                var learning = 0
                var mastered = 0
                for (id in ids) {
                    if (col.getCard(id).ivl >= CefrProgress.MASTERED_DAYS) mastered++ else learning++
                }
                CefrLevelProgress(level, ids.size, learning, mastered)
            },
        )
}
