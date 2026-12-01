package de.revlog.app.attachment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttachmentFilesTest {
    @Test
    fun `generated names are valid and carry their kind`() {
        FileKind.entries.forEach { kind ->
            val name = newFileName(kind)
            assertTrue(name, isValidFileName(name))
            assertEquals(kind, FileKind.ofName(name))
        }
    }

    @Test
    fun `names with paths, other extensions or extra dots are not valid`() {
        listOf("../a.jpg", "a/b.jpg", "a.png", "a.jpg.pdf.exe", "a.b.jpg", ".jpg", "a.JPG", "a b.jpg").forEach {
            assertFalse(it, isValidFileName(it))
            assertNull(it, FileKind.ofName(it))
        }
    }

    @Test
    fun `the first bytes tell JPEG from PDF`() {
        assertEquals(FileKind.Jpeg, FileKind.ofHeader(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0)))
        assertEquals(FileKind.Pdf, FileKind.ofHeader("%PDF-".toByteArray()))
        assertNull(FileKind.ofHeader("%PDF".toByteArray()))
        assertNull(FileKind.ofHeader(ByteArray(0)))
        assertNull(FileKind.ofHeader("<html>".toByteArray()))
    }

    @Test
    fun `orphans are unreferenced files older than the start`() {
        val files =
            listOf(
                StoredFile("kept.jpg", 10),
                StoredFile("orphan.jpg", 10),
                StoredFile("pending.jpg", 100),
            )
        assertEquals(listOf("orphan.jpg"), orphans(files, referenced = setOf("kept.jpg"), startedAtMillis = 50))
    }
}
