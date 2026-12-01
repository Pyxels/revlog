package de.revlog.app.whatsnew

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WhatsNewTest {
    private val file =
        "# What's new\n\nPreamble with a ## inside.\n\n- not a note\n\n" +
            "## Unreleased\n\n- One coming.\n- Two coming.\n\n" +
            "## 0.6.0\n\n- Something new.\n\n## 0.5.0\n\nNothing user-facing.\n"

    private fun v(
        major: Int,
        minor: Int,
        patch: Int,
    ) = Version(major, minor, patch)

    private fun problemLines(text: String): List<Int> =
        when (val parsed = parseWhatsNew(text)) {
            is WhatsNewParse.Ok -> emptyList()
            is WhatsNewParse.Broken -> parsed.problems.map { it.line }
        }

    private fun parsed(text: String): WhatsNew = (parseWhatsNew(text) as WhatsNewParse.Ok).whatsNew

    @Test
    fun parsesTheSectionsNewestFirst() {
        val notes = parsed(file)
        assertEquals(listOf("One coming.", "Two coming."), notes.unreleased)
        assertEquals(
            listOf(Release(v(0, 6, 0), listOf("Something new.")), Release(v(0, 5, 0), emptyList())),
            notes.releases,
        )
    }

    @Test
    fun aVersionNeedsNotesOrTheMarkerButNotBoth() {
        assertEquals(listOf(3), problemLines("## Unreleased\n\n## 0.6.0\n\n## 0.5.0\n\nNothing user-facing.\n"))
        assertEquals(listOf(2), problemLines("## Unreleased\n## 0.5.0\n\n"))
        assertEquals(listOf(2), problemLines("## Unreleased\n## 0.5.0\n- A note.\nNothing user-facing.\n"))
        assertEquals(listOf(4), problemLines("## Unreleased\n## 0.5.0\nNothing user-facing.\nNothing user-facing.\n"))
        assertEquals(listOf(2), problemLines("## Unreleased\nNothing user-facing.\n## 0.5.0\nNothing user-facing.\n"))
    }

    @Test
    fun aStrayLineFails() {
        for (stray in listOf("Some text.", "-no space", "* a star", "# A title", "##", "Nothing user-facing")) {
            assertEquals(stray, listOf(4), problemLines("## Unreleased\n- Fine.\n\n$stray\n## 0.5.0\n- Fine.\n"))
        }
    }

    @Test
    fun aNoteIsOnePlainSentence() {
        val bad =
            listOf(
                "- ",
                "-  Leading space.",
                "- Trailing space. ",
                "- " + "a".repeat(MAX_NOTE_CHARS) + ".",
                "- An em \u2014 dash.",
                "- An en \u2013 dash.",
                "- A *bold* note.",
                "- A `code` note.",
                "- No full stop",
            )
        for (note in bad) {
            assertEquals(note, listOf(2), problemLines("## Unreleased\n$note\n## 0.5.0\n- Fine.\n"))
        }
        assertEquals(emptyList<Int>(), problemLines("## Unreleased\n- Ein Tüv, 5 km/h, 3.5 l.\n"))
    }

    @Test
    fun unreleasedComesFirstAndOnce() {
        assertEquals(listOf(1), problemLines("## 0.5.0\nNothing user-facing.\n"))
        assertEquals(listOf(1, 3), problemLines("## 0.6.0\n- A.\n## Unreleased\n## 0.5.0\nNothing user-facing.\n"))
        assertEquals(listOf(2), problemLines("## Unreleased\n## Unreleased\n## 0.5.0\nNothing user-facing.\n"))
        assertEquals(listOf(0), problemLines("# What's new\n\nNo sections.\n"))
        assertEquals(emptyList<Release>(), parsed("## Unreleased\n").releases)
    }

    @Test
    fun versionsGoStrictlyNewestFirst() {
        val order = { a: String, b: String ->
            problemLines("## Unreleased\n## $a\nNothing user-facing.\n## $b\nNothing user-facing.\n")
        }
        assertEquals(emptyList<Int>(), order("0.10.0", "0.9.0"))
        assertEquals(listOf(4), order("0.9.0", "0.10.0"))
        assertEquals(listOf(4), order("0.5.0", "0.5.0"))
        assertEquals(listOf(2), problemLines("## Unreleased\n## v0.5.0\n- A.\n"))
        assertEquals(listOf(2), problemLines("## Unreleased\n## 0.05.0\n- A.\n"))
    }

    @Test
    fun checkWantsTheAppsVersionAndNothingNewer() {
        val notes = parsed(file)
        assertEquals(emptyList<Problem>(), checkWhatsNew(notes, v(0, 6, 0)))
        assertEquals(1, checkWhatsNew(notes, v(0, 7, 0)).size)
        assertEquals(1, checkWhatsNew(notes, v(0, 5, 0)).size)
    }

    @Test
    fun unseenStartsAfterTheLastSeenVersion() {
        val releases =
            listOf(
                Release(v(0, 9, 0), listOf("Nine.")),
                Release(v(0, 8, 0), listOf("Eight.")),
                Release(v(0, 7, 0), emptyList()),
                Release(v(0, 6, 0), listOf("Six.")),
            )
        assertEquals(
            listOf(v(0, 8, 0)),
            unseenReleases(releases, lastSeen = v(0, 6, 0), current = v(0, 8, 0)).map { it.version },
        )
        assertEquals(
            listOf(v(0, 9, 0), v(0, 8, 0)),
            unseenReleases(releases, lastSeen = v(0, 6, 0), current = v(0, 9, 0)).map { it.version },
        )
        assertEquals(emptyList<Release>(), unseenReleases(releases, lastSeen = v(0, 9, 0), current = v(0, 9, 0)))
        assertEquals(emptyList<Release>(), unseenReleases(releases, lastSeen = v(1, 0, 0), current = v(0, 9, 0)))
        assertEquals(emptyList<Release>(), unseenReleases(releases, lastSeen = null, current = v(0, 9, 0)))
        assertEquals(
            listOf(v(0, 8, 0), v(0, 6, 0)),
            pastReleases(releases, v(0, 8, 0)).map { it.version },
        )
    }

    @Test
    fun versionParsing() {
        assertEquals(v(1, 20, 3), Version.parse("1.20.3"))
        for (text in listOf("", "1.2", "1.2.3.4", "v1.2.3", "01.2.3", " 1.2.3", "1.2.3-rc1")) {
            assertNull(text, Version.parse(text))
        }
    }

    /** The repository's own file, as the build bundles it, against version.txt: the build's check. */
    @Test
    fun theRepositoryFileHoldsTheRulesAndTheAppsVersion() {
        val path = requireNotNull(System.getProperty("revlog.whatsNew")) { "revlog.whatsNew is not set" }
        val version = requireNotNull(Version.parse(System.getProperty("revlog.version").orEmpty()))
        val problems =
            when (val parsed = parseWhatsNew(File(path).readText())) {
                is WhatsNewParse.Ok -> checkWhatsNew(parsed.whatsNew, version)
                is WhatsNewParse.Broken -> parsed.problems
            }
        assertTrue(problems.joinToString("\n") { "WHATS-NEW.md:${it.line}: ${it.message}" }, problems.isEmpty())
    }
}
