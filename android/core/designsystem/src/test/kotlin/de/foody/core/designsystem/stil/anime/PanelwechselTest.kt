package de.foody.core.designsystem.stil.anime

import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.stilWerte
import de.foody.core.designsystem.token.kontrast
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Panelschnitt und fliegende Panels im Anime (Schritt 5): wo Kante und Streifen liegen (die Wahl: `WechselWahlTest`). */
class PanelwechselTest {
    /** Die schräge Kante liegt in Ruhe ganz außerhalb, rechts vor dem Wechsel und links danach. */
    @Test
    fun kanteNurUnterwegsImBild() {
        val breite = 400f
        val hoehe = 800f
        for (y in listOf(0f, hoehe / 2, hoehe)) {
            assertTrue(schnittX(panelKante(0f, breite), y, hoehe) > breite)
            assertTrue(schnittX(panelKante(1f, breite), y, hoehe) < 0f)
        }
        assertTrue(schnittX(panelKante(0.5f, breite), hoehe / 2, hoehe) in 0f..breite)
    }

    /** Die drei Panels fliegen nacheinander: das obere zuerst; in Ruhe liegen alle, am Ende sind alle fort. */
    @Test
    fun panelsFliegenNacheinander() {
        assertTrue(streifenFortschritt(0.3f, 0) > streifenFortschritt(0.3f, 1))
        assertTrue(streifenFortschritt(0.3f, 1) > streifenFortschritt(0.3f, 2))
        for (i in 0..2) {
            assertEquals(0f, streifenFortschritt(0f, i))
            assertEquals(1f, streifenFortschritt(1f, i))
        }
    }

    /** Das Kapitelwort steht in Tinte auf dem Etikett in der Zier, in beiden Varianten und jedem Akzent. */
    @Test
    fun kapitelwortAufDemEtikett() {
        for (variante in StilVariante.entries) {
            for (akzent in FoodyStil.ANIME.akzente) {
                val werte = stilWerte(FoodyStil.ANIME, variante, akzent.name)
                val k = kontrast(werte.farben.text, werte.zier)
                assertTrue(k >= 4.5, "$variante ${akzent.name}: $k")
            }
        }
    }
}
