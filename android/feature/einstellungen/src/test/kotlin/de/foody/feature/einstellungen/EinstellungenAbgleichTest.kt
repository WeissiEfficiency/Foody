package de.foody.feature.einstellungen

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.size
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.TAGESZIEL_MAX
import de.foody.core.data.TAGESZIEL_MIN
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.zuckerHinweis
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/** Milchglas: Die Karte des Abgleichs steht oben auf der Seite, in den Stilen unten. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class EinstellungenAbgleichTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var u: EinstellungenTestUmgebung
    private var server = 0

    /** Stil und Variante des Themes; [wechseln] stellt sie um, ohne den Inhalt neu zu setzen. */
    private var themaStil by mutableStateOf(FoodyStil.MILCHGLAS)
    private var themaVariante by mutableStateOf(StilVariante.IMMERSIV)

    @Before
    fun setUp() {
        u = EinstellungenTestUmgebung()
    }

    @After
    fun tearDown() = u.schliessen()

    private val keineDateien: @Composable ((Uri) -> Unit, (Uri) -> Unit) -> Dateiwahl = { _, _ -> remember { Dateiwahl({}, {}) } }

    private fun zeigen(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV): EinstellungenViewModel {
        u.darstellung.stilSetzen(stil.name)
        u.darstellung.stilVarianteSetzen(variante.name)
        u.ziel.setzen(2000)
        u.verbinden()
        val vm = u.vm()
        themaStil = stil
        themaVariante = variante
        compose.setContent {
            FoodyTheme(stil = themaStil, variante = themaVariante, unschaerfe = false) {
                EinstellungenRoute(onServer = { server++ }, onZutaten = {}, onZurueck = {}, vm = vm, dateiwahl = keineDateien)
            }
        }
        // Milchglas und die Sage zeigen die Überschrift nicht als Stil-Zeile; die Zeile der Produktsuche haben alle
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Online-Produktsuche"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        return vm
    }

    /** Wie in den Entwürfen steht der Abgleich nach Darstellung, Tagesziel und Daten; nur Milchglas behält ihn oben. */
    private fun abgleichUnten(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV, unten: Boolean = true) {
        zeigen(stil, variante = variante)
        val kreuzer = stil == FoodyStil.KREUZER && variante == StilVariante.IMMERSIV
        val verbunden = if (kreuzer) "VERBUNDEN · HTTP://10.0.2.2:8081" else "Verbunden mit http://10.0.2.2:8081"
        // Lage ohne Zuschnitt: unten liegt der Abgleich außerhalb des Bildschirms
        val abgleich = compose.onNodeWithText(verbunden, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        val daten = compose.onNodeWithText("Online-Produktsuche", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        assertEquals(unten, abgleich > daten, "$stil $variante: Abgleich bei $abgleich, Online-Produktsuche bei $daten")
    }

    @Test fun milchglasAbgleichOben() = abgleichUnten(FoodyStil.MILCHGLAS, unten = false)
}
