package de.revlog.app.export

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExportZipTest {
    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun read(
        bytes: ByteArray,
        maxBytes: Int = MAX_DATA_BYTES,
    ) = readExportZip(ByteArrayInputStream(bytes), maxBytes)

    @Test
    fun `written zip reads back`() {
        val out = ByteArrayOutputStream()
        writeExportZip(out, "{\"formatVersion\": 1, \"name\": \"Grüße\"}")
        assertEquals(ZipContent.Data("{\"formatVersion\": 1, \"name\": \"Grüße\"}"), read(out.toByteArray()))
    }

    @Test
    fun `other entries are skipped`() {
        assertEquals(ZipContent.Data("{}"), read(zipOf("tracks/1.json" to "[]", DATA_ENTRY to "{}")))
    }

    @Test
    fun `a file that is no zip is missing data`() {
        assertEquals(ZipContent.Missing, read("{\"formatVersion\": 1}".toByteArray()))
        assertEquals(ZipContent.Missing, read(ByteArray(0)))
    }

    @Test
    fun `a zip without data json is missing data`() {
        assertEquals(ZipContent.Missing, read(zipOf("notes.txt" to "hello")))
    }

    @Test
    fun `data json above the cap is too large, at the cap it reads`() {
        assertEquals(ZipContent.TooLarge, read(zipOf(DATA_ENTRY to "x".repeat(11)), maxBytes = 10))
        assertEquals(ZipContent.Data("x".repeat(10)), read(zipOf(DATA_ENTRY to "x".repeat(10)), maxBytes = 10))
    }

    @Test
    fun `export file name carries the date`() {
        assertEquals("revlog-export-2026-12-01.zip", exportFileName(java.time.LocalDate.of(2026, 12, 1)))
    }
}
