package de.foody.app.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.KAPITELMARKE_TAG
import de.foody.core.designsystem.komponenten.SEITENWECHSEL_MS
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.edo.LocalSeitenklang
import de.foody.core.designsystem.stil.edo.Seitenklang
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.tagebuch.EintragenStart
import de.foody.feature.heute.tagebuch.SofortStart
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class NavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController

    private fun tab(text: String) = compose.onNode(hasText(text) and isSelectable())

    private fun starten(bildschirme: Bildschirme = Bildschirme.platzhalter) {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme { Hauptgeruest(nav, bildschirme) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun handyZeigtKapitelmarke() {
        starten()
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertExists()
        tab("Woche").performClick()
        tab("Woche").assertIsSelected()
        compose.onNodeWithText("Wochenplan").assertExists()
    }

    /** Auch auf dem Tablet oben die Kapitelmarke statt der Seitenleiste (ADR 0023). */
    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun tabletZeigtKapitelmarke() {
        starten()
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertExists()
        tab("Einkauf").performClick()
        compose.onNodeWithText("Einkaufsliste").assertExists()
    }

    /** Wischen blättert zur nächsten Seite, die Marke folgt; zurück gewischt wieder Heute. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun wischenWechseltDieSeite() {
        starten()
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { swipeLeft() }
        tab("Rezepte").assertIsSelected()
        compose.onNodeWithText("Rezeptliste").assertExists()
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { swipeRight() }
        tab("Heute").assertIsSelected()
    }

    /**
     * Seitenwechsel gemächlich, gut eine Sekunde ([SEITENWECHSEL_MS]) statt einer knappen halben (Federung von Compose):
     * nach einem Kapitel-Tipp ist die Seite nach 0,8 s noch unterwegs und nach 1,5 s angekommen, nach dem Loslassen beim
     * Wischen (60 % gezogen) nach 0,6 s noch unterwegs. Mit der Federung lagen beide da schon.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun seitenwechselDauertGutEineSekunde() {
        starten()
        compose.waitForIdle()
        val rezepte = { compose.onNodeWithText("Rezeptliste").getBoundsInRoot().left.value }
        compose.mainClock.autoAdvance = false
        tab("Rezepte").performClick()
        compose.mainClock.advanceTimeBy(800)
        val unterwegs = rezepte()
        compose.mainClock.advanceTimeBy(700)
        val angekommen = rezepte()
        assertTrue(unterwegs - angekommen > 20f, "Kapitel: nach 0,8 s bei $unterwegs, am Ende $angekommen")
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(angekommen, rezepte(), 1f)

        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(width * 0.3f, 0f))
            moveBy(Offset(width * 0.3f, 0f))
            up()
        }
        val heute = { compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).getBoundsInRoot().left.value }
        compose.mainClock.advanceTimeBy(600)
        val wischUnterwegs = heute()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        tab("Heute").assertIsSelected()
        assertTrue(heute() - wischUnterwegs > 20f, "Wischen: nach 0,6 s bei $wischUnterwegs, am Ende ${heute()}")
    }

    /**
     * Im Necronomicon gleitet das Blatt beim Wischen nicht weg: Es bleibt liegen und rollt sich vom rechten Rand her ein
     * (Schritt 2); die nächste Seite liegt still darunter.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun necronomiconBlattBleibtLiegen() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.IMMERSIV) { Hauptgeruest(nav, Bildschirme.platzhalter) }
        }
        val heute = compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN)
        val vorher = heute.getBoundsInRoot().left
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.2f, 0f))
            moveBy(Offset(-width * 0.2f, 0f))
        }
        compose.waitForIdle()
        assertEquals(vorher.value, heute.getBoundsInRoot().left.value, 1f)
        val darunter = compose.onNodeWithText("Rezeptliste").getBoundsInRoot()
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { up() }
        assertTrue(darunter.left.value in 0f..200f, "Rezepte liegt bei ${darunter.left}")
    }

    /**
     * Im Ominösen gleiten die Seiten nicht: Beide bleiben liegen, schwarzer Nebel quillt über die alte und gibt die neue
     * frei (Schritt 3).
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun ominoesNebelStattGleiten() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.RUHIG) { Hauptgeruest(nav, Bildschirme.platzhalter) }
        }
        val heute = compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN)
        val vorher = heute.getBoundsInRoot().left
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.15f, 0f))
            moveBy(Offset(-width * 0.15f, 0f))
        }
        compose.waitForIdle()
        assertEquals(vorher.value, heute.getBoundsInRoot().left.value, 1f)
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { up() }
    }

    /**
     * Im Alten Geschmack gleitet die Seite nicht nur: Sie hängt unterwegs als kleinerer Wandteppich an einer Stange
     * (Schritt 4); bei 30 % gewischt ist der Inhalt von Heute deutlich schmaler als in Ruhe.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun alterGeschmackWandteppich() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme(stil = FoodyStil.SAGE, variante = StilVariante.IMMERSIV) { Hauptgeruest(nav, Bildschirme.platzhalter) }
        }
        val heute = compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN)
        val vorher = heute.getBoundsInRoot().width
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.15f, 0f))
            moveBy(Offset(-width * 0.15f, 0f))
        }
        compose.waitForIdle()
        assertTrue(heute.getBoundsInRoot().width < vorher * 0.97f, "${heute.getBoundsInRoot().width} gegen $vorher")
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { up() }
    }

    /**
     * Im Anime gleitet die Seite nicht mit dem Finger: Beim Panelschnitt rückt sie nur ein Stück, beim Fliegen bleibt
     * sie liegen, und ihre Panels fliegen (Schritt 5). Bei 30 % gewischt ist Heute höchstens ein Achtel gewandert.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun animeSeiteGleitetNicht() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme(stil = FoodyStil.ANIME, variante = StilVariante.IMMERSIV) { Hauptgeruest(nav, Bildschirme.platzhalter) }
        }
        val heute = compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN)
        val vorher = heute.getBoundsInRoot().left
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.15f, 0f))
            moveBy(Offset(-width * 0.15f, 0f))
        }
        compose.waitForIdle()
        val weg = vorher - heute.getBoundsInRoot().left
        assertTrue(weg < 411.dp / 8, "Heute ist $weg gewandert")
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { up() }
    }

    /**
     * Im Edo zupft der Seitenklang einmal, wenn die neue Seite liegt, mit dem Kapitel der Seite (Schritt 6b); beim
     * Start nicht. In anderen Stilen bleibt er still, auch wenn einer da ist.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun seitenklangNurImEdo() {
        val gezupft = mutableListOf<Int>()
        var stil by mutableStateOf(FoodyStil.EDO)
        compose.setContent {
            nav = rememberNavController()
            CompositionLocalProvider(LocalSeitenklang provides Seitenklang { gezupft += it }) {
                FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV) { Hauptgeruest(nav, Bildschirme.platzhalter) }
            }
        }
        compose.waitForIdle()
        assertEquals(emptyList(), gezupft)
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf(1), gezupft)
        stil = FoodyStil.ANIME
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf(1), gezupft)
    }

    /**
     * Im Edo gleiten die Seiten nicht: Beide bleiben liegen, Tusche oder ein Fächer deckt die alte zu und gibt die neue
     * frei (Schritt 6). Bei 30 % gewischt steht Heute noch an seinem Platz.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun edoSeiteBleibtLiegen() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme(stil = FoodyStil.EDO, variante = StilVariante.IMMERSIV) { Hauptgeruest(nav, Bildschirme.platzhalter) }
        }
        val heute = compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN)
        val vorher = heute.getBoundsInRoot().left
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.15f, 0f))
            moveBy(Offset(-width * 0.15f, 0f))
        }
        compose.waitForIdle()
        assertEquals(vorher.value, heute.getBoundsInRoot().left.value, 1f)
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { up() }
    }

    /**
     * Im Bayrischen bleibt die Seite beim Wischen ebenfalls liegen: Die Fensterläden klappen über ihr zu und geben die
     * neue frei (Plan „Seiten wischen“, Schritt 7).
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun bayrischSeiteBleibtLiegen() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme(stil = FoodyStil.BAYRISCH, variante = StilVariante.IMMERSIV) { Hauptgeruest(nav, Bildschirme.platzhalter) }
        }
        val heute = compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN)
        val vorher = heute.getBoundsInRoot().left
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.15f, 0f))
            moveBy(Offset(-width * 0.15f, 0f))
        }
        compose.waitForIdle()
        assertEquals(vorher.value, heute.getBoundsInRoot().left.value, 1f)
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { up() }
    }

    /**
     * Im Sternenkreuzer gleitet die Seite beim Wischen nicht weg (Schritt 8): Beim Warpsprung stürzt sie zur Mitte, bei
     * Schott und Holo-Scan bleibt sie liegen. Nach links rückt sie in keinem Fall.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun kreuzerSeiteGleitetNicht() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme(stil = FoodyStil.KREUZER, variante = StilVariante.IMMERSIV) { Hauptgeruest(nav, Bildschirme.platzhalter) }
        }
        val heute = compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN)
        val vorher = heute.getBoundsInRoot().left
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.15f, 0f))
            moveBy(Offset(-width * 0.15f, 0f))
        }
        compose.waitForIdle()
        assertTrue(heute.getBoundsInRoot().left.value >= vorher.value - 1f, "nach links gerückt")
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput { up() }
    }

    /** Das Zahnrad steht in der Marke, auf jeder Seite. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun zahnradInDerMarke() {
        starten()
        tab("Woche").performClick()
        compose.onNode(hasContentDescription("Einstellungen") and hasAnyAncestor(hasTestTag(KAPITELMARKE_TAG))).performClick()
        compose.onNodeWithText("Einstellungen").assertExists()
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        tab("Woche").assertIsSelected()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun zurueckVomTabFuehrtZuHeute() {
        starten()
        tab("Einkauf").performClick()
        tab("Einkauf").assertIsSelected()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        tab("Heute").assertIsSelected()
    }

    /** „In die Woche“ aus dem Rezept: Planen mit dem Rezept, Einplanen führt zum Rezept zurück. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun inDieWocheUndZurueckZumRezept() {
        starten()
        compose.runOnUiThread { nav.navigate(RezeptDetail("r1")) }
        compose.runOnUiThread { nav.navigate(WochePlanen("r1")) }
        compose.onNodeWithText("Planen mit Rezept r1").assertExists()
        compose.onNodeWithText(Platzhalter.EINPLANEN).performClick()
        compose.onNodeWithText("Rezept r1").assertExists()
    }

    /** Ein Detail liegt über den Seiten (ohne Marke); Zurück führt auf die Seite, von der es kam. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun detailUeberDenSeiten() {
        starten()
        tab("Rezepte").performClick()
        compose.runOnUiThread { nav.navigate(RezeptDetail("r1")) }
        compose.onNodeWithText("Rezept r1").assertExists()
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        tab("Rezepte").assertIsSelected()
        compose.onNodeWithText("Rezeptliste").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun rezepteTabZeigtListe() {
        starten()
        tab("Rezepte").performClick()
        compose.onNodeWithText("Rezeptliste").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun einkaufTabZeigtListe() {
        starten()
        tab("Einkauf").performClick()
        compose.onNodeWithText("Einkaufsliste").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun zumEinkaufWechseltTab() {
        // „Ansehen“ nach „Auf die Einkaufsliste“ im Rezeptdetail
        starten()
        tab("Rezepte").performClick()
        compose.runOnUiThread { nav.navigate(RezeptDetail("r1")) }
        compose.onNodeWithText("Rezept r1").assertExists()
        compose.runOnUiThread { nav.zumEinkauf() }
        tab("Einkauf").assertIsSelected()
        compose.onNodeWithText("Einkaufsliste").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        tab("Heute").assertIsSelected()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun zumEinkaufAusFruehererListe() {
        // „Zur aktuellen Liste“ auf einer früheren (gelöschten) Liste: zurück an den Anfang des Tabs
        starten()
        tab("Einkauf").performClick()
        compose.runOnUiThread { nav.navigate(EinkaufListe("alt")) }
        compose.onNodeWithText("Liste alt").assertExists()
        compose.runOnUiThread { nav.zumEinkauf() }
        compose.onNodeWithText("Einkaufsliste").assertExists()
        compose.onNodeWithText("Liste alt").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun einstellungenZumServer() {
        starten()
        compose.runOnUiThread { nav.navigate(Einstellungen) }
        compose.onNodeWithText("Einstellungen").assertExists()
        compose.runOnUiThread { nav.navigate(ServerVerbinden) }
        compose.onNodeWithText("Server verbinden").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Server verbinden").assertDoesNotExist()
        compose.onNodeWithText("Einstellungen").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun einstellungenZumZutatenkatalog() {
        starten()
        compose.runOnUiThread { nav.navigate(Einstellungen) }
        compose.runOnUiThread { nav.navigate(Zutaten) }
        compose.onNodeWithText("Zutatenkatalog").assertExists()
        compose.runOnUiThread { nav.navigate(Zutat("z1")) }
        compose.onNodeWithText("Zutat z1").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Zutat z1").assertDoesNotExist()
        compose.onNodeWithText("Zutatenkatalog").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun wocheTabZeigtPlan() {
        starten()
        tab("Woche").performClick()
        compose.onNodeWithText("Wochenplan").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun kochenOhneKapitelmarke() {
        starten()
        compose.runOnUiThread { nav.navigate(Kochen("r1", 2)) }
        compose.onNodeWithText("Rezept r1 · 2 Portionen").assertExists()
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertDoesNotExist()
        compose.runOnUiThread { nav.popBackStack() }
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertExists()
    }

    /**
     * Nach dem Wischen wirkt ein Tipp, sobald die Seite fast liegt, nicht erst, wenn sie ganz zur Ruhe gekommen ist:
     * Solange der Pager scrollt, nimmt er sonst jeden Tipp als „Anhalten“ und der Knopf bekommt nichts (2026-12-07).
     * Die Seite gleitet dabei zu Ende.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun tippenKurzNachDemWischen() {
        starten()
        compose.waitForIdle()
        val knopf = { compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).getBoundsInRoot().left.value }
        val liegt = knopf()
        tab("Rezepte").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(Hauptgeruest.SEITEN).performTouchInput {
            down(center)
            moveBy(Offset(width * 0.3f, 0f))
            moveBy(Offset(width * 0.3f, 0f))
            up()
        }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("Eintragen ${Platzhalter.TAG} SNACK").assertExists()
        compose.runOnUiThread { nav.popBackStack() }
        compose.waitForIdle()
        assertEquals(liegt, knopf(), 1f)
    }

    /** Heute öffnet Eintragen als eigenes Ziel; Zurück führt wieder nach Heute. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun eintragenAusHeuteUndZurueck() {
        starten()
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).performClick()
        compose.onNodeWithText("Eintragen ${Platzhalter.TAG} SNACK").assertExists()
        compose.runOnUiThread {
            val ziel = nav.currentBackStackEntry!!.toRoute<Eintragen>()
            assertEquals(Platzhalter.TAG.toString(), ziel.datum)
            assertEquals("SNACK", ziel.mahlzeit)
            assertNull(ziel.sofort)
            nav.popBackStack()
        }
        compose.runOnIdle { assertTrue(nav.currentBackStackEntry!!.destination.hasRoute<Heute>()) }
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).assertExists()
    }

    /** Eintragen liegt über den Seiten wie ein Detail (ohne Marke); Zurück führt auf dieselbe Seite. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun eintragenUeberDenSeiten() {
        starten()
        tab("Woche").performClick()
        markenEintragen().performClick()
        compose.onNodeWithText("Eintragen ${LocalDate.now()} null").assertExists()
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        tab("Woche").assertIsSelected()
    }

    /**
     * Eintragen mit Sofort-Start (Widgets, „Scannen“ und „Foto“ in den Szenen) öffnet ohne Überblendung: „Heute“ ist
     * gleich weg, Kamera bzw. Scanner gehen über der leeren Seite auf. Geschlossen (Abbrechen wie Speichern) blendet die
     * Seite aus wie jede andere. Ohne Sofort-Start blendet Eintragen auch beim Öffnen wie gewohnt.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun sofortZielOhneUebergang() {
        // Heute mit dem Knopf oben: Sein Einblenden darunter soll das Ausblenden des Texts in der Mitte nicht verdecken
        starten(
            Bildschirme.platzhalter.mitHeute { nav ->
                Box(Modifier.fillMaxSize().padding(top = 24.dp), contentAlignment = Alignment.TopCenter) {
                    Button(onClick = { nav.eintragenOeffnen(EintragenStart(Platzhalter.TAG, Mahlzeit.SNACK)) }) {
                        Text(Platzhalter.SNACK_EINTRAGEN)
                    }
                }
            },
        )
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val sofort = "Eintragen ${Platzhalter.TAG} null SCANNEN"
        compose.runOnUiThread { nav.navigate(EintragenStart(Platzhalter.TAG, null, SofortStart.SCANNEN).alsZiel()) }
        // Ein paar Bilder, weit vor dem Ende einer Überblendung (700 ms)
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(sofort).assertExists()
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).assertDoesNotExist()
        // Schließen: Die Seite verblasst (ihr Text verliert Kontrast), statt voll stehen zu bleiben und dann zu verschwinden
        compose.runOnUiThread { nav.popBackStack() }
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        val anfangs = compose.onNodeWithText(sofort).captureToImage().kontrast()
        repeat(25) { compose.mainClock.advanceTimeByFrame() }
        val spaeter = compose.onNodeWithText(sofort).captureToImage().kontrast()
        assertTrue(spaeter < anfangs / 2, "blendet aus: Kontrast $anfangs → $spaeter")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText(sofort).assertDoesNotExist()
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).assertExists()
        // Zum Vergleich ohne Sofort-Start: nach denselben Bildern liegt „Heute“ noch unter der Einblendung
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.navigate(EintragenStart(Platzhalter.TAG).alsZiel()) }
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).assertExists()
        compose.mainClock.autoAdvance = true
    }

    /** Meldet Eintragen zweimal fertig, schließt es nur sich selbst: „Heute“ bleibt, genau einmal auf dem Stapel. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun eintragenSchliesstNurEinmal() {
        starten()
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).performClick()
        compose.onNodeWithText("Eintragen ${Platzhalter.TAG} SNACK").assertExists()
        compose.onNodeWithText(Platzhalter.ZWEIMAL_FERTIG).performClick()
        compose.runOnIdle {
            assertTrue(nav.currentBackStackEntry?.destination?.hasRoute<Heute>() == true, "jetzt: ${nav.currentBackStackEntry?.destination}")
            // Unter „Heute“ liegt kein weiteres Ziel (nur der Graph): „Heute“ ist genau einmal da
            assertNull(nav.previousBackStackEntry)
        }
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).assertExists()
    }

    /**
     * Auch wenn Eintragen nicht vorne (RESUMED) ist, schließt „fertig“ die Seite – etwa nach einem abgebrochenen
     * Sofort-Scan, solange die Scanner-Activity noch obenauf liegt, oder während der Einblendung. Hier: in der Einblendung
     * (der Eintrag ist erst STARTED), zweimal gemeldet, einmal zurück.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun eintragenSchliesstAuchNichtVorne() {
        starten()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.navigate(EintragenStart(Platzhalter.TAG, Mahlzeit.SNACK).alsZiel()) }
        // Ein paar Bilder der Einblendung (700 ms), nicht bis zum Ende
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.runOnUiThread {
            val eintrag = nav.currentBackStackEntry!!
            assertTrue(eintrag.destination.hasRoute<Eintragen>())
            assertEquals(Lifecycle.State.STARTED, eintrag.lifecycle.currentState, "Voraussetzung: noch in der Einblendung")
        }
        // Semantik statt Tippen: Während der Überblendung liegen beide Seiten übereinander
        compose.onNodeWithText(Platzhalter.ZWEIMAL_FERTIG).performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnUiThread {
            assertTrue(nav.currentBackStackEntry?.destination?.hasRoute<Heute>() == true, "jetzt: ${nav.currentBackStackEntry?.destination}")
            assertNull(nav.previousBackStackEntry)
        }
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText(Platzhalter.SNACK_EINTRAGEN).assertExists()
    }

    /**
     * Ein zweiter Tipp, solange Heute noch ausblendet (700 ms), öffnet keine zweite Seite Eintragen: Speichern führt
     * danach zurück nach Heute statt auf eine zweite, leere Seite.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun doppeltippAusHeuteOeffnetEintragenEinmal() {
        starten()
        doppeltippInDerUeberblendung(Platzhalter.SNACK_EINTRAGEN)
        compose.runOnUiThread {
            assertTrue(nav.currentBackStackEntry!!.destination.hasRoute<Eintragen>())
            assertTrue(nav.previousBackStackEntry!!.destination.hasRoute<Heute>(), "darunter: ${nav.previousBackStackEntry?.destination}")
        }
    }

    /** Ebenso aus dem Tagebuch: genau eine Seite Eintragen über dem Tag. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun doppeltippAusDemTagebuchOeffnetEintragenEinmal() {
        starten()
        compose.runOnUiThread { nav.navigate(TagebuchTag("2026-10-24")) }
        compose.onNodeWithText("Tagebuch 2026-10-24").assertExists()
        doppeltippInDerUeberblendung(Platzhalter.TAGEBUCH_EINTRAGEN)
        compose.runOnUiThread {
            assertEquals("2026-10-24", nav.currentBackStackEntry!!.toRoute<Eintragen>().datum)
            assertTrue(nav.previousBackStackEntry!!.destination.hasRoute<TagebuchTag>(), "darunter: ${nav.previousBackStackEntry?.destination}")
        }
    }

    /**
     * Auch sonst öffnet ein Doppeltipp nur eine Seite: zweimal schnell auf ein Rezept, dann führt „Zurück“ gleich nach
     * Heute statt auf dasselbe Rezept.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun doppeltippOeffnetEinRezeptEinmal() {
        starten(
            Bildschirme.platzhalter.mitHeute { nav ->
                Platzhalter("Heute", aktionText = "Rezept öffnen", onAktion = { nav.oeffnen(RezeptDetail("r1")) })
            },
        )
        doppeltippInDerUeberblendung("Rezept öffnen")
        compose.runOnUiThread {
            val rezepte = nav.currentBackStack.value.count { it.destination.hasRoute<RezeptDetail>() }
            assertEquals(1, rezepte, "Rezeptseiten auf dem Stapel")
            assertTrue(nav.previousBackStackEntry!!.destination.hasRoute<Heute>(), "darunter: ${nav.previousBackStackEntry?.destination}")
        }
    }

    /**
     * Tippt [knopf] an und noch einmal, während die Seite in der Überblendung ausblendet. Semantik statt Tippen: Beide
     * Seiten liegen dann übereinander.
     */
    private fun doppeltippInDerUeberblendung(knopf: String) {
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(knopf).performSemanticsAction(SemanticsActions.OnClick)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(knopf).performSemanticsAction(SemanticsActions.OnClick)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    /** Knopf „Eintragen“ der Kapitelmarke (Aktion, kein Reiter) – nicht der Text der Platzhalter-Seite. */
    private fun markenEintragen() = compose.onNode(
        hasContentDescription("Eintragen") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and hasAnyAncestor(hasTestTag(KAPITELMARKE_TAG)),
    )

    /** Vier Kapitel der Reihe nach, daneben „Eintragen“: öffnet Eintragen für heute, ohne Mahlzeit. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun eintragenInDerKapitelmarke() {
        starten()
        val x = listOf("Heute", "Rezepte", "Woche", "Einkauf").map {
            compose.onNode(hasText(it) and hasAnyAncestor(hasTestTag(KAPITELMARKE_TAG))).fetchSemanticsNode().boundsInRoot.left
        }
        assertEquals(x.sorted(), x, "Reihenfolge Heute · Rezepte · Woche · Einkauf")
        markenEintragen().performClick()
        compose.runOnIdle {
            val ziel = nav.currentBackStackEntry!!.toRoute<Eintragen>()
            assertEquals(LocalDate.now().toString(), ziel.datum)
            assertNull(ziel.mahlzeit)
            assertNull(ziel.sofort)
        }
    }

    /** Von der Seite Rezepte eingetragen: Zurück führt dorthin, der Reiter Rezepte bleibt markiert. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun eintragenAusRezepteFuehrtZurueck() {
        starten()
        tab("Rezepte").performClick()
        markenEintragen().performClick()
        compose.runOnIdle { assertTrue(nav.currentBackStackEntry!!.destination.hasRoute<Eintragen>()) }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Rezeptliste").assertExists()
        tab("Rezepte").assertIsSelected()
    }

    /** Nach dem Einschub markieren die Reiter weiter sich selbst; „Eintragen“ ist nie ein Reiter. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun reiterNachEintragenRichtigMarkiert() {
        starten()
        tab("Heute").assertIsSelected()
        tab("Eintragen").assertDoesNotExist()
        for (t in listOf("Rezepte", "Woche", "Einkauf")) {
            tab(t).performClick()
            tab(t).assertIsSelected()
        }
        markenEintragen().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    /** Zweimal „Eintragen“ in der Marke im selben Bild: genau eine Seite. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun eintragenAusDerMarkeNurEinmal() {
        starten()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        markenEintragen().performSemanticsAction(SemanticsActions.OnClick)
        markenEintragen().performSemanticsAction(SemanticsActions.OnClick)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.autoAdvance = true
        compose.runOnIdle {
            assertTrue(nav.currentBackStackEntry!!.destination.hasRoute<Eintragen>())
            assertTrue(nav.previousBackStackEntry!!.destination.hasRoute<Heute>(), "darunter: ${nav.previousBackStackEntry?.destination}")
        }
    }

    /**
     * Schmales Handy bei Schrift 130 %: „Eintragen“ und das Zahnrad bleiben ganz im Bild; die Kapitel lassen sich
     * schieben, „Einkauf“ ist erreichbar und wählbar.
     */
    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun kapitelmarkeBeiGrosserSchrift() {
        RuntimeEnvironment.setFontScale(1.3f)
        starten()
        val bild = compose.onRoot().fetchSemanticsNode().boundsInRoot
        for (knopf in listOf("Eintragen", "Einstellungen")) {
            val r = compose.onNode(hasContentDescription(knopf) and hasAnyAncestor(hasTestTag(KAPITELMARKE_TAG))).fetchSemanticsNode().boundsInRoot
            assertTrue(r.left >= bild.left && r.right <= bild.right + 0.5f, "$knopf $r liegt nicht ganz im Bild $bild")
        }
        tab("Einkauf").performScrollTo().performClick()
        tab("Einkauf").assertIsSelected()
    }

    @Test
    fun eintragenZielRundreise() {
        val heute = LocalDate.of(2026, 11, 22)
        val start = EintragenStart(LocalDate.of(2026, 10, 24), Mahlzeit.MITTAGESSEN, SofortStart.FOTO)
        val ziel = start.alsZiel("a")
        assertEquals("a", ziel.auftrag)
        assertEquals(start, ziel.alsStart(heute))
        // Ungültiges aus einem alten Stapel: heute, nach Uhrzeit, ohne Sofort-Start
        assertEquals(EintragenStart(heute, null, null), Eintragen("kaputt", "QUARK", "BLITZ", "a").alsStart(heute))
        // Je Öffnen ein neuer Auftrag
        assertNotEquals(start.alsZiel().auftrag, start.alsZiel().auftrag)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun kochenZuRezeptAnpassen() {
        starten()
        compose.runOnUiThread {
            nav.navigate(RezeptDetail("r1"))
            nav.navigate(Kochen("r1", 2))
            nav.zuRezeptAnpassen("r1", 2)
        }
        compose.onNodeWithText("Rezept r1 bearbeiten · gekocht mit 2").assertExists()
        compose.runOnUiThread {
            assertTrue(runCatching { nav.getBackStackEntry<Kochen>() }.isFailure, "Kochen liegt nicht mehr im Stapel")
            nav.popBackStack()
        }
        compose.onNodeWithText("Rezept r1").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun rezeptNeuUndBearbeiten() {
        starten()
        compose.runOnUiThread { nav.navigate(RezeptNeu) }
        compose.onNodeWithText("Neues Rezept").assertExists()
        compose.runOnUiThread { nav.navigate(RezeptBearbeiten("r1")) }
        compose.onNodeWithText("Rezept r1 bearbeiten").assertExists()
    }

    /** Hellster minus dunkelster Bildpunkt: verblasst ein Text, sinkt er. */
    private fun ImageBitmap.kontrast(): Float {
        val punkte = toPixelMap()
        val helligkeiten = (0 until punkte.width).flatMap { x -> (0 until punkte.height).map { y -> punkte[x, y].luminance() } }
        return helligkeiten.max() - helligkeiten.min()
    }
}
