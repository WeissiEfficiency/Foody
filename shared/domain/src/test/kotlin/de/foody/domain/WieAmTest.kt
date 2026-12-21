package de.foody.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regel 51: Von welchem Tag „Wie gestern“ eine leere Mahlzeit übernimmt. */
class WieAmTest {
    private val mi = LocalDate.of(2026, 12, 23)

    @Test
    fun gesternWennGesternEtwasDaWar() {
        assertEquals(mi.minusDays(1), WieAm.quelle(mi, listOf(mi.minusDays(3), mi.minusDays(1))))
    }

    @Test
    fun sonstDerJuengsteTagDerLetztenWoche() {
        assertEquals(mi.minusDays(2), WieAm.quelle(mi, listOf(mi.minusDays(7), mi.minusDays(2))))
        assertEquals(mi.minusDays(7), WieAm.quelle(mi, listOf(mi.minusDays(7))))
    }

    @Test
    fun nurBisHeuteAngeboten() {
        assertTrue(WieAm.angeboten(mi, heute = mi))
        assertTrue(WieAm.angeboten(mi.minusDays(5), heute = mi))
        assertFalse(WieAm.angeboten(mi.plusDays(1), heute = mi))
    }

    @Test
    fun nichtsAelteresAlsEineWocheUndNichtsAusDerZukunft() {
        assertNull(WieAm.quelle(mi, listOf(mi.minusDays(8), mi, mi.plusDays(1))))
        assertNull(WieAm.quelle(mi, emptyList()))
    }
}
