package sk.cvicko.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WhatsNewTest {
    private val md = """
        # Changelog

        ## [Unreleased]

        ### Added

        - Not released yet.

        ## [1.3.0] - 2027-02-01

        ### Added

        - Notes per activity, with a badge
          that shows how many there are.

        ## [1.2.1] - 2027-01-10

        ### Fixed

        - The `calendar` shows the right day.

        ## [1.2.0] - 2027-01-01

        ### Added

        - Exercise library.

        ### Changed

        - Fresh installs start empty.

        ## [1.1.0] - 2026-12-20

        ### Added

        - Something older.

        [Unreleased]: https://github.com/tomas321/cvicko/compare/v1.3.0...HEAD
        [1.3.0]: https://github.com/tomas321/cvicko/compare/v1.2.1...v1.3.0
    """.trimIndent()

    private val log = parseChangelog(md)
    private fun versions(d: WhatsNewDecision) = d.releases.map { it.version.toString() }

    @Test
    fun parsesVersions() {
        assertEquals(AppVersion(1, 2, 0, 2), AppVersion.parse("1.2.0-rc2"))
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("v1.2.0"))
        assertNull(AppVersion.parse("1.2"))
        assertNull(AppVersion.parse(""))
        assertTrue(AppVersion.parse("1.2.0-rc9")!! < AppVersion.parse("1.2.0")!!)
        assertTrue(AppVersion.parse("1.10.0")!! > AppVersion.parse("1.9.3")!!)
    }

    @Test
    fun parsesChangelogWithoutUnreleasedAndLinks() {
        assertEquals(listOf("1.3.0", "1.2.1", "1.2.0", "1.1.0"), log.map { it.version.toString() })
        assertEquals("2027-02-01", log[0].date)
        assertEquals("### Added\n\n- Notes per activity, with a badge that shows how many there are.", log[0].body)
        assertEquals("### Fixed\n\n- The calendar shows the right day.", log[1].body)
        assertEquals("### Added\n\n- Something older.", log[3].body)
    }

    @Test
    fun releaseCandidateSectionsMergeIntoTheirFinalRelease() {
        val withRcs = parseChangelog(
            """
            ## [1.2.0] - 2027-01-01

            First minor release.

            ### Added

            - Library.

            ### Internal

            - CI tweak.

            ## [1.2.0-rc2] - 2026-12-09

            Second candidate.

            ### Fixed

            - Crash.

            ### Internal

            - Workflow.

            ## [1.1.1] - 2026-12-05

            ### Internal

            - Only build changes.

            ## [1.2.0-rc1] - 2026-12-09

            ### Added

            - Prefill.

            ## [1.3.0-rc1] - 2026-12-30

            ### Added

            - Not final yet.
            """.trimIndent(),
        )
        // 1.1.1 má len Internal → vynechá sa; úvod a Internal sa neukazujú
        assertEquals(listOf("1.2.0"), withRcs.map { it.version.toString() })
        assertEquals(
            "### Added\n\n- Library.\n- Prefill.\n\n### Fixed\n\n- Crash.",
            withRcs[0].body,
        )
    }

    @Test
    fun minorUpdateShowsEverythingSinceLastSeen() {
        val d = decideWhatsNew(log, "1.3.0", "1.1.0", existingInstall = true)
        assertEquals(listOf("1.3.0", "1.2.1", "1.2.0"), versions(d))
        assertEquals("1.3.0", d.remember)
        assertEquals(listOf("1.2.0"), versions(decideWhatsNew(log, "1.2.0", "1.1.0", true)))
    }

    @Test
    fun patchUpdateIsSilentButRemembered() {
        val d = decideWhatsNew(log, "1.2.1", "1.2.0", existingInstall = true)
        assertTrue(d.releases.isEmpty())
        assertEquals("1.2.1", d.remember)
        // po tichom patchi ukáže ďalšia minor verzia len to, čo je novšie
        assertEquals(listOf("1.3.0"), versions(decideWhatsNew(log, "1.3.0", "1.2.1", true)))
    }

    @Test
    fun releaseCandidatesShowNothingAndRememberNothing() {
        val d = decideWhatsNew(log, "1.3.0-rc2", "1.2.0", existingInstall = true)
        assertTrue(d.releases.isEmpty())
        assertNull(d.remember)
    }

    @Test
    fun freshInstallOnlyRemembers() {
        val d = decideWhatsNew(log, "1.3.0", null, existingInstall = false)
        assertTrue(d.releases.isEmpty())
        assertEquals("1.3.0", d.remember)
    }

    @Test
    fun firstVersionWithPopupOnExistingInstallShowsCurrentMinor() {
        assertEquals(listOf("1.2.0"), versions(decideWhatsNew(log, "1.2.0", null, existingInstall = true)))
        assertEquals(listOf("1.2.1", "1.2.0"), versions(decideWhatsNew(log, "1.2.1", null, existingInstall = true)))
    }

    @Test
    fun sameOrOlderVersionDoesNothing() {
        assertEquals(WhatsNewDecision(emptyList(), null), decideWhatsNew(log, "1.3.0", "1.3.0", true))
        assertEquals(WhatsNewDecision(emptyList(), null), decideWhatsNew(log, "1.2.0", "1.3.0", true))
        assertEquals(WhatsNewDecision(emptyList(), null), decideWhatsNew(log, "", "1.3.0", true))
    }
}
