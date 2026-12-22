package de.foody.feature.zutaten

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.scan.ZutatTreffer
import de.foody.core.testing.ansage
import de.foody.domain.IngredientCatalog
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.NutrientBasis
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
import kotlin.test.assertTrue

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class ZutatEditorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var u: ZutatenTestUmgebung
    private var fertig = 0

    @Before
    fun setUp() {
        u = ZutatenTestUmgebung()
    }

    @After
    fun tearDown() = u.schliessen()

    private fun zeigen(id: String): ZutatEditorViewModel {
        val vm = u.editor()
        compose.setContent {
            FoodyTheme {
                val inhalt = @Composable { ZutatEditorRoute(id, onFertig = { fertig++ }, vm = vm) }
                inhalt()
            }
        }
        compose.warteAufText("Speichern")
        compose.warteAufText("Name") // erst nach dem Laden da; die Abfrage lässt die Hauptschleife laufen
        return vm
    }

    private fun feld(beschriftung: String) = compose.onNode(hasSetTextAction() and hasText(beschriftung))

    private fun reis() = u.zutat("seed-reis", "Reis") {
        it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1502"), densityGPerMl = BigDecimal("0.85"))
    }

    private fun menue(eintrag: String) {
        compose.onNodeWithContentDescription("Mehr").performClick()
        compose.onNodeWithText(eintrag).performClick()
    }

    @Test
    fun felderZeigenWerte() {
        reis()
        zeigen("seed-reis")
        compose.warteAufText("359")
        compose.onNodeWithText("0,85").assertExists()
    }

    @Test
    fun synonymeSichtbar() {
        u.zutat("z", IngredientCatalog.canonicalName("Zwiebeln"))
        zeigen("z")
        compose.warteAufTeil("Auch: ")
    }

    @Test
    fun kategorieChipSetzt() {
        reis()
        val vm = zeigen("seed-reis")
        compose.onNodeWithText("Milch & Käse").performScrollTo().performClick()
        compose.waitUntil(5_000) { vm.zustand.value.entwurf?.kategorie == "Milch & Käse" }
    }

    @Test
    fun freieKategorieAlsChip() {
        u.zutat("z", "Würze") { it.copy(category = "Gewürzregal") }
        zeigen("z")
        compose.onNodeWithText("Gewürzregal").assertIsSelected()
    }

    @Test
    fun feldfehlerNachFertig() {
        reis()
        zeigen("seed-reis")
        feld("kcal").performTextReplacement("5000")
        compose.onAllNodesWithText("0 bis 1.000").fetchSemanticsNodes().let { assertEquals(0, it.size) }
        feld("kcal").performImeAction()
        compose.warteAufText("0 bis 1.000")
    }

    /** V15: Gescannte Felder sagen TalkBack ihre Herkunft; mit einem Fehler zählt nur der. */
    @Test
    fun gescannteFelderSagenHerkunft() {
        reis()
        val vm = zeigen("seed-reis")
        compose.runOnIdle { vm.packungUebernehmen(haferflocken()) }
        compose.warteAufText("Werte aus Open Food Facts – bitte prüfen")
        fun ansage(beschriftung: String) = feld(beschriftung).performScrollTo().fetchSemanticsNode().ansage()
        val herkunft = "vorausgefüllt aus Open Food Facts, bitte prüfen"
        assertEquals(listOf("359", "kcal", herkunft), ansage("kcal"))
        assertEquals(listOf("13,5", "Eiweiß", herkunft), ansage("Eiweiß"))
        assertEquals(listOf("Ballaststoffe"), ansage("Ballaststoffe"))
        feld("kcal").performTextReplacement("5000")
        feld("kcal").performImeAction()
        compose.warteAufText("0 bis 1.000")
        val mitFehler = ansage("kcal")
        assertTrue("0 bis 1.000" in mitFehler && herkunft !in mitFehler, "$mitFehler")
    }

    /**
     * V15: „bitte prüfen“ nur, solange ein Feld das Symbol trägt; ein Feld mit Fehler trägt es nicht. Die Quelle steht
     * weiter im Feld „Quelle“.
     */
    @Test
    fun hinweisNurMitMarkiertemFeld() {
        reis()
        val vm = zeigen("seed-reis")
        // 1.195 kcal: der gescannte Wert selbst ist ungültig
        compose.runOnIdle { vm.packungUebernehmen(haferflocken(kj = "5000")) }
        compose.warteAufText("Werte aus Open Food Facts – bitte prüfen")
        for (f in listOf("Eiweiß", "Kohlenhydrate", "davon Zucker", "Fett")) feld(f).performScrollTo().performTextReplacement("1")
        compose.waitForIdle()
        assertEquals(1, compose.onAllNodesWithText("Werte aus Open Food Facts – bitte prüfen").fetchSemanticsNodes().size, "Strichcode")
        feld("Strichcode").performScrollTo().performTextReplacement("")
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("Werte aus Open Food Facts – bitte prüfen").fetchSemanticsNodes().size)
        compose.onNode(hasSetTextAction() and hasText("Open Food Facts")).assertExists()
    }

    /** ADR 0026, Punkte 3, 4 und 7: Der Editor nennt Art, Marke und Herkunft; bei Open Food Facts mit Lizenz. */
    private fun artUndHerkunft(id: String, art: String, herkunft: String) {
        u.herkunftsBeispiele()
        zeigen(id)
        compose.onNodeWithText(art).assertExists()
        compose.onNodeWithText(herkunft).assertExists()
    }

    @Test
    fun startzutatZeigtHerkunft() {
        artUndHerkunft("seed-reis", "Art: Zutat", "Herkunft: Startdaten")
        compose.onNode(hasSetTextAction() and hasText("Näherungswert (Startdaten)")).assertExists()
    }

    @Test
    fun blsZutatZeigtHerkunft() = artUndHerkunft("bls", "Art: Zutat", "Herkunft: BLS")

    @Test
    fun produktZeigtMarkeUndLizenz() {
        artUndHerkunft("off", "Art: Produkt · Ferrero", "Herkunft: Open Food Facts (openfoodfacts.org), Lizenz ODbL")
        compose.onNodeWithText("PRODUKT").assertExists()
    }

    @Test
    fun eigeneAngabeZeigtHerkunft() = artUndHerkunft("eigen", "Art: Zutat", "Herkunft: Eigene Angabe")

    @Test
    fun werteOhneQuelle() = artUndHerkunft("ohne-quelle", "Art: Zutat", "Herkunft: nicht angegeben")

    @Test
    fun ohneWerte() = artUndHerkunft("ohne-werte", "Art: Zutat", "Herkunft: ohne Nährwerte")

    /** Werte von Hand geändert: Der Editor nennt schon vor dem Speichern die Herkunft, die gespeichert wird. */
    @Test
    fun werteVonHandZeigenWasGespeichertWird() {
        u.herkunftsBeispiele()
        zeigen("bls")
        feld("kcal").performTextReplacement("30")
        compose.warteAufText("Herkunft nach dem Speichern: Eigene Angabe (bisher BLS)")
        feld("kcal").performTextReplacement("28")
        compose.warteAufText("Herkunft: BLS")
        feld("kcal").performTextReplacement("30")
        compose.onNodeWithText("Speichern").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Speichern").fetchSemanticsNodes().isNotEmpty() && fertig == 1 }
        assertEquals(NaehrwertHerkunft.EIGENE_ANGABE, runBlocking { u.db.zutatDao().nachId("bls") }?.naehrwertHerkunft)
    }

    /** Regel 42: Ein Produkt aus Open Food Facts nennt nach einer Änderung von Hand weiter Quelle und Lizenz. */
    @Test
    fun openFoodFactsVonHandGeaendert() {
        u.herkunftsBeispiele()
        zeigen("off")
        feld("kcal").performTextReplacement("530")
        compose.warteAufText(
            "Herkunft nach dem Speichern: Open Food Facts (openfoodfacts.org), Lizenz ODbL, von Hand geändert (bisher Open Food Facts)",
        )
        feld("kcal").performTextReplacement("539")
        compose.warteAufText("Herkunft: Open Food Facts (openfoodfacts.org), Lizenz ODbL")
        feld("kcal").performTextReplacement("530")
        compose.onNodeWithText("Speichern").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Speichern").fetchSemanticsNodes().isNotEmpty() && fertig == 1 }
        val z = runBlocking { u.db.zutatDao().nachId("off") }
        assertEquals("Open Food Facts, von Hand geändert" to NaehrwertHerkunft.OPEN_FOOD_FACTS, z?.nutrientSource to z?.naehrwertHerkunft)
    }

    /** V15: Kategorie und Bezugsmenge sind je eine Gruppe, aus der genau eins gilt. */
    @Test
    fun auswahlgruppen() {
        reis()
        zeigen("seed-reis")
        val gruppe = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)
        for (t in listOf("Milch & Käse", "Keine", "je 100 g", "je 100 ml")) {
            compose.onNodeWithText(t).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assert(hasAnyAncestor(gruppe))
        }
    }

    @Test
    fun zurueckMitAenderungFragt() {
        reis()
        zeigen("seed-reis")
        feld("Dichte (g/ml)").performTextReplacement("1")
        compose.onNodeWithContentDescription("Zurück").performClick()
        compose.warteAufText("Änderungen verwerfen?")
        assertEquals(0, fertig)
        compose.onNodeWithText("Verwerfen").performClick()
        compose.warteBisWeg("Änderungen verwerfen?")
        assertEquals(1, fertig)
    }

    @Test
    fun loeschenFragt() {
        u.zutat("z", "Würze")
        zeigen("z")
        menue("Löschen")
        compose.warteAufText("„Würze“ löschen?")
        compose.onNodeWithText("Löschen").performClick()
        compose.warteBisWeg("„Würze“ löschen?")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Speichern").fetchSemanticsNodes().isNotEmpty() && fertig == 1 }
    }

    @Test
    fun inVerwendungBietetZusammenfuehren() {
        u.zutat("z", "Würze")
        u.zutat("y", "Gewürz")
        u.rezept("r1", "A", "z")
        u.rezept("r2", "B", "z")
        zeigen("z")
        menue("Löschen")
        compose.onNodeWithText("Löschen").performClick()
        compose.warteAufText(inVerwendungText(2))
        compose.onNodeWithText("Zusammenführen …").performClick()
        compose.warteAufText("Gewürz")
        compose.onNodeWithText("Zusammenführen mit …").assertExists()
    }

    @Test
    fun zielwahlOhneSichSelbst() {
        u.zutat("alt", "Zwiebeln")
        u.zutat("neu", "Zwiebel")
        zeigen("alt")
        val vorher = compose.onAllNodesWithText("Zwiebeln").fetchSemanticsNodes().size
        menue("Zusammenführen mit …")
        compose.warteAufText("Zwiebel")
        assertEquals(vorher, compose.onAllNodesWithText("Zwiebeln").fetchSemanticsNodes().size)
    }

    @Test
    fun zusammenfuehrenBestaetigt() {
        u.zutat("alt", "Zwiebeln")
        u.zutat("neu", "Zwiebel")
        u.rezept("r1", "A", "alt")
        u.rezept("r2", "B", "alt")
        u.rezept("r3", "C", "alt")
        zeigen("alt")
        menue("Zusammenführen mit …")
        compose.warteAufText("Zwiebel")
        compose.onNodeWithText("Zwiebel").performClick()
        compose.warteAufText(zusammenfuehrenFrage("Zwiebeln", "Zwiebel", 3))
        compose.onNodeWithText("Zusammenführen").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Speichern").fetchSemanticsNodes().isNotEmpty() && fertig == 1 }
    }

    @Test
    fun nameVergebenFragtZusammenfuehren() {
        u.zutat("alt", "Zwiebeln")
        u.zutat("neu", "Zwiebel")
        zeigen("alt")
        feld("Name").performTextReplacement("Zwiebel")
        compose.onNodeWithText("Speichern").performClick()
        compose.warteAufText("„Zwiebel“ gibt es schon. Diese Zutat damit zusammenführen?")
        compose.onNodeWithText("Zusammenführen").performClick()
        compose.warteAufText(zusammenfuehrenFrage("Zwiebeln", "Zwiebel", 0))
    }

    @Test
    fun verwendetIn() {
        reis()
        u.rezept("r1", "Reispfanne", "seed-reis")
        u.rezept("r2", "curry", "seed-reis")
        zeigen("seed-reis")
        compose.warteAufText("Verwendet in: curry, Reispfanne")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun speichernUeberDemRand() {
        reis()
        zeigen("seed-reis")
        compose.pruefeUeberRand(compose.onNodeWithText("Speichern"))
    }

    /** „Packung scannen“ → „Strichcode“ (Eintrag im Menü, nicht der Abschnitt gleichen Namens). */
    private fun scannen() {
        compose.onNodeWithText("Packung scannen").performScrollTo().performClick()
        compose.onNode(hasText("Strichcode") and hasAnyAncestor(isPopup())).performClick()
        compose.waitForIdle()
    }

    @Test
    fun knopfImNaehrwertAbschnitt() {
        reis()
        zeigen("seed-reis")
        val knopf = compose.onNodeWithText("Packung scannen").fetchSemanticsNode().boundsInRoot
        val abschnitt = compose.onNodeWithText("NÄHRWERTE").fetchSemanticsNode().boundsInRoot
        val kcal = feld("kcal").fetchSemanticsNode().boundsInRoot
        assertTrue(knopf.top > abschnitt.bottom - 0.5f && knopf.bottom < kcal.top + 0.5f, "Knopf $knopf, Abschnitt $abschnitt, kcal $kcal")
    }

    @Test
    fun markierteFelder() {
        reis()
        u.scan.packung = haferflocken()
        val vm = zeigen("seed-reis")
        scannen()
        compose.warteAufText("Werte aus Open Food Facts – bitte prüfen")
        compose.onNode(hasSetTextAction() and hasText("13,5")).assertExists()
        assertTrue(vm.zustand.value.markiert.isNotEmpty())
    }

    @Test
    fun onlineAbrufenNachImKatalog() {
        reis()
        u.scan.imKatalog = ZutatTreffer("seed-reis", "Reis")
        u.scan.packung = haferflocken()
        zeigen("seed-reis")
        scannen()
        compose.warteAufText("Diese Packung gehört schon zu dieser Zutat")
        compose.onNodeWithText("Online abrufen").performScrollTo().performClick()
        compose.warteAufText("Werte aus Open Food Facts – bitte prüfen")
        compose.warteBisWeg("Online abrufen")
    }

    @Test
    fun strichcodeGehoertDialogFuehrtZurBestaetigung() {
        u.zutat("alt", "Zwiebeln")
        u.zutat("neu", "Zwiebel") { it.copy(barcode = TEST_CODE) }
        u.scan.imKatalog = ZutatTreffer("neu", "Zwiebel")
        zeigen("alt")
        scannen()
        compose.warteAufText("Diesen Strichcode hat schon „Zwiebel“.")
        compose.onNodeWithText("Zusammenführen …").performClick()
        compose.warteAufText(zusammenfuehrenFrage("Zwiebeln", "Zwiebel", 0))
    }
}
