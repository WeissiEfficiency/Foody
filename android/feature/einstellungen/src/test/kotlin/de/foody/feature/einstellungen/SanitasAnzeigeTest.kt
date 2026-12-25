package de.foody.feature.einstellungen

import de.foody.core.data.sanitas.SanitasLage
import de.foody.core.data.sanitas.SanitasStand
import de.foody.domain.Wochenziel
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Was unter dem Schalter „Tagesziel aus Sanitas“ steht (Regel 61): in jedem Fall ein Satz, welches Ziel gilt und warum. */
class SanitasAnzeigeTest {
    private val montag = LocalDate.of(2026, 12, 21)
    private val ziele = listOf(Wochenziel(montag, 2150))

    private fun text(lage: SanitasLage?, ziele: List<Wochenziel> = emptyList(), eigenes: Int? = 2000) =
        sanitasAnzeige(SanitasStand(true, lage, ziele), eigenes, montag).text

    @Test
    fun ausgeschaltetNichts() {
        assertEquals(SanitasAnzeige(), sanitasAnzeige(SanitasStand(false, null, ziele), 2000, montag))
    }

    @Test
    fun ohneZielGiltDasEigene() {
        assertEquals(SanitasTexte.VERALTET, text(SanitasLage.VERALTET))
        assertEquals(SanitasTexte.NICHT_INSTALLIERT, text(SanitasLage.NICHT_INSTALLIERT))
        assertEquals(SanitasTexte.FREMD, text(SanitasLage.FREMD))
        assertEquals(SanitasTexte.NICHT_LESBAR, text(SanitasLage.NICHT_LESBAR))
        assertEquals(SanitasTexte.OHNE_ZIEL, text(SanitasLage.GELESEN))
        for (lage in SanitasLage.entries) {
            assertNull(sanitasAnzeige(SanitasStand(true, lage), 2000, montag).kcal)
            assertTrue("eigenes Ziel" in assertNotNull(text(lage)), "$lage")
        }
    }

    /** Das erste Ziel gilt erst ab nächster Woche. */
    @Test
    fun ersteWocheKommtNoch() {
        val a = sanitasAnzeige(SanitasStand(true, SanitasLage.GELESEN, ziele), 2000, montag.minusDays(1))
        assertEquals(SanitasAnzeige(true, null, SanitasTexte.OHNE_ZIEL), a)
    }

    @Test
    fun mitZiel() {
        assertEquals("Ändern kannst du es in Sanitas. Dein eigenes Ziel (2.000 kcal) bleibt gespeichert.", text(SanitasLage.GELESEN, ziele))
        assertEquals("Ändern kannst du es in Sanitas.", text(null, ziele, eigenes = null))
        assertEquals("Sanitas ließ sich gerade nicht lesen. Es gilt das zuletzt gelesene Ziel.", text(SanitasLage.NICHT_LESBAR, ziele, eigenes = null))
        assertEquals(2150, sanitasAnzeige(SanitasStand(true, SanitasLage.GELESEN, ziele), 2000, montag).kcal)
    }
}
