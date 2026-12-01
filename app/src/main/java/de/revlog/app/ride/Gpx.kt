package de.revlog.app.ride

import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Writes a stored ride as GPX 1.1 to [out]: [title] as the name of the file and the track, [start] as the file's
 * time, one `trkseg` per segment of [track] (empty segments left out). Coordinates carry 7 decimals (about 1 cm),
 * elevation 1 decimal, times are UTC to the second. Lines end with `\n`.
 */
fun writeGpx(
    out: Appendable,
    title: String,
    start: Instant,
    track: Track,
) {
    out.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    out.append(
        "<gpx version=\"1.1\" creator=\"revlog\" xmlns=\"http://www.topografix.com/GPX/1/1\" " +
            "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" " +
            "xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd\">\n",
    )
    val name = escapeXml(title)
    out.append("  <metadata>\n")
    if (name.isNotBlank()) out.append("    <name>").append(name).append("</name>\n")
    out.append("    <time>").append(gpxTime(start)).append("</time>\n")
    out.append("  </metadata>\n")
    out.append("  <trk>\n")
    if (name.isNotBlank()) out.append("    <name>").append(name).append("</name>\n")
    for (segment in track.filter { it.isNotEmpty() }) {
        out.append("    <trkseg>\n")
        for (point in segment) {
            out
                .append("      <trkpt lat=\"")
                .append(decimal(point.lat, 7))
                .append("\" lon=\"")
                .append(decimal(point.lon, 7))
                .append("\">\n")
            point.elevation?.let { out.append("        <ele>").append(decimal(it, 1)).append("</ele>\n") }
            out.append("        <time>").append(gpxTime(point.time)).append("</time>\n")
            out.append("      </trkpt>\n")
        }
        out.append("    </trkseg>\n")
    }
    out.append("  </trk>\n")
    out.append("</gpx>\n")
}

/** [writeGpx] into a String. */
fun gpx(
    title: String,
    start: Instant,
    track: Track,
): String = buildString { writeGpx(this, title, start, track) }

/**
 * [text] escaped for XML element content and attribute values. Characters XML 1.0 does not allow (control
 * characters other than tab, line feed and carriage return, unpaired surrogates, U+FFFE and U+FFFF) are dropped.
 */
internal fun escapeXml(text: String): String =
    buildString(text.length) {
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            i += Character.charCount(codePoint)
            when (codePoint) {
                '&'.code -> append("&amp;")
                '<'.code -> append("&lt;")
                '>'.code -> append("&gt;")
                '"'.code -> append("&quot;")
                '\''.code -> append("&apos;")
                else -> if (allowedInXml(codePoint)) appendCodePoint(codePoint)
            }
        }
    }

/** The XML 1.0 `Char` production; an unpaired surrogate arrives here as itself and is not allowed. */
private fun allowedInXml(codePoint: Int): Boolean =
    codePoint == 0x9 ||
        codePoint == 0xA ||
        codePoint == 0xD ||
        codePoint in 0x20..0xD7FF ||
        codePoint in 0xE000..0xFFFD ||
        codePoint in 0x10000..0x10FFFF

private fun gpxTime(instant: Instant): String =
    DateTimeFormatter.ISO_INSTANT.format(instant.truncatedTo(ChronoUnit.SECONDS))

private fun decimal(
    value: Double,
    places: Int,
): String = String.format(Locale.ROOT, "%.${places}f", value)
