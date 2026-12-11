// SPDX-License-Identifier: GPL-3.0-or-later
// AnkiPlus is a modified fork of AnkiDroid, licensed under the GNU General Public License v3.0.
//
// Reads and writes the quiz backup archive: a zip holding a manifest plus the quiz and meta files
// of [QuizStore], so quizzes and their progress survive a reinstall or a new phone. This never
// touches the Anki collection, and a restore never deletes a quiz that is already on the device.
package com.ichi2.anki

import com.ichi2.anki.common.time.TimeManager
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The quiz backup format, version 1:
 *
 * ```
 * manifest.txt        key=value lines: format, created (seconds), count, one quiz= line per quiz
 * quizzes/<id>.quiz   the quiz text, copied byte for byte
 * quizzes/<id>.meta   the progress file, copied byte for byte
 * ```
 *
 * A restore never replaces a quiz that is already on the device with different content. The
 * incoming quiz is written under a new id with a free name instead, so both stay, and the result
 * says how many were kept as new copies.
 */
class QuizBackup(
    private val dir: File,
) {
    private val store = QuizStore(dir)

    /** What a restore did. [skipped] holds the entries it refused, by name. */
    data class Restored(
        val restored: Int,
        val copied: Int,
        val unchanged: Int,
        val skipped: List<String>,
    ) {
        val total get() = restored + copied + unchanged
    }

    /**
     * Writes every quiz in [dir] to [out] and returns how many were written. Ids are the ones the
     * app already uses, so a backup restored into an empty app comes back exactly as it was.
     */
    fun write(
        out: OutputStream,
        now: Long = TimeManager.time.intTimeMS(),
    ): Int {
        val quizzes = store.list()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest(quizzes, now).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            quizzes.forEach { quiz ->
                addFile(zip, "$QUIZ_DIR/${quiz.id}.quiz", File(dir, "${quiz.id}.quiz"))
                addFile(zip, "$QUIZ_DIR/${quiz.id}.meta", File(dir, "${quiz.id}.meta"))
            }
        }
        return quizzes.size
    }

    /**
     * Restores the archive in [input]. A quiz whose id is free is written under that id; one whose
     * id is taken by an identical quiz is left alone; one whose id is taken by a different quiz is
     * written under a new id, with a name that is not in use, and counted in [Restored.copied].
     *
     * @throws IOException when the stream is not a quiz backup this version can read
     */
    fun restore(
        input: InputStream,
        now: Long = TimeManager.time.intTimeMS(),
    ): Restored {
        val entries = read(input)
        val manifest =
            entries[MANIFEST]?.toString(Charsets.UTF_8)
                ?: throw IOException("This file is not a quiz backup: it has no $MANIFEST.")
        val format =
            manifest
                .lines()
                .firstOrNull { it.startsWith("format=") }
                ?.substringAfter('=')
                ?.trim()
                ?.toIntOrNull()
                ?: throw IOException("This file is not a quiz backup: $MANIFEST has no format line.")
        if (format > FORMAT) {
            throw IOException("This backup was written by a newer CardPlus (format $format). Update the app to restore it.")
        }

        var restored = 0
        var copied = 0
        var unchanged = 0
        val skipped = ArrayList<String>()
        val taken = HashSet<String>()
        manifest.lines().filter { it.startsWith("quiz=") }.forEach { line ->
            val id = line.removePrefix("quiz=").substringBefore(',').trim()
            if (!store.isValidId(id)) {
                skipped.add(id.ifEmpty { line })
                return@forEach
            }
            val text = entries["$QUIZ_DIR/$id.quiz"]?.toString(Charsets.UTF_8)
            val meta = entries["$QUIZ_DIR/$id.meta"]?.toString(Charsets.UTF_8)
            if (text == null || meta == null) {
                skipped.add(id)
                return@forEach
            }
            val quizFile = File(dir, "$id.quiz")
            val metaFile = File(dir, "$id.meta")
            when {
                !quizFile.isFile -> {
                    writeFiles(id, text, meta)
                    restored++
                }
                quizFile.readText(Charsets.UTF_8) == text &&
                    metaFile.isFile && metaFile.readText(Charsets.UTF_8) == meta -> unchanged++
                else -> {
                    val newId = freeId(now, taken)
                    writeFiles(newId, text, rename(meta, store.uniqueName(nameOf(meta))))
                    copied++
                }
            }
        }
        return Restored(restored, copied, unchanged, skipped)
    }

    private fun manifest(
        quizzes: List<QuizStore.Meta>,
        now: Long,
    ): String =
        buildString {
            append("format=$FORMAT\n")
            append("created=${now / 1000}\n")
            append("count=${quizzes.size}\n")
            quizzes.forEach { append("quiz=${it.id},${it.total},${it.name}\n") }
        }

    private fun addFile(
        zip: ZipOutputStream,
        name: String,
        file: File,
    ) {
        if (!file.isFile) return
        zip.putNextEntry(ZipEntry(name))
        zip.write(file.readBytes())
        zip.closeEntry()
    }

    private fun read(input: InputStream): Map<String, ByteArray> {
        val entries = HashMap<String, ByteArray>()
        var total = 0L
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = entry.name
                if (name != MANIFEST && !name.startsWith("$QUIZ_DIR/")) continue
                val bytes = zip.readBytes()
                total += bytes.size
                if (total > MAX_BYTES) {
                    throw IOException("This file is too large to be a quiz backup.")
                }
                entries[name] = bytes
            }
        }
        return entries
    }

    /** An id no file in [dir] uses, counting up from [from]. Ids are file names, so they are built here. */
    private fun freeId(
        from: Long,
        taken: MutableSet<String>,
    ): String {
        var n = from
        while (true) {
            val id = "q$n"
            if (id !in taken && !File(dir, "$id.quiz").exists() && !File(dir, "$id.meta").exists()) {
                taken.add(id)
                return id
            }
            n++
        }
    }

    private fun writeFiles(
        id: String,
        text: String,
        meta: String,
    ) {
        dir.mkdirs()
        File(dir, "$id.quiz").writeText(text, Charsets.UTF_8)
        File(dir, "$id.meta").writeText(meta, Charsets.UTF_8)
    }

    private fun nameOf(meta: String): String =
        meta
            .lines()
            .firstOrNull { it.startsWith("name=") }
            ?.substringAfter('=')
            ?.trim()
            .orEmpty()
            .ifEmpty { "Quiz" }

    /** Replaces the name line of [meta], keeping everything else in the file as it was. */
    private fun rename(
        meta: String,
        name: String,
    ): String {
        val lines = meta.lines().toMutableList()
        val index = lines.indexOfFirst { it.startsWith("name=") }
        if (index >= 0) lines[index] = "name=$name" else lines.add(0, "name=$name")
        return lines.joinToString("\n")
    }

    companion object {
        const val FORMAT = 1

        /** A real quiz backup is a few hundred kilobytes; anything past this is not one. */
        const val MAX_BYTES = 32L * 1024 * 1024

        private const val MANIFEST = "manifest.txt"
        private const val QUIZ_DIR = "quizzes"

        fun suggestedName(now: Long = TimeManager.time.intTimeMS()): String =
            "cardplus-quizzes-${SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date(now))}.zip"
    }
}
