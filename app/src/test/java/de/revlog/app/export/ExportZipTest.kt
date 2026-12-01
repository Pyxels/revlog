package de.revlog.app.export

import de.revlog.app.attachment.FileKind
import de.revlog.app.attachment.MAX_FILE_BYTES
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExportZipTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray =
        zipOfBytes(*entries.map { (name, text) -> name to text.toByteArray() }.toTypedArray())

    private fun zipOfBytes(vararg entries: Pair<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
    private val pdf = "%PDF-1.7\n...".toByteArray()

    private fun read(
        bytes: ByteArray,
        maxBytes: Int = MAX_DATA_BYTES,
    ) = readExportZip(ByteArrayInputStream(bytes), maxBytes = maxBytes)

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

    /** Reads [bytes] with staging; data.json names [named]. */
    private fun readStaged(
        bytes: ByteArray,
        named: Set<String> = setOf("a.jpg", "b.pdf"),
        staging: File = temp.newFolder(),
        maxFileBytes: Long = MAX_FILE_BYTES,
        maxTotalBytes: Long = MAX_STAGED_BYTES,
        maxFiles: Int = MAX_STAGED_FILES,
    ) = readExportZip(
        ByteArrayInputStream(bytes),
        staging,
        maxFileBytes = maxFileBytes,
        maxTotalBytes = maxTotalBytes,
        maxFiles = maxFiles,
    ) { named }

    private val data = DATA_ENTRY to "{}".toByteArray()

    @Test
    fun `named files stream into the staging directory with their kind`() {
        val source = temp.newFolder("source")
        val photo = File(source, "a.jpg").apply { writeBytes(jpeg) }
        val invoice = File(source, "b.pdf").apply { writeBytes(pdf) }
        val out = ByteArrayOutputStream()
        writeExportZip(out, "{}", mapOf("a.jpg" to photo, "b.pdf" to invoice))
        val staging = temp.newFolder("staging")
        assertEquals(
            ZipContent.Data("{}", mapOf("a.jpg" to FileKind.Jpeg, "b.pdf" to FileKind.Pdf)),
            readStaged(out.toByteArray(), staging = staging),
        )
        assertArrayEquals(jpeg, File(staging, "a.jpg").readBytes())
        assertArrayEquals(pdf, File(staging, "b.pdf").readBytes())
    }

    @Test
    fun `a file of unknown content stages without a kind`() {
        assertEquals(
            ZipContent.Data("{}", mapOf("a.jpg" to null)),
            readStaged(zipOfBytes(data, "attachments/a.jpg" to "<html>".toByteArray())),
        )
    }

    @Test
    fun `files data json does not name are not staged`() {
        val staging = temp.newFolder()
        val zip =
            zipOfBytes(
                data,
                "attachments/a.jpg" to jpeg,
                "attachments/c.jpg" to jpeg,
                "attachments/../evil.jpg" to jpeg,
                "attachments/sub/a.jpg" to jpeg,
                "tracks/a.jpg" to jpeg,
            )
        val named = setOf("a.jpg", "../evil.jpg", "sub/a.jpg")
        assertEquals(ZipContent.Data("{}", mapOf("a.jpg" to FileKind.Jpeg)), readStaged(zip, named, staging))
        assertEquals(listOf("a.jpg"), staging.list()!!.toList())
        assertEquals(0, temp.root.listFiles()!!.count { it.name == "evil.jpg" })
    }

    @Test
    fun `a file before data json is refused`() {
        assertEquals(
            ZipContent.FilesBeforeData,
            readStaged(zipOfBytes("attachments/a.jpg" to jpeg, data)),
        )
        // Other entries before it are fine
        assertEquals(
            ZipContent.Data("{}", mapOf("a.jpg" to FileKind.Jpeg)),
            readStaged(zipOfBytes("tracks/1.json" to "[]".toByteArray(), data, "attachments/a.jpg" to jpeg)),
        )
    }

    @Test
    fun `without a staging directory attachment files are skipped`() {
        assertEquals(ZipContent.Data("{}"), read(zipOfBytes(data, "attachments/a.jpg" to jpeg)))
    }

    @Test
    fun `an empty, repeated or too large file is refused`() {
        assertEquals(ZipContent.BadFile("a.jpg"), readStaged(zipOfBytes(data, "attachments/a.jpg" to ByteArray(0))))
        // ZipOutputStream refuses repeated names, so the second name is patched in the bytes
        val repeated =
            zipOfBytes(data, "attachments/a.jpg" to jpeg, "attachments/b.jpg" to jpeg)
                .toString(Charsets.ISO_8859_1)
                .replace("attachments/b.jpg", "attachments/a.jpg")
                .toByteArray(Charsets.ISO_8859_1)
        assertEquals(ZipContent.BadFile("a.jpg"), readStaged(repeated))
        assertEquals(
            ZipContent.BadFile("a.jpg"),
            readStaged(zipOfBytes(data, "attachments/a.jpg" to jpeg), maxFileBytes = 6),
        )
        assertEquals(
            ZipContent.Data("{}", mapOf("a.jpg" to FileKind.Jpeg)),
            readStaged(zipOfBytes(data, "attachments/a.jpg" to jpeg), maxFileBytes = 7),
        )
    }

    @Test
    fun `files together above the total cap or too many named files are refused`() {
        val two = zipOfBytes(data, "attachments/a.jpg" to jpeg, "attachments/b.pdf" to pdf)
        assertEquals(ZipContent.FilesTooLarge, readStaged(two, maxTotalBytes = jpeg.size + 1L))
        assertEquals(
            ZipContent.Data("{}", mapOf("a.jpg" to FileKind.Jpeg, "b.pdf" to FileKind.Pdf)),
            readStaged(two, maxTotalBytes = jpeg.size.toLong() + pdf.size),
        )
        assertEquals(ZipContent.TooManyFiles, readStaged(two, maxFiles = 1))
    }

    @Test
    fun `track files are written under tracks and staged from there`() {
        val out = ByteArrayOutputStream()
        writeExportZip(out, "{}", tracks = mapOf("1.csv" to { writer -> writer.write("segment\n") }))
        val staging = temp.newFolder("tracks-staging")
        assertEquals(
            ZipContent.Data("{}", mapOf("1.csv" to null)),
            readStaged(out.toByteArray(), named = setOf("1.csv"), staging = staging),
        )
        assertEquals("segment\n", File(staging, "1.csv").readText())
        // A track file under attachments/, or an attachment under tracks/, is not the file data.json names
        val wrongPlace = zipOfBytes(data, "attachments/1.csv" to "x".toByteArray(), "tracks/a.jpg" to jpeg)
        assertEquals(ZipContent.Data("{}"), readStaged(wrongPlace, named = setOf("1.csv", "a.jpg")))
        // Before data.json like any other file
        assertEquals(
            ZipContent.FilesBeforeData,
            readStaged(zipOfBytes("tracks/1.csv" to "x".toByteArray(), data), named = setOf("1.csv")),
        )
    }
}
