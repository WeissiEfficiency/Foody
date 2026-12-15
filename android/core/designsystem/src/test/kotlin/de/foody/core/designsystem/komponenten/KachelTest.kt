package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.pruefeNichtsAbgeschnitten
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class KachelTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun kachelMindestens48dp() {
        compose.setContent { FoodyTheme { Kachel("Milch", "1 l", onKlick = {}) } }
        compose.onNodeWithText("Milch").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun monogrammAusErstemBuchstaben() {
        compose.setContent { FoodyTheme { Kachel("paprika", "3 Stk.", onKlick = {}) } }
        compose.onNodeWithText("P", useUnmergedTree = true).assertExists()
    }

    @Test
    fun monogrammIstKreisMindestens30dp() {
        compose.setContent { FoodyTheme { Kachel("Paprika", "3 Stk.", onKlick = {}) } }
        val b = compose.onNodeWithTag(MONOGRAMM_TAG, useUnmergedTree = true).getBoundsInRoot()
        val groesse = androidx.compose.ui.unit.DpSize(b.right - b.left, b.bottom - b.top)
        assertEquals(groesse.width, groesse.height, "Monogramm ist kein Kreis: $groesse")
        kotlin.test.assertTrue(groesse.width >= 30.dp, "Monogramm kleiner als 30 dp: $groesse")
    }

    @Test
    fun abgehaktGemeldet() {
        compose.setContent { FoodyTheme { Kachel("Tomaten", "500 g", onKlick = {}, abgehakt = true) } }
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "abgehakt")).assertExists()
    }

    @Test
    fun klickRuftCallback() {
        var klicks = 0
        compose.setContent { FoodyTheme { Kachel("Milch", "1 l", onKlick = { klicks++ }) } }
        compose.onNodeWithText("Milch").performClick()
        assertEquals(1, klicks)
    }

    @Test
    fun langdruckRuftCallback() {
        var lang = 0
        var kurz = 0
        compose.setContent { FoodyTheme { Kachel("Milch", "1 l", onKlick = { kurz++ }, onLangdruck = { lang++ }) } }
        compose.onNodeWithText("Milch").performTouchInput { longClick() }
        assertEquals(1, lang)
        assertEquals(0, kurz)
    }

    @Test
    fun langdruckBeschriftetDetails() {
        compose.setContent { FoodyTheme { Kachel("Milch", "1 l", onKlick = {}, onLangdruck = {}) } }
        compose.onNode(SemanticsMatcher("Langdruck „Details“") { it.config.getOrNull(SemanticsActions.OnLongClick)?.label == "Details" })
            .assertExists()
    }

    @Test
    fun zustandsTextGemeldet() {
        compose.setContent { FoodyTheme { Kachel("Milch", "1 l", onKlick = {}, aufDerListe = true, zustandsText = "auf der Liste") } }
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "auf der Liste")).assertExists()
    }

    @Test
    fun aufDerListeKlickbar() {
        var klicks = 0
        compose.setContent { FoodyTheme { Kachel("Milch", "1 l", onKlick = { klicks++ }, aufDerListe = true) } }
        compose.onNodeWithText("Milch").performClick()
        assertEquals(1, klicks)
    }
}
