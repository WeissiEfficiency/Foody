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
import de.foody.core.designsystem.stil.GEBAUTE_STILE
import de.foody.core.designsystem.stil.StilVariante
import de.foody.domain.Summe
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

    private fun summe(zucker: Int, vollstaendig: Boolean = true) =
        Summe(kcal = 860, eiweiss = 42, kohlenhydrate = 96, fett = 31, vollstaendig = true, zucker = zucker, zuckerVollstaendig = vollstaendig)

    private fun zeigen(tag: HeuteTag? = null) {
        compose.setContent {
            FoodyTheme(stil = stil, variante = variante, unschaerfe = false) {
                FoodyHintergrund {
                    val z = beispielZustand()
                    HeuteScreen(z.copy(tagebuch = z.tagebuch.copy(summe = summe, ziel = ziel)), KEINE_AKTIONEN, tag = tag)
                }
            }
        }
    }

    private fun gesehen(satz: String, wo: String) {
        compose.waitForIdle()
        val treffer = compose.onAllNodes(hasContentDescription(satz)).fetchSemanticsNodes()
        check(treffer.size == 1) { "$wo: ${treffer.size}× „$satz“" }
    }

    /** Alle gebauten Stile in beiden Varianten; Milchglas hat nur eine (Grauen: Necronomicon und Ominös). */
    private val varianten = listOf(FoodyStil.MILCHGLAS to StilVariante.IMMERSIV) +
        GEBAUTE_STILE.filter { it != FoodyStil.MILCHGLAS }.flatMap { s -> StilVariante.entries.map { s to it } }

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
}
