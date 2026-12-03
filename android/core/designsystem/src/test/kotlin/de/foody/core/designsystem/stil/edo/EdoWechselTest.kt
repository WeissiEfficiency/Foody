package de.foody.core.designsystem.stil.edo

import de.foody.core.designsystem.komponenten.kapitelPinsel
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.stilWerte
import de.foody.core.designsystem.token.kontrast
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tuschestrich und Fächer im Edo (Schritt 6): welche Seite zu sehen ist, wie weit der Fächer offen ist. */
class EdoWechselTest {
    /** Bis zur Mitte ist die alte Seite zu sehen, ab der Mitte die neue; in Ruhe immer die eigene. */
    @Test
    fun alteSeiteBisZurMitteDannDieNeue() {
        assertTrue(edoSichtbar(0f))
        assertTrue(edoSichtbar(0.3f))
        assertFalse(edoSichtbar(0.5f))
        assertFalse(edoSichtbar(-0.7f))
        assertTrue(edoSichtbar(-0.5f))
        assertTrue(edoSichtbar(-0.2f))
        assertFalse(edoSichtbar(1f))
    }

    /** Der Fächer ist in Ruhe zu, auf halbem Weg ganz offen; erst geht er links auf, dann rechts zu. */
    @Test
    fun faecherGehtAufUndZu() {
        val pi = PI.toFloat()
        for (weg in listOf(0f, 1f)) faecherBogen(weg).let { (von, bis) -> assertEquals(0f, bis - von, 1e-4f) }
        faecherBogen(0.5f).let { (von, bis) ->
            assertEquals(0f, von, 1e-4f)
            assertEquals(pi, bis, 1e-4f)
        }
        faecherBogen(0.25f).let { (von, bis) ->
            assertEquals(0f, von)
            assertEquals(pi / 2, bis, 1e-4f)
        }
        faecherBogen(0.75f).let { (von, bis) ->
            assertEquals(pi / 2, von, 1e-4f)
            assertEquals(pi, bis)
        }
    }

    /** Der rote Stempel zeigt sich nur um die Mitte, wenn die Tusche alles deckt. */
    @Test
    fun stempelNurUmDieMitte() {
        assertEquals(0f, stempelStaerke(0.2f))
        assertEquals(1f, stempelStaerke(0.5f))
        assertEquals(0f, stempelStaerke(0.8f))
        assertTrue(stempelStaerke(0.45f) in 0.1f..0.9f)
    }

    /** Das Kapitelwort steht in Papier auf dem Pinselstrich, lesbar in jedem Akzent und beiden Varianten. */
    @Test
    fun kapitelwortAufDemPinsel() {
        for (variante in StilVariante.entries) {
            for (akzent in FoodyStil.EDO.akzente) {
                val werte = stilWerte(FoodyStil.EDO, variante, akzent.name)
                val k = kontrast(Edo.papier, kapitelPinsel(werte.zier, werte.farben.text))
                assertTrue(k >= 4.5, "$variante ${akzent.name}: $k")
            }
        }
    }
}
