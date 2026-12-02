package de.foody.core.designsystem.stil.grauen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Wo der Nebel steht und welche Seite unter ihm liegt (Schritt 3, Ominös). */
class NebelTest {
    /** Der Weg zwischen zwei Seiten ist für beide derselbe, gleich in welche Richtung gewischt wird. */
    @Test
    fun wegFuerBeideSeitenGleich() {
        assertEquals(0.3f, nebelWeg(0.3f), 1e-5f)
        assertEquals(0.3f, nebelWeg(-0.7f), 1e-5f)
        assertEquals(0f, nebelWeg(0f))
    }

    /** Bis zur Mitte liegt die linke Seite unter dem Nebel, danach die rechte; nie beide. */
    @Test
    fun nurEineSeiteSichtbar() {
        assertTrue(nebelSichtbar(0.3f))
        assertFalse(nebelSichtbar(-0.7f))
        assertFalse(nebelSichtbar(0.6f))
        assertTrue(nebelSichtbar(-0.4f))
        assertTrue(nebelSichtbar(0f))
        assertFalse(nebelSichtbar(-1f))
    }

    /** In Ruhe kein Nebel, in der Mitte voller; zu Beginn und am Ende blendet er weich ein und aus. */
    @Test
    fun nebelNurUnterwegs() {
        assertEquals(0f, nebelHuelle(0f))
        assertEquals(1f, nebelHuelle(0.5f))
        assertTrue(nebelHuelle(0.05f) in 0.01f..0.99f)
        assertEquals(0f, nebelHuelle(1f))
    }
}
