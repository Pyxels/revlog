package de.revlog.app.whatsnew

// The format of WHATS-NEW.md: a few plain notes per version, newest first, with the notes of the next release under
// "## Unreleased". The build bundles the file into the APK; parseWhatsNew reads it and holds its rules, checkWhatsNew
// ties it to the app's version (run by a unit test, so `just check` fails on a broken file).

/** The line of a version that has nothing a user sees or does. */
const val NOTHING_USER_FACING = "Nothing user-facing."

/** The longest note, in characters. */
const val MAX_NOTE_CHARS = 160

private const val UNRELEASED = "Unreleased"
private const val HEADING = "## "
private const val NOTE = "- "

/** A version `X.Y.Z`. */
data class Version(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<Version> {
    override fun compareTo(other: Version): Int =
        compareValuesBy(this, other, Version::major, Version::minor, Version::patch)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val Plain = Regex("""(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})""")

        /** Three decimal numbers joined by dots, without leading zeros; null for anything else. */
        fun parse(text: String): Version? =
            Plain.matchEntire(text)?.destructured?.let { (major, minor, patch) ->
                Version(major.toInt(), minor.toInt(), patch.toInt())
            }
    }
}

/** One released version's notes; empty [notes] is a version with nothing to show. */
data class Release(
    val version: Version,
    val notes: List<String>,
)

/** The parsed file. [releases] are newest first. */
data class WhatsNew(
    val unreleased: List<String>,
    val releases: List<Release>,
)

/** A rule the file breaks: its 1-based line (0 for the whole file) and what is wrong. */
data class Problem(
    val line: Int,
    val message: String,
)

/** The file read, or every rule it breaks. */
sealed interface WhatsNewParse {
    data class Ok(
        val whatsNew: WhatsNew,
    ) : WhatsNewParse

    data class Broken(
        val problems: List<Problem>,
    ) : WhatsNewParse
}

private class Section(
    val line: Int,
    /** Null for Unreleased. */
    val version: Version?,
) {
    val notes = mutableListOf<String>()
    var marker = false
}

/**
 * Reads the file. Everything before the first `## ` line is ignored; then `## Unreleased` once, then the versions
 * strictly newest first, each with notes (`- ` and one sentence) or `Nothing user-facing.`. Every problem is
 * reported, not only the first.
 */
fun parseWhatsNew(text: String): WhatsNewParse {
    val problems = mutableListOf<Problem>()
    val unreleased = mutableListOf<String>()
    val releases = mutableListOf<Release>()
    var section: Section? = null
    var anySection = false
    var newest: Version? = null

    fun close(done: Section) {
        val version = done.version
        if (version == null) {
            unreleased += done.notes
            return
        }
        when {
            done.notes.isNotEmpty() && done.marker -> {
                problems += Problem(done.line, "a version holds notes or \"$NOTHING_USER_FACING\", not both")
            }

            done.notes.isEmpty() && !done.marker -> {
                problems += Problem(done.line, "a version holds notes or \"$NOTHING_USER_FACING\", it is empty")
            }
        }
        releases += Release(version, done.notes.toList())
    }

    text.lines().forEachIndexed { index, raw ->
        val n = index + 1
        val line = raw.removeSuffix("\r")
        if (line.startsWith(HEADING)) {
            section?.let(::close)
            val title = line.removePrefix(HEADING)
            val version = Version.parse(title)
            section =
                when {
                    title == UNRELEASED -> {
                        if (anySection) problems += Problem(n, "\"## Unreleased\" comes first and only once")
                        Section(n, null)
                    }

                    version != null -> {
                        if (!anySection) problems += Problem(n, "the first section is \"## Unreleased\"")
                        if (newest?.let { version >= it } == true) {
                            problems += Problem(n, "versions go newest first, each once")
                        }
                        newest = version
                        Section(n, version)
                    }

                    else -> {
                        problems += Problem(n, "a heading is \"## Unreleased\" or \"## X.Y.Z\"")
                        null
                    }
                }
            anySection = true
            return@forEachIndexed
        }
        if (!anySection || line.isBlank()) return@forEachIndexed
        // The lines of a heading that does not read are not checked
        val current = section ?: return@forEachIndexed
        when {
            line.startsWith(NOTE) -> {
                val note = line.removePrefix(NOTE)
                noteProblem(note)?.let { problems += Problem(n, it) }
                current.notes += note
            }

            line == NOTHING_USER_FACING -> {
                if (current.version == null) {
                    problems += Problem(n, "Unreleased never holds \"$NOTHING_USER_FACING\"")
                } else if (current.marker) {
                    problems += Problem(n, "\"$NOTHING_USER_FACING\" stands once")
                }
                current.marker = true
            }

            else -> {
                problems += Problem(n, "a line here is a note starting with \"- \", or \"$NOTHING_USER_FACING\"")
            }
        }
    }
    section?.let(::close)
    if (!anySection) problems += Problem(0, "the file has no \"## Unreleased\" section")
    return if (problems.isEmpty()) {
        WhatsNewParse.Ok(WhatsNew(unreleased, releases))
    } else {
        WhatsNewParse.Broken(problems.sortedBy { it.line })
    }
}

/** The rule a note breaks, if any: one plain sentence on one line. */
private fun noteProblem(note: String): String? =
    when {
        note.isBlank() -> "a note is not empty"
        note.trim() != note -> "a note has no space at its start or end"
        note.length > MAX_NOTE_CHARS -> "a note is at most $MAX_NOTE_CHARS characters"
        note.any { it == '\u2013' || it == '\u2014' } -> "a note has no em or en dash"
        note.any { it in "{}*`" } -> "a note has no {, }, * or backtick"
        !note.endsWith('.') -> "a note is one sentence ending in a full stop"
        else -> null
    }

/** Ties the file to the app's version: [current] has a section and no section is newer. */
fun checkWhatsNew(
    whatsNew: WhatsNew,
    current: Version,
): List<Problem> =
    buildList {
        if (whatsNew.releases.none { it.version == current }) {
            add(
                Problem(0, "the app's version $current has no section"),
            )
        }
        whatsNew.releases
            .filter { it.version > current }
            .forEach { add(Problem(0, "the section ${it.version} is newer than the app's version $current")) }
    }

/** The versions up to [current] that have notes, newest first: what Settings, About lists. */
fun pastReleases(
    releases: List<Release>,
    current: Version,
): List<Release> = releases.filter { it.version <= current && it.notes.isNotEmpty() }

/**
 * The versions with notes after [lastSeen] up to [current], newest first: what the overview shows after an update.
 * Nothing without a last seen version (the app stores one at its first start).
 */
fun unseenReleases(
    releases: List<Release>,
    lastSeen: Version?,
    current: Version,
): List<Release> = pastReleases(releases, current).filter { lastSeen != null && it.version > lastSeen }
