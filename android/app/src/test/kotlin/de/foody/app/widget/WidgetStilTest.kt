package de.foody.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.res.ColorStateList
import android.graphics.Outline
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.app.R
import de.foody.core.data.DarstellungSpeicher
import de.foody.core.data.StilWahl
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.token.Farbwelt
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Knopf-Widgets im gewählten Stil: Milchglas trägt die Farbwelt der App, die Stile setzen Fläche, Schrift, Rand, Schatten
 * und in Immersiv das Wort des Entwurfs; ein Wechsel des Stils zeichnet vorhandene Widgets neu.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class WidgetStilTest {
    private val kontext = ApplicationProvider.getApplicationContext<Application>()
    private val darstellung = DarstellungSpeicher(kontext)

    private fun waehlen(stil: FoodyStil, variante: String = "IMMERSIV") {
        darstellung.stilSetzen(stil.name)
        darstellung.stilVarianteSetzen(variante)
    }

    private fun widget(): View {
        val manager = shadowOf(AppWidgetManager.getInstance(kontext))
        return manager.getViewFor(manager.createWidget(ScanWidget::class.java, R.layout.widget_scan))
    }

    private fun View.text() = findViewById<TextView>(R.id.widget_text).text.toString()

    private fun View.sichtbar(id: Int) = findViewById<View>(id).visibility == View.VISIBLE

    @Test
    fun milchglasInDerFarbwelt() {
        waehlen(FoodyStil.MILCHGLAS)
        val w = widget()
        assertEquals("Scannen", w.text())
        assertEquals(false, w.sichtbar(R.id.widget_schatten))
        assertEquals(false, w.sichtbar(R.id.widget_rand))
        val mango = Farbwelt.MANGO.werte(dunkel = false)
        assertEquals(mango.glas.toArgb(), w.findViewById<View>(R.id.widget_knopf).backgroundTintList?.defaultColor)
        assertEquals(mango.farben.text.toArgb(), w.findViewById<TextView>(R.id.widget_text).currentTextColor)
        DarstellungSpeicher(kontext).farbweltSetzen(Farbwelt.BEERE.name)
        assertEquals(Farbwelt.BEERE.werte(dunkel = false).glas.toArgb(), widget().findViewById<View>(R.id.widget_knopf).backgroundTintList?.defaultColor)
    }

    /** Ein und dasselbe Bild folgt dem System: Der Launcher setzt es bei Nacht dunkel ein, ohne dass die App neu zeichnet. */
    @Test
    fun hellUndDunkelImSelbenBild() {
        val bild = frischeHuelle(kontext) { eintragenAnsicht(it, StilWahl()) }
        for (dunkel in listOf(false, true)) {
            RuntimeEnvironment.setQualifiers(if (dunkel) "+night" else "+notnight")
            val v = bild.apply(kontext, FrameLayout(kontext))
            val welt = Farbwelt.MANGO.werte(dunkel)
            assertEquals(welt.glas.toArgb(), v.findViewById<View>(R.id.widget_knopf).backgroundTintList?.defaultColor, "dunkel=$dunkel")
            assertEquals(welt.farben.text.toArgb(), v.findViewById<TextView>(R.id.widget_titel).currentTextColor, "dunkel=$dunkel")
            assertEquals(1, (v as ViewGroup).childCount, "dunkel=$dunkel")
        }
    }

    /** Jede Farbwelt hell und dunkel: Schrift, Nebentext und Akzent halten 4,5:1; dunkel folgt dem System. */
    @Test
    fun milchglasLesbarInJederFarbwelt() {
        for (dunkel in listOf(false, true)) {
            RuntimeEnvironment.setQualifiers(if (dunkel) "+night" else "+notnight")
            for (welt in Farbwelt.entries) {
                DarstellungSpeicher(kontext).farbweltSetzen(welt.name)
                val k = kartenAussehen(kontext, StilWahl())
                assertEquals(welt.werte(dunkel).glas.toArgb(), k.flaeche.farbe, "$welt dunkel=$dunkel")
                for ((name, farbe) in listOf("Schrift" to k.text, "Nebentext" to k.neben, "Akzent" to k.akzent)) {
                    assertTrue(ColorUtils.calculateContrast(farbe, k.flaeche.farbe) >= 4.5, "$welt dunkel=$dunkel: $name")
                }
            }
        }
    }

    @Test
    fun animeImmersivMitSchattenUndWort() {
        waehlen(FoodyStil.ANIME)
        val w = widget()
        assertEquals("SCAN!", w.text())
        assertEquals(true, w.sichtbar(R.id.widget_schatten))
        assertEquals(true, w.sichtbar(R.id.widget_rand))
        val flaeche = assertNotNull(w.findViewById<View>(R.id.widget_knopf).backgroundTintList)
        assertEquals(ColorStateList.valueOf(0xFF3EC6E0.toInt()).defaultColor, flaeche.defaultColor)
        // Rundung über den Umriss: 18 dp außen, innen um den Rand (2,5 dp) kleiner
        val knopf = w.findViewById<View>(R.id.widget_knopf)
        knopf.layout(0, 0, 400, 120)
        val umriss = Outline()
        knopf.outlineProvider.getOutline(knopf, umriss)
        assertEquals(15.5f * kontext.resources.displayMetrics.density, umriss.radius, 0.01f)
        assertEquals(true, knopf.clipToOutline)
    }

    @Test
    fun ruhigOhneSchattenUndOhneStilwort() {
        waehlen(FoodyStil.ANIME, "RUHIG")
        val w = widget()
        assertEquals("Scannen", w.text())
        assertEquals(false, w.sichtbar(R.id.widget_schatten))
        assertEquals(true, w.sichtbar(R.id.widget_rand))
    }

    @Test
    fun woerterUndRaender() {
        assertEquals("DEUTEN", knopfAussehen(kontext, StilWahl("SAGE", "IMMERSIV"), KnopfArt.FOTO).text)
        assertEquals("FOTO!", knopfAussehen(kontext, StilWahl("ANIME", "IMMERSIV"), KnopfArt.FOTO).text)
        for (stil in listOf(FoodyStil.EDO, FoodyStil.BAYRISCH, FoodyStil.GRAUEN, FoodyStil.KREUZER)) {
            val a = knopfAussehen(kontext, StilWahl(stil.name, "IMMERSIV"), KnopfArt.SCAN)
            assertNull(a.text, "${stil.name}: normales Wort")
            assertEquals(false, a.schatten)
        }
        // Bayrisch nimmt den gewählten Akzent als Fläche
        val gruen = FoodyStil.BAYRISCH.akzente[1]
        assertEquals(
            androidx.compose.ui.graphics.Color(0xFF2E5E3A).value,
            androidx.compose.ui.graphics.Color(knopfAussehen(kontext, StilWahl("BAYRISCH", "IMMERSIV", gruen.name), KnopfArt.SCAN).flaeche).value,
        )
    }

    @Test
    fun wechselZeichnetNeu() {
        waehlen(FoodyStil.MILCHGLAS)
        val manager = shadowOf(AppWidgetManager.getInstance(kontext))
        val id = manager.createWidget(ScanWidget::class.java, R.layout.widget_scan)
        waehlen(FoodyStil.ANIME)
        alleAktualisieren(kontext)
        assertEquals("SCAN!", manager.getViewFor(id).text())
    }

    @Test
    fun kartenSchriftHaeltKontrastAufDerFlaeche() {
        for (stil in FoodyStil.entries - FoodyStil.MILCHGLAS) {
            for (variante in StilVariante.entries) {
                for (akzent in stil.akzente) {
                    for (zettel in listOf(false, true)) {
                        val k = kartenAussehen(kontext, StilWahl(stil.name, variante.name, akzent.name), zettel)
                        val f = k.flaeche.farbe
                        val name = "${stil.name} ${variante.name} ${akzent.name} Zettel=$zettel"
                        assertTrue(ColorUtils.calculateContrast(k.text, f) >= 4.5, "$name: Schrift")
                        assertTrue(ColorUtils.calculateContrast(ColorUtils.compositeColors(k.neben, f), f) >= 4.5, "$name: Nebentext")
                    }
                }
            }
        }
    }

    @Test
    fun grauenZettelFolgtDemAkzent() {
        val akzente = FoodyStil.GRAUEN.akzente.map {
            kartenAussehen(kontext, StilWahl(FoodyStil.GRAUEN.name, "RUHIG", it.name), zettel = true).akzent
        }
        assertEquals(akzente.size, akzente.toSet().size, "jeder Akzent eine eigene Tinte")
        akzente.forEach { assertTrue(ColorUtils.calculateContrast(it, ZETTEL) >= 4.5, "Akzent als Text auf dem Zettel") }
    }
}
