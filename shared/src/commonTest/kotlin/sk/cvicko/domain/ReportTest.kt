package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReportTest {
    private val md = serverFixture().journal().buildReport(WS, LocalDate(2026, 12, 6))

    private fun section(title: String): String = md.split("## ").firstOrNull { it.startsWith(title) } ?: ""

    @Test
    fun headerAndBody() {
        assertContains(md, "# Týždeň 30. 11. 2026 – 6. 12. 2026 (2026-W49)")
        assertContains(md, "**Tréningy:** 3 z 6")
        assertContains(md, "váha 91,4 kg (−0,6 kg)")
        assertContains(md, "pás 97 cm (−1 cm)")
    }

    @Test
    fun categories() {
        assertContains(section("Progres"), "Drep / goblet drep: 82,5 kg × 9")
        assertContains(section("Stagnácia"), "Tlaky na lavici")
        assertContains(section("Stagnácia"), "Príťahy činky v predklone")
        assertContains(section("Bez zmeny"), "Plank: 55 s")
        assertContains(section("Prvý záznam"), "Hip thrust: 60 kg × 12")
    }

    @Test
    fun cardioAndMissing() {
        assertContains(
            section("Kardio"),
            "Plávanie – intervaly: 1× · 55 min (+5 min) · 2,4 km (+0,2 km) · náročnosť Ø 7",
        )
        val missing = section("Nevykonané")
        assertContains(missing, "Pallof press")
        assertFalse("Lezenie" in missing) // zábava sa nevyžaduje
    }

    @Test
    fun emptyWeek() {
        val empty = Fixture().journal().buildReport(WS, LocalDate(2026, 12, 6))
        assertContains(empty, "**Tréningy:** 0 z 6 plánovaných")
        assertTrue(empty.trimEnd().endsWith("_Tento týždeň bez záznamov._"))
    }

    @Test
    fun missedDaysInHeader() {
        val j = serverFixture().journal(startDate = LocalDate(2026, 11, 1))
        val md = j.buildReport(WS, LocalDate(2026, 12, 7))
        // St lezenie, Pi voľno, So bicykel, Ne plávanie -> vynechané St, So, Ne
        assertContains(md, "vynechané dni: 3")
    }

    /** Výstup `server/app/report.py` pre rovnaké dáta – report musí byť zhodný do znaku. */
    @Test
    fun matchesServerOutput() {
        assertEquals(SERVER_REPORT, md)
    }
}

private val SERVER_REPORT = """
# Týždeň 30. 11. 2026 – 6. 12. 2026 (2026-W49)

**Tréningy:** 3 z 6 plánovaných — Po 🏋️ Sila A 🔴 · Ut 🏊 Plávanie – intervaly 🟢 · Št 💪 Sila B 🔴

**Dodržanie:** 🟢 1 · 🟠 0 · 🔴 2

**Telo:** váha 91,4 kg (−0,6 kg) · pás 97 cm (−1 cm)

## Progres
- Drep / goblet drep: 82,5 kg × 9 (predtým 82,5 kg × 8) — osobné maximum

## Stagnácia (3+ týždne bez zlepšenia)
- Príťahy činky v predklone: 60 kg × 9, maximum 60 kg × 10, 3 týždne bez zlepšenia
- Tlaky na lavici: 70 kg × 8, maximum 70 kg × 8, 3 týždne bez zlepšenia

## Bez zmeny
- Plank: 55 s

## Prvý záznam
- Hip thrust: 60 kg × 12

## Kardio a ostatné
- Plávanie – intervaly: 1× · 55 min (+5 min) · 2,4 km (+0,2 km) · náročnosť Ø 7

## Nevykonané z plánu
- Bicykel – dlhá jazda
- Bulharský drep
- Dead bug
- Pallof press
- Plávanie – pokojné
- Skoky na debnu
- Tlaky jednoručiek nad hlavu
- Vonkajšia rotácia ramena s gumou
- Výpady do strany
""".removePrefix("\n")
