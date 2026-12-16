package de.foody.core.scan

import de.foody.core.data.zutaten.Packungswerte
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Regel 46: Markensuche nur mit Schalter, höchstens 10 Anfragen je Minute, gleiche Suche nur einmal. */
class MarkensucheTest {
    private var jetzt = 0L
    private var online = true
    private val gefragt = mutableListOf<String>()
    private var antwort: ProduktSuche.NamenAntwort = ProduktSuche.NamenAntwort.Gefunden(emptyList())
    private val suche = Markensuche(
        object : ProduktSuche {
            override suspend fun suche(code: String) = ProduktSuche.Antwort.Unbekannt
            override suspend fun namen(text: String): ProduktSuche.NamenAntwort {
                gefragt += text
                return antwort
            }
        },
        { online },
        { jetzt },
    )

    @Test fun ausSchicktNichts() = runTest {
        online = false
        assertEquals(ProduktSuche.NamenAntwort.Aus, suche.suchen("Nutella"))
        assertEquals(emptyList(), gefragt)
    }

    @Test fun gleicheSucheNurEinmal() = runTest {
        val p = Packungswerte("Nutella", null, emptyMap(), "1", Packungswerte.QUELLE_OFF)
        antwort = ProduktSuche.NamenAntwort.Gefunden(listOf(p))
        suche.suchen("Nutella")
        assertEquals(listOf(p), assertIs<ProduktSuche.NamenAntwort.Gefunden>(suche.suchen(" nutella ")).treffer)
        assertEquals(listOf("nutella"), gefragt)
    }

    /** „ja! (milch“ ergäbe bei Open Food Facts Fehler 400: Abfragezeichen gehen als Leerzeichen. */
    @Test fun abfragezeichenWerdenLeerzeichen() = runTest {
        suche.suchen("ja! (Milch: 1,5 %)")
        assertEquals(listOf("ja milch 1,5 %"), gefragt)
    }

    @Test fun offlineWirdNichtGemerkt() = runTest {
        antwort = ProduktSuche.NamenAntwort.Offline
        suche.suchen("Nutella")
        suche.suchen("Nutella")
        assertEquals(2, gefragt.size)
    }

    @Test fun hoechstensZehnJeMinute() = runTest {
        repeat(Markensuche.MAX_JE_MINUTE) { suche.suchen("Suche $it") }
        assertEquals(ProduktSuche.NamenAntwort.Gebremst, suche.suchen("noch eine"))
        jetzt = 59_999
        assertEquals(ProduktSuche.NamenAntwort.Gebremst, suche.suchen("noch eine"))
        jetzt = 60_000
        assertIs<ProduktSuche.NamenAntwort.Gefunden>(suche.suchen("noch eine"))
        assertEquals(Markensuche.MAX_JE_MINUTE + 1, gefragt.size)
    }
}
