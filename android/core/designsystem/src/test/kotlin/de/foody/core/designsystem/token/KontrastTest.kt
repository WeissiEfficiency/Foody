package de.foody.core.designsystem.token

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import de.foody.core.designsystem.farbschema
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.milchglasWerte
import de.foody.core.designsystem.stil.stilWerte
import de.foody.core.designsystem.stil.warnUntergruende
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** WCAG 2.2 AA für alle Farbpaare – gemessen ohne Unschärfe gegen die ungünstigste Stelle des Verlaufs. */
class KontrastTest {
    @Test
    fun kontrastBekannterWerte() {
        assertEquals(21.0, kontrast(Color.Black, Color.White), 0.01)
        assertEquals(4.48, kontrast(Color(0xFF777777), Color.White), 0.01)
    }

    @Test
    fun mischenDeckt() {
        val m = mischen(Color.Black.copy(alpha = 0.5f), Color.White)
        val erwartet = Color(0xFF808080)
        assertEquals(1f, m.alpha)
        for ((ist, soll) in listOf(m.red to erwartet.red, m.green to erwartet.green, m.blue to erwartet.blue)) {
            assertTrue(abs(ist - soll) <= 1.5f / 255f, "Kanal $ist statt $soll")
        }
    }

    @Test
    fun allePaareHell() = pruefe(Farbwelt.entries.flatMap { w -> kontrastPaare(dunkel = false, farbwelt = w).map { it.copy(name = "${w.name}: ${it.name}") } })

    @Test
    fun allePaareDunkel() = pruefe(Farbwelt.entries.flatMap { w -> kontrastPaare(dunkel = true, farbwelt = w).map { it.copy(name = "${w.name}: ${it.name}") } })

    @Test
    fun allePaareAllerStile() = pruefe(
        FoodyStil.entries.filter { it != FoodyStil.MILCHGLAS }.flatMap { stil ->
            StilVariante.entries.flatMap { v ->
                stil.akzente.flatMap { a ->
                    kontrastPaare(stilWerte(stil, v, a.name)).map { it.copy(name = "${stil.name}/${v.name}/${a.name}: ${it.name}") }
                }
            }
        },
    )

    /** `FoodyMenue` liegt deckend in der Glasfarbe des Stils über allem; Text darauf hält 4,5:1 (Milchglas je Farbwelt hell und dunkel). */
    @Test
    fun menueTextAufGlas() {
        val milchglas = Farbwelt.entries.flatMap { w ->
            listOf(false, true).map { dunkel -> "MILCHGLAS/${w.name}/dunkel=$dunkel" to stilWerte(FoodyStil.MILCHGLAS, dunkel = dunkel, farbwelt = w) }
        }
        val stile = FoodyStil.entries.filter { it != FoodyStil.MILCHGLAS }.flatMap { stil ->
            StilVariante.entries.flatMap { v -> stil.akzente.map { a -> "${stil.name}/${v.name}/${a.name}" to stilWerte(stil, v, a.name) } }
        }
        val alle = milchglas + stile
        for ((name, s) in alle) assertEquals(1f, s.werte.glas.alpha, "$name: Menüfläche nicht deckend")
        pruefe(alle.map { (name, s) -> KontrastPaar("$name: Text im Menü", s.farben.text, s.werte.glas, 4.5) })
    }

    /** Zucker über dem Richtwert: Zahl in [StilWerte.warnung] hält 4,5:1 auf Grund, Verlauf, Glas und deckenden Flächen. */
    @Test
    fun warnungAlsText() {
        val milchglas = Farbwelt.entries.flatMap { w ->
            listOf(false, true).map { dunkel -> "MILCHGLAS/${w.name}/dunkel=$dunkel" to stilWerte(FoodyStil.MILCHGLAS, dunkel = dunkel, farbwelt = w) }
        }
        val stile = FoodyStil.entries.filter { it != FoodyStil.MILCHGLAS }.flatMap { stil ->
            StilVariante.entries.flatMap { v -> stil.akzente.map { a -> "${stil.name}/${v.name}/${a.name}" to stilWerte(stil, v, a.name) } }
        }
        pruefe(
            (milchglas + stile).flatMap { (name, s) ->
                warnUntergruende(s).mapIndexed { i, u -> KontrastPaar("$name: Warnung @$i", s.warnung, u, 4.5) }
            },
        )
        // Rot bzw. Orange wie im Entwurf, nicht der Akzent: Die Warnung muss sich vom Rest abheben.
        val grauenBuch = stilWerte(FoodyStil.GRAUEN, StilVariante.IMMERSIV, FoodyStil.GRAUEN.akzente.first().name)
        assertTrue(grauenBuch.warnung.red > grauenBuch.warnung.green * 2, "Necronomicon: Warnung rot")
    }

    /**
     * Fehlertext und Rahmen fehlerhafter Felder (`colorScheme.error`): 4,5:1 auf Grund, vollem Verlauf, jeder Glasstufe
     * darüber und den Flächen von Dialog und Menü (dem Rahmen reichten 3:1). Je Farbwelt hell und dunkel.
     */
    @Test
    fun fehlerAlsText() = pruefe(
        milchglasAlle().flatMap { (name, s) ->
            val m = farbschema(s)
            val flaechen = listOf(m.surfaceContainerLowest, m.surfaceContainerLow, m.surfaceContainer, m.surfaceContainerHigh, m.surfaceContainerHighest)
            warnUntergruende(s).mapIndexed { i, u -> KontrastPaar("$name: Fehler @$i", m.error, u, 4.5) } +
                flaechen.mapIndexed { i, u -> KontrastPaar("$name: Fehler im Dialog @$i", m.error, u, 4.5) } +
                KontrastPaar("$name: auf Fehler", m.onError, m.error, 4.5)
        },
    )

    /** Die Fehlerfarbe bleibt ein Rot und hebt sich in jeder Farbwelt von der Hauptfarbe ab, auch von den roten. */
    @Test
    fun fehlerIstRotUndNichtPrimaer() {
        for ((name, s) in milchglasAlle()) {
            val fehler = farbschema(s).error
            assertTrue(fehler.red > fehler.green && fehler.red > fehler.blue, "$name: Fehlerfarbe ist kein Rot")
            val abstand = abstand(fehler, s.farben.primaer)
            assertTrue(abstand >= 20.0, "$name: Fehler zu nah an der Hauptfarbe (ΔE %.0f)".format(abstand))
        }
    }

    private fun milchglasAlle() = Farbwelt.entries.flatMap { w ->
        listOf(false, true).map { dunkel -> "${w.name}/dunkel=$dunkel" to milchglasWerte(w, dunkel) }
    }

    /** Farbabstand ΔE*ab (CIE 1976); ab etwa 10 auf einen Blick verschieden. */
    private fun abstand(a: Color, b: Color): Double {
        val x = a.convert(ColorSpaces.CieLab)
        val y = b.convert(ColorSpaces.CieLab)
        return sqrt((x.red - y.red).pow(2) + (x.green - y.green).pow(2) + (x.blue - y.blue).pow(2)).toDouble()
    }

    @Test
    fun milchglasUnveraendert() {
        for (w in Farbwelt.entries) {
            for (dunkel in listOf(false, true)) {
                val s = stilWerte(FoodyStil.MILCHGLAS, dunkel = dunkel, farbwelt = w)
                assertEquals(w.werte(dunkel), s.werte)
                assertEquals(herzFarbe(w), s.herz)
                for (stufe in GlasStufe.entries) assertEquals(glasWerte(stufe, dunkel, w), glasWerte(stufe, s))
            }
        }
    }

    @Test
    fun farbweltAusNameMitStandard() {
        assertEquals(Farbwelt.LAGUNE, Farbwelt.ausName("LAGUNE"))
        assertEquals(Farbwelt.MANGO, Farbwelt.ausName(null))
        assertEquals(Farbwelt.MANGO, Farbwelt.ausName("OFENWARM"))
    }

    @Test
    fun paareDeckenAlleRollenAb() {
        for (dunkel in listOf(false, true)) {
            val namen = kontrastPaare(dunkel).map { it.name }
            for (rolle in listOf("Text", "Nebentext", "Primär", "aufPrimär", "Behälter", "Oliv", "Safran")) {
                for (stufe in GlasStufe.entries) {
                    assertTrue(
                        namen.any { rolle in it && stufe.name in it },
                        "Rolle $rolle fehlt für Glas $stufe (dunkel=$dunkel)",
                    )
                }
            }
        }
    }

    @Test
    fun paareDeckenRealeUntergruendeAb() {
        for (dunkel in listOf(false, true)) {
            val namen = kontrastPaare(dunkel).map { it.name }
            for (pflicht in listOf("Primär als Text ohne Glas", "Primär als Kante ohne Glas", "über Bild", "Herz auf Abzeichen", "Abzeichen-Text")) {
                assertTrue(namen.any { pflicht in it }, "Paar „$pflicht“ fehlt (dunkel=$dunkel)")
            }
        }
    }

    private fun pruefe(paare: List<KontrastPaar>) {
        assertTrue(paare.isNotEmpty())
        val fehler = paare.mapNotNull { p ->
            val k = kontrast(p.vorne, p.hinten)
            if (k + 1e-9 < p.mindest) "${p.name}: %.2f < %.1f".format(k, p.mindest) else null
        }
        assertTrue(fehler.isEmpty(), fehler.joinToString("\n"))
    }
}
