package de.foody.core.designsystem.stil.kreuzer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Warpsprung, Schott und Holo-Scan im Sternenkreuzer (Schritt 8). */
class KreuzerWechselTest {
    /** Die alte Seite stürzt bis zur Mitte in einen Punkt und verblasst, die neue kommt aus ihm heran. */
    @Test
    fun warpSeiteStuerztUndKommt() {
        assertEquals(1f to 1f, warpSeite(0f))
        warpSeite(0.5f).let { (groesse, deckung) ->
            assertTrue(groesse < 0.1f, "$groesse")
            assertEquals(0f, deckung, 1e-4f)
        }
        assertEquals(1f, warpSeite(1f).first, 1e-4f)
        assertEquals(1f, warpSeite(1f).second, 1e-4f)
        assertTrue(warpSeite(0.2f).first > warpSeite(0.4f).first)
        assertTrue(warpSeite(0.6f).first < warpSeite(0.8f).first)
    }

    /** Der Blitz steht nur um die Mitte, die Sterne strecken sich am stärksten auf halbem Weg. */
    @Test
    fun blitzUndTempo() {
        assertEquals(1f, warpBlitz(0.5f))
        assertEquals(0f, warpBlitz(0.3f))
        assertEquals(0f, warpBlitz(0.7f))
        assertEquals(0f, warpTempo(0f), 1e-4f)
        assertEquals(1f, warpTempo(0.5f), 1e-4f)
    }

    /** Das Schott ist in Ruhe offen, um die Mitte ganz zu (es hält kurz) und geht dann wieder auf. */
    @Test
    fun schottFaehrtZuUndAuf() {
        assertEquals(0f, schottZu(0f))
        assertEquals(1f, schottZu(0.42f))
        assertEquals(1f, schottZu(0.5f))
        assertEquals(1f, schottZu(0.58f))
        assertEquals(0f, schottZu(1f))
        assertTrue(schottZu(0.2f) in 0.1f..0.9f)
    }

    /** Die Scanlinie läuft von über dem oberen Rand bis unter den unteren. */
    @Test
    fun scanLaeuftVonObenNachUnten() {
        assertTrue(scanLinie(0f) < 0f)
        assertTrue(scanLinie(1f) > 1f)
        assertTrue(scanLinie(0.3f) < scanLinie(0.6f))
    }
}
