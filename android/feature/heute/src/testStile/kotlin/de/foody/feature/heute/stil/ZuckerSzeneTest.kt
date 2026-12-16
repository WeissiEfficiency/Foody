package de.foody.feature.heute.stil

import de.foody.core.designsystem.komponenten.Zuckerstand
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.test.assertEquals

/** Der Zucker in den Szenen der ruhenden Stile (ADR 0025): Würfel und Segmente füllen, der Satz im Grauen. */
class ZuckerSzeneTest {
    /** Anime: fünf Würfel bis zum Richtwert, jeder ein Fünftel; der angebrochene teilweise gefüllt. */
    @Test
    fun wuerfelFuellen() {
        assertEquals(listOf(1f, 1f, 1f, 0.2f, 0f), (0 until 5).map { wuerfelFuellung(it, 0.64f) }.map { (it * 100).roundToInt() / 100f })
        assertEquals(List(5) { 0f }, (0 until 5).map { wuerfelFuellung(it, 0f) })
        assertEquals(List(5) { 1f }, (0 until 5).map { wuerfelFuellung(it, 1f) })
    }

    /** Kreuzer: zehn Segmente, 32 von 50 g = sechs volle und ein angebrochenes. */
    @Test
    fun segmenteFuellen() {
        val f = (0 until 10).map { segmentFuellung(it, 10, 0.64f) }.map { (it * 100).roundToInt() / 100f }
        assertEquals(listOf(1f, 1f, 1f, 1f, 1f, 1f, 0.4f, 0f, 0f, 0f), f)
    }

    /** Die Sätze im Grauen. */
    @Test
    fun grauenSatz() {
        assertEquals("Vom Süßen 32 von 50 g.", grauenZucker(Zuckerstand(32, 50)))
        assertEquals("Vom Süßen mindestens 32 von 50 g.", grauenZucker(Zuckerstand(32, 50, vollstaendig = false)))
        assertEquals("Vom Süßen 64 von 50 g – mehr, als gut ist.", grauenZucker(Zuckerstand(64, 50)))
    }
}
