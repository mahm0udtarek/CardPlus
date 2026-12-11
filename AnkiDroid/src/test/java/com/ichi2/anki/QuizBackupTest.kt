// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class QuizBackupTest {
    private fun tempDir(): File = Files.createTempDirectory("quiz-backup").toFile()

    private fun quiz(
        dir: File,
        id: String,
        name: String,
        text: String,
        results: String = "",
        total: Int = 2,
    ) {
        dir.mkdirs()
        File(dir, "$id.quiz").writeText(text, Charsets.UTF_8)
        File(dir, "$id.meta").writeText("name=$name\ntotal=$total\nresults=$results\n", Charsets.UTF_8)
    }

    private fun archive(
        dir: File,
        now: Long = 1_700_000_000_000,
    ): ByteArray = ByteArrayOutputStream().also { QuizBackup(dir).write(it, now) }.toByteArray()

    private fun restore(
        dir: File,
        bytes: ByteArray,
        now: Long = 1_700_000_000_000,
    ): QuizBackup.Restored = QuizBackup(dir).restore(ByteArrayInputStream(bytes), now)

    @Test
    fun `a backup restored into an empty app comes back as it was`() {
        val source = tempDir()
        quiz(source, "q100", "Biology", "Q1\nQ2\n", results = "10", total = 2)
        quiz(source, "q200", "History", "Q1\nQ2\n", total = 2)

        val target = tempDir()
        val result = restore(target, archive(source))

        assertEquals(2, result.restored)
        assertEquals(0, result.copied)
        assertEquals(0, result.unchanged)
        assertTrue(result.skipped.isEmpty())
        assertEquals("Q1\nQ2\n", File(target, "q100.quiz").readText(Charsets.UTF_8))
        assertTrue(File(target, "q100.meta").readText(Charsets.UTF_8).contains("results=10"))
        assertEquals(listOf("Biology", "History"), QuizStore(target).list().map { it.name }.sorted())
    }

    @Test
    fun `an identical quiz already on the device is left alone`() {
        val dir = tempDir()
        quiz(dir, "q100", "Biology", "Q1\n", results = "1", total = 1)
        val bytes = archive(dir)

        val result = restore(dir, bytes)

        assertEquals(0, result.restored)
        assertEquals(0, result.copied)
        assertEquals(1, result.unchanged)
        assertEquals(1, dir.listFiles().orEmpty().count { it.name.endsWith(".meta") })
    }

    @Test
    fun `a different quiz with the same id is kept as a second copy`() {
        val incoming = tempDir()
        quiz(incoming, "q100", "Biology", "Old question\n", results = "1", total = 2)
        val bytes = archive(incoming)

        val device = tempDir()
        quiz(device, "q100", "Biology", "New question\n", results = "1", total = 1)

        val result = restore(device, bytes)

        assertEquals(0, result.restored)
        assertEquals(1, result.copied)
        // the quiz already on the device is untouched
        assertEquals("New question\n", File(device, "q100.quiz").readText(Charsets.UTF_8))
        assertTrue(File(device, "q100.meta").readText(Charsets.UTF_8).contains("total=1"))
        // the incoming one is there too, under a new id and a name that is not in use
        val names = QuizStore(device).list().map { it.name }
        assertEquals(2, names.size)
        assertTrue("Biology" in names)
        assertTrue("Biology (2)" in names)
        val restored = QuizStore(device).list().first { it.name == "Biology (2)" }
        assertEquals("Old question\n", QuizStore(device).loadText(restored.id))
        assertEquals(2, restored.total)
    }

    @Test
    fun `a file that is not a quiz backup is refused`() {
        val dir = tempDir()
        try {
            restore(dir, "not a zip at all".toByteArray())
            throw AssertionError("expected an IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("not a quiz backup"))
        }
    }

    @Test
    fun `a backup from a newer format is refused`() {
        val bytes =
            ByteArrayOutputStream()
                .also { out ->
                    ZipOutputStream(out).use { zip ->
                        zip.putNextEntry(ZipEntry("manifest.txt"))
                        zip.write("format=99\ncount=0\n".toByteArray())
                        zip.closeEntry()
                    }
                }.toByteArray()
        try {
            restore(tempDir(), bytes)
            throw AssertionError("expected an IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("newer CardPlus"))
        }
    }

    @Test
    fun `the suggested name is a timestamped zip`() {
        val name = QuizBackup.suggestedName(1_700_000_000_000)
        assertTrue(name, name.startsWith("cardplus-quizzes-"))
        assertTrue(name, name.endsWith(".zip"))
    }
}
