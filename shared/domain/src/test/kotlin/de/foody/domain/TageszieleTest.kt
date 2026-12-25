package de.foody.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 61: welches Tagesziel an welchem Tag gilt, und welche Zeilen aus Sanitas Foody annimmt. */
class TageszieleTest {
    private val montag = LocalDate.of(2026, 12, 21)
    private val erlaubt = 500..10_000
    private val ziele = Tagesziele(2000, listOf(Wochenziel(montag.minusWeeks(1), 2340), Wochenziel(montag, 2280)))

    @Test
    fun jeTagDasZielDasDamalsGalt() {
        assertEquals(2340, ziele.am(montag.minusDays(1)))
        assertEquals(2280, ziele.am(montag))
        assertEquals(2280, ziele.am(montag.plusDays(6)))
        // Neue Woche, Sanitas noch nicht geöffnet: Das letzte gilt weiter
        assertEquals(2280, ziele.am(montag.plusDays(20)))
    }

    @Test
    fun vorDemErstenAbGiltDasEigene() {
        val davor = montag.minusDays(8)
        assertEquals(2000, ziele.am(davor))
        assertNull(ziele.ausSanitas(davor))
        assertNull(ziele.copy(eigenes = null).am(davor))
        assertEquals(2340, ziele.copy(eigenes = null).am(montag.minusWeeks(1)))
    }

    @Test
    fun ohneSanitasGiltDasEigene() {
        assertEquals(1800, Tagesziele(1800).am(montag))
        assertNull(Tagesziele(null).am(montag))
    }

    @Test
    fun ueberMehrereTage() {
        val woche = (0L..6L).map { montag.plusDays(it) }
        assertEquals(ZielSchnitt(2280, einheitlich = true), ziele.ueber(woche))
        // (2.340 + 2.280 + 2.280) ÷ 3 = 2.300
        assertEquals(ZielSchnitt(2300, einheitlich = false), ziele.ueber(listOf(montag.minusDays(1), montag, montag.plusDays(1))))
        // (2.000 + 2.001) ÷ 2 = 2.000,5, kaufmännisch 2.001
        assertEquals(ZielSchnitt(2001, einheitlich = false), Tagesziele(2000, listOf(Wochenziel(montag, 2001))).ueber(listOf(montag.minusDays(1), montag)))
        assertNull(ziele.ueber(emptyList()))
        // Einem Tag fehlt das Ziel: kein Durchschnitt, der nur für einen Teil stimmt
        assertNull(ziele.copy(eigenes = null).ueber(listOf(montag.minusDays(8), montag)))
    }

    @Test
    fun gueltigeZeile() {
        assertEquals(Wochenziel(montag, 2340), Tagesziele.zeile("2026-12-21", 2340, erlaubt))
        assertEquals(Wochenziel(montag, 500), Tagesziele.zeile("2026-12-21", 500, erlaubt))
        assertEquals(Wochenziel(montag, 10_000), Tagesziele.zeile("2026-12-21", 10_000, erlaubt))
    }

    @Test
    fun kaputteZeilenFallenWeg() {
        for (ab in listOf(null, "", "21.12.2026", "2026-12-32", "2026-02-30", "2026-1-5", "+12026-12-21", "2026-12-21T00:00", " 2026-12-21", "٢٠٢٦-١٢-٢١")) {
            assertNull(Tagesziele.zeile(ab, 2340, erlaubt), "Datum $ab")
        }
        // Long.MAX_VALUE und 2^32 + 2.000: Abgeschnitten auf Int wäre das ein gültiges Ziel
        for (kcal in listOf(null, 0L, -2340L, 499L, 10_001L, Long.MAX_VALUE, 4_294_969_296L)) {
            assertNull(Tagesziele.zeile("2026-12-21", kcal, erlaubt), "kcal $kcal")
        }
    }

    @Test
    fun geordnetNachDatumUndJeDatumEins() {
        val a = Wochenziel(montag, 2280)
        val b = Wochenziel(montag.minusWeeks(1), 2340)
        assertEquals(listOf(b, a), Tagesziele.geordnet(listOf(a, b)))
        assertEquals(listOf(Wochenziel(montag, 2100)), Tagesziele.geordnet(listOf(a, Wochenziel(montag, 2100))))
    }
}
