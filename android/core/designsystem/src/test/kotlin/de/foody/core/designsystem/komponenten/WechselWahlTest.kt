package de.foody.core.designsystem.komponenten

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Die zufällige Wahl der Übergangsart je Wechsel (Anime, Edo, Kreuzer). */
class WechselWahlTest {
    private enum class Art { A, B }

    /** Ein Wechsel bleibt bei seiner Art, solange gewischt wird, auch wenn der Finger hin und her geht. */
    @Test
    fun artBleibtUnterwegs() {
        val wahl = WechselWahl(Art.entries, Random(1))
        val art = wahl.naechster(unterwegs = true)
        repeat(10) { assertEquals(art, wahl.naechster(unterwegs = true)) }
    }

    /** Beide Arten kommen vor, zufällig je Wechsel, aber nie dreimal hintereinander dieselbe. */
    @Test
    fun zufaelligAberNieDreimalGleich() {
        val wahl = WechselWahl(Art.entries, Random(7))
        val folge = (1..200).map {
            wahl.naechster(unterwegs = false)
            wahl.naechster(unterwegs = true)
        }
        assertEquals(Art.entries.toSet(), folge.toSet())
        folge.windowed(3).forEach { assertTrue(it.toSet().size > 1, "dreimal ${it.first()}") }
    }

    private enum class Drei { HAUPT, NEBEN1, NEBEN2 }

    /** Mit Gewichten (Kreuzer: Warp 3, Schott 1, Scan 1) kommt die Hauptart meist, die anderen auch, nie dreimal gleich. */
    @Test
    fun gewichteteWahl() {
        val wahl = WechselWahl(Drei.entries, Random(11)) { if (it == Drei.HAUPT) 3 else 1 }
        val folge = (1..3000).map {
            wahl.naechster(unterwegs = false)
            wahl.naechster(unterwegs = true)
        }
        val haupt = folge.count { it == Drei.HAUPT } / folge.size.toFloat()
        assertTrue(haupt > 0.5f, "Hauptart nur $haupt")
        assertEquals(Drei.entries.toSet(), folge.toSet())
        folge.windowed(3).forEach { assertTrue(it.toSet().size > 1, "dreimal ${it.first()}") }
    }
}
