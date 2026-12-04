package de.foody.feature.heute

import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.komponenten.ZUCKER_INFO
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.domain.Summe
import de.foody.feature.heute.stil.grauenZucker
import de.foody.feature.heute.stil.segmentFuellung
import de.foody.feature.heute.stil.wuerfelFuellung
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt
import kotlin.test.assertEquals

/**
 * Zucker auf Heute (Plan Zucker, Schritt 5a und 5b): je Stil und Variante der Stand gegen den Richtwert als eine Zeile, die
 * TalkBack als Satz liest und die beim Antippen den Richtwert erklärt; „mind.“ bei Lücken, „über dem Richtwert“.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h1600dp")
class HeuteZuckerTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun animationenAus() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private var stil by mutableStateOf(FoodyStil.MILCHGLAS)
    private var variante by mutableStateOf(StilVariante.IMMERSIV)
    private var summe by mutableStateOf(summe(32))
    private var ziel by mutableStateOf<Int?>(2000)
    private var schrift by mutableStateOf(1f)

    private fun summe(zucker: Int, vollstaendig: Boolean = true) =
        Summe(kcal = 860, eiweiss = 42, kohlenhydrate = 96, fett = 31, vollstaendig = true, zucker = zucker, zuckerVollstaendig = vollstaendig)

    private fun zeigen(tag: HeuteTag? = null) {
        compose.setContent {
            FoodyTheme(stil = stil, variante = variante, unschaerfe = false) {
                FoodyHintergrund {
                    MitSchrift(schrift) {
                        val z = beispielZustand()
                        HeuteScreen(z.copy(tagebuch = z.tagebuch.copy(summe = summe, ziel = ziel)), KEINE_AKTIONEN, tag = tag)
                    }
                }
            }
        }
    }

    private fun gesehen(satz: String, wo: String) {
        compose.waitForIdle()
        val treffer = compose.onAllNodes(hasContentDescription(satz)).fetchSemanticsNodes()
        check(treffer.size == 1) { "$wo: ${treffer.size}× „$satz“" }
    }

    /** Texte der Zuckerzeilen (die übrigen prüfen die Tests der Szenen). */
    private fun zuckerText(t: String) =
        t.contains("ucker", ignoreCase = true) || (t.contains(" / ") && t.endsWith(" g")) || t.contains("darüber") ||
            t in setOf("甘", "過") || t.contains("Süßen") || t.contains("z'vui") || Regex("""(mind\. )?\d+ g""").matches(t)

    /** Alle Stile in beiden Varianten; Milchglas hat nur eine (Grauen: Necronomicon und Ominös). */
    private val varianten = listOf(FoodyStil.MILCHGLAS to StilVariante.IMMERSIV) +
        FoodyStil.entries.filter { it != FoodyStil.MILCHGLAS }.flatMap { s -> StilVariante.entries.map { s to it } }

    @Test
    fun standLueckenUndDarueberInAllenStilen() {
        zeigen()
        for ((s, v) in varianten) {
            stil = s
            variante = v
            summe = summe(32)
            gesehen("Zucker 32 von 50 Gramm Richtwert", "$s/$v")
            summe = summe(32, vollstaendig = false)
            gesehen("Zucker mindestens 32 von 50 Gramm Richtwert", "$s/$v")
            summe = summe(64)
            gesehen("Zucker 64 von 50 Gramm Richtwert, über dem Richtwert", "$s/$v")
        }
    }

    @Test
    fun richtwertFolgtDemZiel() {
        ziel = 2500
        zeigen()
        gesehen("Zucker 32 von 63 Gramm Richtwert", "Ziel 2.500")
        ziel = null
        gesehen("Zucker 32 von 50 Gramm Richtwert", "ohne Ziel")
    }

    @Test
    fun antippenErklaertDenRichtwert() {
        zeigen()
        for ((s, v) in varianten) {
            stil = s
            variante = v
            compose.onNode(hasContentDescription("Zucker 32 von 50 Gramm Richtwert")).performScrollTo().performClick()
            compose.onNodeWithText(ZUCKER_INFO).assertExists("$s/$v")
            compose.onNodeWithText("Verstanden").performClick()
        }
    }

    @Test
    fun schrift130NichtsAbgeschnitten() {
        schrift = 1.3f
        summe = summe(64, vollstaendig = false)
        zeigen()
        for ((s, v) in varianten) {
            stil = s
            variante = v
            gesehen("Zucker mindestens 64 von 50 Gramm Richtwert, über dem Richtwert", "$s/$v bei 130 %")
            compose.pruefeNichtsAbgeschnitten(nur = ::zuckerText)
        }
    }

    /** Auf dem Tablet steht der Zucker links in der Szene, ebenso antippbar. */
    @Test
    @Config(qualifiers = "w1170dp-h1000dp")
    fun aufDemTablet() {
        zeigen(beispielHeuteTag())
        for ((s, v) in varianten) {
            stil = s
            variante = v
            summe = summe(64)
            gesehen("Zucker 64 von 50 Gramm Richtwert, über dem Richtwert", "$s/$v Tablet")
            compose.onNode(hasContentDescription("Zucker 64 von 50 Gramm Richtwert, über dem Richtwert")).performScrollTo().performClick()
            compose.onNodeWithText(ZUCKER_INFO).assertExists("$s/$v Tablet")
            compose.onNodeWithText("Verstanden").performClick()
        }
    }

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
