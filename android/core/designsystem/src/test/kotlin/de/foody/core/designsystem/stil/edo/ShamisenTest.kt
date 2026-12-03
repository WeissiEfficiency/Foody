package de.foody.core.designsystem.stil.edo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Der Shamisen-Ton beim Blättern im Edo (Schritt 6b): jedes Kapitel ein eigener Ton, aufsteigend. */
class ShamisenTest {
    /** Heute klingt im Grundton, die anderen höher; alle Raten kann `SoundPool` (0,5 bis 2). */
    @Test
    fun jedesKapitelEinEigenerTon() {
        val raten = (0..3).map(::shamisenRate)
        assertEquals(1f, raten[0])
        raten.zipWithNext().forEach { (a, b) -> assertTrue(b > a, "$raten") }
        raten.forEach { assertTrue(it in 0.5f..2f, "$raten") }
    }
}
