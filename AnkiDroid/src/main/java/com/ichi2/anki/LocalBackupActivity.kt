// SPDX-License-Identifier: GPL-3.0-or-later
// AnkiPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// More -> Back up to a folder: writes the chosen deck and the quizzes into a folder the user picks,
// and restores quizzes from an earlier backup. The folder grant is persisted, so the choice
// survives a restart.
package com.ichi2.anki

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import anki.generic.Empty
import anki.import_export.exportLimit
import com.google.android.material.button.MaterialButton
import com.ichi2.anki.CollectionManager.withCol
import com.ichi2.anki.aigen.AiUi
import com.ichi2.anki.common.time.TimeManager
import com.ichi2.anki.common.utils.android.showThemedToast
import com.ichi2.anki.export.Filename
import com.ichi2.anki.libanki.exportAnkiPackage
import com.ichi2.utils.openInputStreamSafe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalBackupActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }
    private val quizDir by lazy { File(filesDir, "quizzes") }

    private var tree: Uri? = null
    private var deckId: Long = ALL_DECKS
    private var deckName: String = ""
    private var working = false

    private lateinit var deckValue: TextView
    private lateinit var includeDeck: CheckBox
    private lateinit var includeQuizzes: CheckBox
    private lateinit var folderValue: TextView
    private lateinit var runButton: MaterialButton
    private lateinit var result: TextView

    private val pickFolder =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (e: SecurityException) {
                // Some providers hand out a grant for this session only; the backup still works,
                // but the folder has to be picked again after a restart.
                Timber.w(e, "LocalBackup: the folder grant could not be persisted")
            }
            tree = uri
            prefs.edit { putString(PREF_TREE, uri.toString()) }
            folderValue.text = folderName(uri)
        }

    private val pickBackup =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) restore(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deckId = prefs.getLong(PREF_DECK, ALL_DECKS)
        deckName = prefs.getString(PREF_DECK_NAME, "").orEmpty()
        prefs.getString(PREF_TREE, null)?.let { tree = it.toUri() }

        val col =
            AiUi.column(this).apply {
                val pad = AiUi.dp(this@LocalBackupActivity, 20)
                setPadding(pad, AiUi.dp(this@LocalBackupActivity, 16), pad, AiUi.dp(this@LocalBackupActivity, 32))
            }
        col.addView(AiUi.label(this, getString(R.string.cardplus_backup_title), 22f, AiUi.TEXT, true))
        col.addView(
            AiUi.label(this, getString(R.string.cardplus_backup_intro)).apply {
                setPadding(0, AiUi.dp(this@LocalBackupActivity, 4), 0, AiUi.dp(this@LocalBackupActivity, 10))
            },
        )

        col.addView(AiUi.heading(this, getString(R.string.cardplus_backup_include)))
        includeDeck = checkBox(getString(R.string.cardplus_backup_deck_check), true)
        col.addView(includeDeck)
        deckValue = AiUi.label(this, deckText(), 15f, AiUi.TEXT)
        col.addView(deckValue)
        col.addView(
            AiUi.button(this, getString(R.string.cardplus_backup_change_deck), false) { chooseDeck() }.apply {
                layoutParams = rowParams()
            },
        )
        includeQuizzes = checkBox(getString(R.string.cardplus_backup_quizzes_check), true)
        col.addView(includeQuizzes)

        col.addView(AiUi.heading(this, getString(R.string.cardplus_backup_where)))
        folderValue = AiUi.label(this, folderText(), 15f, AiUi.TEXT)
        col.addView(folderValue)
        col.addView(AiUi.button(this, getString(R.string.cardplus_backup_choose_folder), false) { pickFolder.launch(null) })

        runButton = AiUi.button(this, getString(R.string.cardplus_backup_run), true) { runBackup() }
        col.addView(runButton)
        result =
            AiUi.label(this, prefs.getString(PREF_LAST_RESULT, "").orEmpty(), 14f, AiUi.MUTED).apply {
                setPadding(0, AiUi.dp(this@LocalBackupActivity, 4), 0, AiUi.dp(this@LocalBackupActivity, 12))
            }
        col.addView(result)

        col.addView(AiUi.heading(this, getString(R.string.cardplus_backup_restore_heading)))
        col.addView(
            AiUi.label(this, getString(R.string.cardplus_backup_restore_intro)).apply {
                setPadding(0, 0, 0, AiUi.dp(this@LocalBackupActivity, 8))
            },
        )
        col.addView(
            AiUi.button(this, getString(R.string.cardplus_backup_restore), false) {
                pickBackup.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            },
        )

        val scroll = AiUi.scroll(this, col)
        scroll.setBackgroundColor(AiUi.BG)
        AiUi.insets(scroll)
        setContentView(scroll)
    }

    private fun checkBox(
        text: String,
        checked: Boolean,
    ): CheckBox =
        CheckBox(this).apply {
            this.text = text
            isChecked = checked
            textSize = 15f
            setTextColor(AiUi.TEXT)
            buttonTintList = ColorStateList.valueOf(AiUi.accent(this@LocalBackupActivity))
            minHeight = AiUi.dp(this@LocalBackupActivity, 44)
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun rowParams() =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = AiUi.dp(this@LocalBackupActivity, 10)
        }

    private fun deckText(): String =
        if (deckName.isEmpty()) getString(R.string.cardplus_backup_deck_none) else getString(R.string.cardplus_backup_deck_value, deckName)

    private fun folderText(): String {
        val uri = tree ?: return getString(R.string.cardplus_backup_no_folder)
        return folderName(uri)
    }

    /** The display name of the picked folder, for the screen and for the result line. */
    private fun folderName(uri: Uri): String =
        try {
            val doc = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
            contentResolver.query(doc, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) return cursor.getString(0)
            }
            uri.lastPathSegment ?: uri.toString()
        } catch (e: Exception) {
            Timber.w(e, "LocalBackup: could not read the folder name")
            uri.lastPathSegment ?: uri.toString()
        }

    private fun chooseDeck() {
        lifecycleScope.launch {
            val decks =
                try {
                    withCol { decks.allNamesAndIds(skipEmptyDefault = true, includeFiltered = false) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "LocalBackup: could not list the decks")
                    showThemedToast(this@LocalBackupActivity, getString(R.string.cardplus_backup_failed, e.message.orEmpty()), false)
                    return@launch
                }
            val labels = ArrayList<String>()
            labels.add(getString(R.string.cardplus_backup_all_decks))
            decks.forEach { labels.add(it.name) }
            AlertDialog
                .Builder(this@LocalBackupActivity)
                .setTitle(R.string.cardplus_backup_choose_deck)
                .setItems(labels.toTypedArray()) { _, which ->
                    if (which == 0) {
                        deckId = ALL_DECKS
                        deckName = getString(R.string.cardplus_backup_all_decks)
                    } else {
                        val deck = decks[which - 1]
                        deckId = deck.id
                        deckName = deck.name
                    }
                    prefs.edit {
                        putLong(PREF_DECK, deckId)
                        putString(PREF_DECK_NAME, deckName)
                    }
                    deckValue.text = deckText()
                }.show()
        }
    }

    private fun runBackup() {
        val uri = tree
        if (uri == null) {
            showThemedToast(this, getString(R.string.cardplus_backup_need_folder), false)
            return
        }
        if (!includeDeck.isChecked && !includeQuizzes.isChecked) {
            showThemedToast(this, getString(R.string.cardplus_backup_need_what), false)
            return
        }
        if (working) return
        working = true
        runButton.isEnabled = false
        result.text = getString(R.string.cardplus_backup_working)
        lifecycleScope.launch {
            val now = TimeManager.time.intTimeMS()
            val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date(now))
            val written = ArrayList<String>()
            try {
                if (includeDeck.isChecked) written.add(writeDeck(uri, stamp))
                if (includeQuizzes.isChecked) written.add(writeQuizzes(uri, stamp, now))
                val message = getString(R.string.cardplus_backup_done, written.joinToString(", "), folderName(uri))
                result.text = message
                prefs.edit { putString(PREF_LAST_RESULT, message) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "LocalBackup: the backup failed")
                val message = getString(R.string.cardplus_backup_failed, e.message ?: e.javaClass.simpleName)
                result.text = message
                prefs.edit { putString(PREF_LAST_RESULT, message) }
            } finally {
                working = false
                runButton.isEnabled = true
            }
        }
    }

    /** Exports the chosen deck (or the whole collection) to a cache file, then copies it into the folder. */
    private suspend fun writeDeck(
        tree: Uri,
        stamp: String,
    ): String {
        val prefix = Filename.sanitize(deckName.ifEmpty { getString(R.string.cardplus_backup_all_decks) }).value
        val name = "$prefix-$stamp.apkg"
        val cache = File(cacheDir, "local-backup").apply { mkdirs() }
        val temp = File(cache, name)
        try {
            val limit =
                if (deckId == ALL_DECKS) {
                    exportLimit { wholeCollection = Empty.getDefaultInstance() }
                } else {
                    val id = deckId
                    exportLimit { this.deckId = id }
                }
            withCol {
                exportAnkiPackage(
                    outPath = temp.path,
                    withScheduling = true,
                    withDeckConfigs = true,
                    withMedia = true,
                    limit = limit,
                    legacy = false,
                )
            }
            withContext(Dispatchers.IO) { copyInto(tree, name, "application/octet-stream", temp) }
        } finally {
            temp.delete()
        }
        return name
    }

    private suspend fun writeQuizzes(
        tree: Uri,
        stamp: String,
        now: Long,
    ): String {
        val name = "cardplus-quizzes-$stamp.zip"
        withContext(Dispatchers.IO) {
            val doc = createIn(tree, name, "application/zip")
            val out =
                contentResolver.openOutputStream(doc)
                    ?: throw IOException(getString(R.string.cardplus_backup_failed, name))
            out.use { QuizBackup(quizDir).write(it, now) }
        }
        return name
    }

    private fun copyInto(
        tree: Uri,
        name: String,
        mime: String,
        from: File,
    ) {
        val doc = createIn(tree, name, mime)
        val out =
            contentResolver.openOutputStream(doc)
                ?: throw IOException(getString(R.string.cardplus_backup_failed, name))
        out.use { target -> from.inputStream().use { it.copyTo(target) } }
    }

    private fun createIn(
        tree: Uri,
        name: String,
        mime: String,
    ): Uri {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return DocumentsContract.createDocument(contentResolver, parent, mime, name)
            ?: throw IOException(getString(R.string.cardplus_backup_failed, name))
    }

    private fun restore(uri: Uri) {
        result.text = getString(R.string.cardplus_backup_restoring)
        lifecycleScope.launch {
            try {
                val restored =
                    withContext(Dispatchers.IO) {
                        val input =
                            contentResolver.openInputStreamSafe(uri)
                                ?: throw IOException(getString(R.string.cardplus_backup_restore_unreadable))
                        input.use { QuizBackup(quizDir).restore(it) }
                    }
                val parts = ArrayList<String>()
                parts.add(getString(R.string.cardplus_backup_restored, restored.restored + restored.copied))
                if (restored.copied > 0) parts.add(getString(R.string.cardplus_backup_copied, restored.copied))
                if (restored.unchanged > 0) parts.add(getString(R.string.cardplus_backup_unchanged, restored.unchanged))
                if (restored.skipped.isNotEmpty()) parts.add(getString(R.string.cardplus_backup_skipped, restored.skipped.size))
                result.text = parts.joinToString(" ")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "LocalBackup: the restore failed")
                result.text = getString(R.string.cardplus_backup_restore_failed, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    companion object {
        private const val PREFS = "local_backup"
        private const val PREF_TREE = "tree"
        private const val PREF_DECK = "deck"
        private const val PREF_DECK_NAME = "deck_name"
        private const val PREF_LAST_RESULT = "last_result"
        private const val ALL_DECKS = -1L
    }
}
