package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.glas.GlasModusKey
import de.foody.core.designsystem.pruefeNichtsAbgeschnitten
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Native Grafik: echte Textmessung (im Standardmodus ist Text fast 0 px breit)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class GrundbausteineTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun knopfMindestens48dp() {
        compose.setContent {
            FoodyTheme {
                Column {
                    FoodyKnopf("Kochen", onKlick = {})
                    FoodyKnopf("Eintragen", onKlick = {}, art = KnopfArt.UMRISS)
                    FoodyKnopf("Alle ansehen", onKlick = {}, art = KnopfArt.TEXT)
                }
            }
        }
        for (t in listOf("Kochen", "Eintragen", "Alle ansehen")) {
            compose.onNodeWithText(t).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun knopfDeaktiviertMeldetDas() {
        compose.setContent { FoodyTheme { FoodyKnopf("Kochen", onKlick = {}, aktiv = false) } }
        compose.onNodeWithText("Kochen").assertIsNotEnabled()
    }

    @Test
    fun chipMeldetAuswahl() {
        compose.setContent {
            FoodyTheme {
                Column {
                    FoodyChip("Favoriten", ausgewaehlt = true, onKlick = {})
                    FoodyChip("vegetarisch", ausgewaehlt = false, onKlick = {})
                }
            }
        }
        compose.onNodeWithText("Favoriten").assertIsSelected()
        compose.onNodeWithText("vegetarisch").assertIsNotSelected()
        compose.onNodeWithText("vegetarisch").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun abschnittskopfIstUeberschrift() {
        compose.setContent { FoodyTheme { Abschnittskopf("Einkauf", linkText = "6 offen", onLink = {}) } }
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertExists()
        compose.onNodeWithText("6 offen").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun augenbraueInGrossbuchstaben() {
        compose.setContent { FoodyTheme { Augenbraue("Abendessen · 18:30") } }
        compose.onNodeWithText("ABENDESSEN · 18:30").assertExists()
    }

    /** Anime: Auch runde Knöpfe (Zurück, Zahnrad) und das Suchfeld sind deckend weiß, nicht grau getöntes Glas. */
    @Test
    fun animeFlaechenDeckendWeiss() {
        var variante by mutableStateOf(StilVariante.IMMERSIV)
        var suchfeld by mutableStateOf(false)
        compose.setContent {
            FoodyTheme(stil = FoodyStil.ANIME, variante = variante, unschaerfe = true) {
                FoodyHintergrund {
                    if (suchfeld) Suchfeld("", {}, "Suchen") else RunderKnopf(Icons.Outlined.LightMode, "Zurück", {})
                }
            }
        }
        for (s in listOf(false, true)) {
            for (v in StilVariante.entries) {
                suchfeld = s
                variante = v
                compose.waitForIdle()
                // Links in der Mitte, innerhalb der Kante und neben dem Symbol: dort liegt nur die Fläche
                val f = compose.onNode(SemanticsMatcher.keyIsDefined(GlasModusKey), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                val x = f.left + with(compose.density) { 6.dp.toPx() }
                val y = f.center.y
                val name = (if (s) "Suchfeld " else "Knopf ") + v.name
                assertEquals(Color.White, compose.onRoot().captureToImage().toPixelMap()[x.toInt(), y.toInt()], name)
            }
        }
    }

    private val kapitel = listOf(Kapitel("Heute"), Kapitel("Rezepte"), Kapitel("Woche"), Kapitel("Einkauf"))

    @Test
    fun kapitelmarkeWaehltKapitel() {
        var gewaehlt = -1
        compose.setContent {
            FoodyTheme { Kapitelmarke(kapitel, aktiv = 0, onKapitel = { gewaehlt = it }, onEintragen = {}, onEinstellungen = {}) }
        }
        compose.onNodeWithText("Woche").performClick()
        assertEquals(2, gewaehlt)
        compose.onNodeWithText("Heute").assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        compose.onNodeWithText("Rezepte").assertIsNotSelected()
    }

    /** „Eintragen“ und das Zahnrad sind Knöpfe in der Marke, keine Reiter. */
    @Test
    fun kapitelmarkeKnoepfe() {
        var eintragen = 0
        var einstellungen = 0
        compose.setContent { FoodyTheme { Kapitelmarke(kapitel, 0, {}, { eintragen++ }, { einstellungen++ }) } }
        compose.onNodeWithContentDescription("Eintragen")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
            .performClick()
        compose.onNodeWithContentDescription("Einstellungen").performClick()
        assertEquals(1, eintragen)
        assertEquals(1, einstellungen)
    }

    /** 360 dp und Schrift 130 %: Stilwörter einzeilig, „Eintragen“ und Zahnrad ganz im Bild (die Kapitel schieben sich). */
    @Test
    fun kapitelmarkeBei130() {
        val bayrisch = listOf("Heid", "Rezepte", "Wochn", "Eikaufn")
        val kreuzer = listOf("Brücke", "Archiv", "Kurs", "Fracht")
        compose.setContent {
            FoodyTheme {
                val d = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 1.3f)) {
                    Column(Modifier.width(360.dp)) {
                        for (woerter in listOf(bayrisch, kreuzer)) {
                            Kapitelmarke(woerter.map { Kapitel(it) }, 0, {}, {}, {})
                        }
                    }
                }
            }
        }
        compose.pruefeNichtsAbgeschnitten()
        val rand = with(compose.density) { 360.dp.toPx() }
        for (knopf in listOf("Eintragen", "Einstellungen")) {
            val knoten = compose.onAllNodesWithContentDescription(knopf).fetchSemanticsNodes()
            assertEquals(2, knoten.size, knopf)
            knoten.forEach { assertTrue(it.boundsInRoot.right <= rand + 0.5f, "$knopf endet bei ${it.boundsInRoot.right} von $rand") }
        }
    }
}
