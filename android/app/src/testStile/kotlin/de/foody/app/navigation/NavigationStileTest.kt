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

/** Blättern zwischen den Hauptseiten in den ruhenden Stilen (ADR 0025): Wechsel je Stil und der Klang im Edo. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class NavigationStileTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController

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
}
