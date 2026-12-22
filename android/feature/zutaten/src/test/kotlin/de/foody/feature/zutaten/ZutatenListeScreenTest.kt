package de.foody.feature.zutaten

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.testing.ansage
import de.foody.domain.IngredientCatalog
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import kotlin.test.assertEquals

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class ZutatenListeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var u: ZutatenTestUmgebung
    private val geoeffnet = ArrayList<String>()

    @Before
    fun setUp() {
        u = ZutatenTestUmgebung()
    }

    @After
    fun tearDown() = u.schliessen()

    private fun zeigen() {
        val vm = u.liste()
        compose.setContent {
            FoodyTheme {
                val inhalt = @Composable { ZutatenListeRoute(onZutat = { geoeffnet += it }, onZurueck = {}, vm = vm) }
                inhalt()
            }
        }
    }

    private fun bestand() {
        u.zutat("seed-reis", "Reis") { it.copy(energyKj = BigDecimal("1502"), category = "Trockenwaren") }
        u.zutat("eigen-1", "Meine Würze")
        u.rezept("r1", "Reispfanne", "seed-reis")
        u.rezept("r2", "Risotto", "seed-reis")
    }

    @Test
    fun zeilen() {
        bestand()
        zeigen()
        compose.warteAufText("Reis")
        compose.onNodeWithText("359 kcal").assertExists()
        compose.onNodeWithText("in 2 Rezepten", substring = true).assertExists()
        compose.onNodeWithText("– kcal").assertExists()
        compose.onNodeWithText("unbenutzt", substring = true).assertExists()
        compose.onNodeWithText("2 Zutaten · 1 ohne Nährwerte").assertExists()
    }

    /** ADR 0026, Punkte 3, 4 und 7: Jede Zeile nennt Art und Herkunft, auch dem Bildschirmleser. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun zeileNenntArtUndHerkunft() {
        u.herkunftsBeispiele()
        u.rezept("r1", "Reispfanne", "seed-reis")
        zeigen()
        compose.warteAufText("Reis")
        fun ansage(name: String) = compose.onNodeWithText(name).fetchSemanticsNode().ansage()
        assertEquals(listOf("Getreideprodukte", "Reis", "359 kcal", "Zutat · Startdaten · in 1 Rezept"), ansage("Reis"))
        assertEquals(listOf("Lauch", "28 kcal", "Zutat · BLS · unbenutzt"), ansage("Lauch"))
        assertEquals(listOf("Nuss-Nougat-Creme", "539 kcal", "Produkt · Ferrero · Open Food Facts · unbenutzt"), ansage("Nuss-Nougat-Creme"))
        assertEquals(listOf("Omas Kekse", "450 kcal", "Zutat · Eigene Angabe · unbenutzt"), ansage("Omas Kekse"))
        assertEquals(listOf("Altes Öl", "884 kcal", "Zutat · unbenutzt"), ansage("Altes Öl"))
        assertEquals(listOf("Meine Würze", "– kcal", "Zutat · ohne Nährwerte · unbenutzt"), ansage("Meine Würze"))
    }

    /** Teil der Nebenzeile, wie er dasteht: ganz (`true`), gekürzt (`false`) oder weggelassen (`null`). */
    private fun ganz(teil: String): Boolean? {
        val knoten = compose.onAllNodesWithText(teil, useUnmergedTree = true)
        if (knoten.fetchSemanticsNodes().none { it.layoutInfo.isPlaced }) return null
        val ergebnis = mutableListOf<TextLayoutResult>()
        knoten[0].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(ergebnis) }
        assertEquals(1, ergebnis.single().lineCount, teil)
        return !ergebnis.single().isLineEllipsized(0)
    }

    private fun produkt(quelle: String, rezepte: Int) {
        u.zutat("p", LANGER_NAME) {
            it.copy(energyKj = BigDecimal("2255"), barcode = TEST_CODE, marke = LANGE_MARKE, nutrientSource = quelle)
        }
        repeat(rezepte) { u.rezept("r$it", "Rezept $it", "p") }
        zeigen()
        compose.warteAufText(LANGER_NAME)
    }

    /** Eine lange Marke wird gekürzt, Herkunft und Verwendung bleiben ganz; vorgelesen wird alles. */
    @Test
    @Config(qualifiers = "w360dp-h891dp")
    fun langeMarkeVerdraengtNichts() {
        produkt("Open Food Facts", rezepte = 0)
        val zeile = "Produkt · $LANGE_MARKE · Open Food Facts · unbenutzt"
        assertEquals(listOf(LANGER_NAME, "539 kcal", zeile), compose.onNodeWithText(LANGER_NAME).fetchSemanticsNode().ansage())
        assertEquals(listOf(true, false, true, true), listOf("Produkt", " · $LANGE_MARKE", " · Open Food Facts", " · unbenutzt").map(::ganz))
    }

    /** Bleibt für die Marke kein sinnvoller Platz, entfällt sie ganz (kein „Fe…“); vorgelesen wird sie trotzdem. */
    @Test
    @Config(qualifiers = "w320dp-h891dp")
    fun markeOhnePlatzEntfaellt() {
        produkt("Open Food Facts", rezepte = 12)
        val zeile = "Produkt · $LANGE_MARKE · Open Food Facts · in 12 Rezepten"
        assertEquals(listOf(LANGER_NAME, "539 kcal", zeile), compose.onNodeWithText(LANGER_NAME).fetchSemanticsNode().ansage())
        assertEquals(listOf(true, null, true, true), listOf("Produkt", " · $LANGE_MARKE", " · Open Food Facts", " · in 12 Rezepten").map(::ganz))
    }

    /** Reicht der Platz auch ohne Marke nicht, kürzt die Herkunft; „in 12 Rezepten“ steht immer ganz da. */
    @Test
    @Config(qualifiers = "w320dp-h891dp")
    fun verwendungStehtImmerGanzDa() {
        produkt("Open Food Facts, von Hand geändert", rezepte = 12)
        assertEquals(
            listOf(true, null, false, true),
            listOf("Produkt", " · $LANGE_MARKE", " · Open Food Facts, geändert", " · in 12 Rezepten").map(::ganz),
        )
    }

    @Test
    fun chipFiltert() {
        bestand()
        zeigen()
        compose.warteAufText("Reis")
        compose.onNodeWithText("Unbenutzt").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Reis").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Meine Würze").assertExists()
    }

    @Test
    fun leereSuche() {
        bestand()
        zeigen()
        compose.warteAufText("Reis")
        compose.onNode(hasSetTextAction() and hasContentDescription("Zutaten suchen")).performTextInput("xyz")
        compose.warteAufText("Keine Zutat gefunden")
    }

    @Test
    fun neueZutat() {
        zeigen()
        compose.onNodeWithContentDescription("Neue Zutat").performClick()
        compose.warteAufText("Anlegen")
        compose.onNode(hasSetTextAction() and hasText("Name")).performTextInput("Paprika")
        compose.onNodeWithText("Anlegen").performClick()
        compose.warteBisWeg("Neue Zutat")
        assertEquals("Paprika", runBlocking { u.db.zutatDao().nachId(geoeffnet.single()) }?.canonicalName)
    }

    @Test
    fun neueZutatGibtEsSchon() {
        bestand()
        zeigen()
        compose.warteAufText("Reis")
        compose.onNodeWithContentDescription("Neue Zutat").performClick()
        compose.warteAufText("Anlegen")
        compose.onNode(hasSetTextAction() and hasText("Name")).performTextInput("reis")
        compose.onNodeWithText("Anlegen").performClick()
        compose.warteAufText("„Reis“ gibt es schon.")
        compose.onNodeWithText("Öffnen").performClick()
        compose.warteBisWeg("Neue Zutat")
        assertEquals("seed-reis", geoeffnet.single())
    }

    @Test
    fun vereinheitlichen() {
        val c = IngredientCatalog.canonicalName("Zwiebeln")
        u.zutat("a", "Zwiebeln") { it.copy(category = "Obst & Gemüse") }
        zeigen()
        compose.warteAufText("Zwiebeln")
        compose.onNodeWithContentDescription("Mehr").performClick()
        compose.onNodeWithText("Namen vereinheitlichen").performClick()
        compose.warteAufText("Zwiebeln → $c")
        compose.onNodeWithText("Anwenden").performClick()
        compose.warteAufText("1 Zutat angepasst")
    }

    @Test
    fun schonEinheitlich() {
        u.zutat("a", "Meine Würze") { it.copy(category = "Öle & Gewürze") }
        zeigen()
        compose.warteAufText("Meine Würze")
        compose.onNodeWithContentDescription("Mehr").performClick()
        compose.onNodeWithText("Namen vereinheitlichen").performClick()
        compose.warteAufText("Alle Namen sind schon einheitlich.")
        compose.onNodeWithText("OK").performClick()
        compose.warteBisWeg("Alle Namen sind schon einheitlich.")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun neuKnopfUeberDemRand() {
        bestand()
        zeigen()
        compose.warteAufText("Reis")
        compose.pruefeUeberRand(compose.onNodeWithContentDescription("Neue Zutat"))
    }

    private fun neuOeffnen() {
        compose.onNodeWithContentDescription("Neue Zutat").performClick()
        compose.warteAufText("Anlegen")
    }

    private fun scannen() {
        compose.onNodeWithText("Packung scannen").performClick()
        compose.onNode(hasText("Strichcode") and hasAnyAncestor(isPopup())).performClick()
        compose.waitForIdle()
    }

    @Test
    fun neueZutatMitKnopf() {
        zeigen()
        neuOeffnen()
        compose.onNodeWithText("Packung scannen").assertExists()
    }

    @Test
    fun hinweisNachScan() {
        u.scan.packung = haferflocken()
        zeigen()
        neuOeffnen()
        scannen()
        compose.warteAufText("Werte aus Open Food Facts werden übernommen")
        compose.onNode(hasSetTextAction() and hasText("Haferflocken")).assertExists()
        compose.onNodeWithText("Anlegen").performClick()
        compose.warteBisWeg("Neue Zutat")
        val z = runBlocking { u.db.zutatDao().nachId(geoeffnet.single()) }
        assertEquals("Open Food Facts", z?.nutrientSource)
    }

    @Test
    fun getippterNameBleibt() {
        u.scan.packung = haferflocken()
        zeigen()
        neuOeffnen()
        compose.onNode(hasSetTextAction() and hasText("Name")).performTextInput("Hafer")
        scannen()
        compose.warteAufText("Werte aus Open Food Facts werden übernommen")
        compose.onNode(hasSetTextAction() and hasText("Hafer")).assertExists()
    }

    @Test
    fun imKatalogOeffnetEditor() {
        u.zutat("h", "Haferflocken") { it.copy(barcode = TEST_CODE) }
        u.scan.imKatalog = de.foody.core.scan.ZutatTreffer("h", "Haferflocken")
        zeigen()
        neuOeffnen()
        scannen()
        compose.warteBisWeg("Anlegen")
        assertEquals("h", geoeffnet.single())
    }
}
