package com.clubtv.signage.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** On four real rows of hockey.be (program-sample.html): played, upcoming, another club at our venue, no club/logo. */
class ProgramParserTest {

    private val html = javaClass.classLoader!!.getResource("program-sample.html")!!.readText()

    @Test
    fun keepsOnlyTheClubsMatches() {
        val matches = ProgramParser.parse(html, "namur")
        // The row "Ciney – Old Club" is only found because it is played at Namur's venue.
        assertEquals(3, matches.size)
        assertTrue(matches.none { it.home.club == "Ciney" })
    }

    @Test
    fun readsAPlayedMatch() {
        val m = ProgramParser.parse(html, "Namur").first()
        assertEquals(LocalDateTime.of(2026, 11, 28, 10, 0), m.at)
        assertEquals("Reg. 3 E", m.poule)
        assertEquals("Deers Team", m.home.club)
        assertEquals("Deers Team U14B-1", m.home.team)
        assertEquals("Namur U14B-3", m.away.team)
        assertEquals(3, m.homeScore)
        assertEquals(3, m.awayScore)
        assertTrue(m.played)
        assertEquals("Fouron-Saint-Martin", m.city)
        assertTrue(m.home.logo!!.startsWith("https://www.hockey.be/files/"))
        // The original, lossless PNG (the app shrinks it itself), not the lossy WebP.
        assertTrue(m.home.logo!!.endsWith(".png"))
        assertTrue(m.home.logo!!.contains("_AUTOxAUTO_"))
        // The space of the club folder stays encoded, the entity is decoded.
        assertTrue(m.home.logo!!.contains("Deers%20Team"))
    }

    @Test
    fun readsAnUpcomingMatch() {
        val m = ProgramParser.parse(html, "Namur")[1]
        assertEquals(LocalDateTime.of(2027, 1, 2, 10, 45), m.at)
        assertFalse(m.played)
        assertNull(m.homeScore)
    }

    @Test
    fun teamWithoutClubOrLogo() {
        val m = ProgramParser.parse(html, "Namur")[2]
        assertNull(m.home.club)
        assertEquals("Rasante M-1", m.home.team)
        assertNull(m.home.logo)
        assertEquals("Namur", m.away.club)
    }

    @Test
    fun clubMatchingIgnoresCaseAndAccentsButNotOtherClubs() {
        assertTrue(ProgramParser.isClub(FedTeam("Namur", "Namur D-1", null), ProgramParser.normalize(" NAMUR ")))
        assertTrue(ProgramParser.isClub(FedTeam(null, "Namur M-1", null), "namur"))
        assertFalse(ProgramParser.isClub(FedTeam("Namurois", "Namurois M-1", null), "namur"))
        assertTrue(ProgramParser.isClub(FedTeam("Orée", "Orée U10B-4", null), ProgramParser.normalize("oree")))
    }

    @Test
    fun frenchDates() {
        assertEquals(LocalDate.of(2027, 2, 1), ProgramParser.parseDate("01 févr. 2027"))
        assertEquals(LocalDate.of(2026, 12, 2), ProgramParser.parseDate("02 déc. 2026"))
        assertEquals(LocalDate.of(2026, 9, 12), ProgramParser.parseDate("12 sept. 2026"))
        assertEquals(LocalDate.of(2027, 8, 15), ProgramParser.parseDate("15 août 2027"))
        assertEquals(LocalDate.of(2027, 3, 7), ProgramParser.parseDate("07 mars 2027"))
        assertEquals(LocalDate.of(2027, 7, 3), ProgramParser.parseDate("03 juil. 2027"))
        assertNull(ProgramParser.parseDate("Date"))
    }

    @Test
    fun answerChecks() {
        assertTrue(Federation.looksLikeProgram(html))
        val empty = "<p class=\"mt-10\">Aucun résultat trouvé pour les filtres sélectionnés.</p><footer>© 2026</footer>"
        assertTrue(Federation.looksLikeProgram(empty))
        assertFalse(Federation.looksLikeProgram("<!DOCTYPE html><html><head><title>Just a moment...</title></head></html>"))
        assertEquals(3019, Federation.programTypeIn("<a href=\"https://www.hockey.be/fr/competition/download-program?programType=3019&search=namur\">"))
    }

    @Test
    fun periodIsBelgianDays() {
        val url = Federation.dataUrl(3019, "namur", LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 31))
        // 18 Dec 2026 00:00 CET = 1797548400; 31 Dec 2026 23:59:59 CET = 1798757999.
        assertTrue(url, url.endsWith("programType=3019&search=namur&period=1797548400+-+1798757999"))
    }

    @Test
    fun initials() {
        assertEquals("LL", MatchSync.initials("Louvain-La-Neuve"))
        assertEquals("NA", MatchSync.initials("Namur"))
        assertEquals("WD", MatchSync.initials("Waterloo Ducks"))
    }
}
