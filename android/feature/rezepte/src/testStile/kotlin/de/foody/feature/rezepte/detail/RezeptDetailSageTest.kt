package de.foody.feature.rezepte.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.ArbeitsschrittEntity
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.RezeptEntity
import de.foody.core.data.db.RezeptZutatEntity
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.fotos.FotoAblage
import de.foody.core.data.rezepte.RezeptRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.MeasureUnit
import de.foody.feature.rezepte.bestand
import de.foody.feature.rezepte.einkauf
import de.foody.feature.rezepte.pruefeNichtsAbgeschnitten
import de.foody.feature.rezepte.testDatenbank
import de.foody.feature.rezepte.warteAufText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Das Rezept als Grimoire-Seite der Sage (ruhender Stil, ADR 0025): Reiter, Aktionen, Archiv. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h1600dp")
class RezeptDetailSageTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: FoodyDatenbank
    private val gekocht = mutableListOf<Pair<String, Int>>()
    private val bearbeitet = mutableListOf<String>()
    private val dupliziert = mutableListOf<String>()
    private var zurueck = 0
    private var einkauf = 0
    private val woche = mutableListOf<String>()

    @Before
    fun setUp() {
        db = testDatenbank()
        runBlocking {
            db.bestand()
            db.arbeitsschrittDao().upsert(ArbeitsschrittEntity("s1", "r1", 0, "Reis kochen."))
        }
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    private fun zeigen(id: String = "r1", stil: FoodyStil = FoodyStil.MILCHGLAS) {
        val vm = halter.behalten(RezeptDetailViewModel(RezeptRepository(db, FotoAblage(RuntimeEnvironment.getApplication()), EmptyCoroutineContext) { 1_000L }, db.einkauf()))
        compose.setContent {
            FoodyTheme(stil = stil) {
                val inhalt = @androidx.compose.runtime.Composable {
                    RezeptDetailRoute(
                        id, onKochen = { r, p -> gekocht += r to p }, onBearbeiten = { bearbeitet += it },
                        onDupliziert = { dupliziert += it }, onZurueck = { zurueck++ }, onEinkauf = { einkauf++ },
                        onWoche = { woche += it }, vm = vm,
                    )
                }
                inhalt()
            }
        }
    }

    @Test
    fun grimoireSeiteMitReitern() {
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("AUS DEM GRIMOIRE")
        compose.warteAufText("400 g")
        compose.onNodeWithContentDescription("Mehr Portionen").performClick()
        compose.warteAufText("600 g")
        compose.onNodeWithContentDescription("Zubereitung").performClick()
        compose.warteAufText("Reis kochen.")
        compose.onNodeWithContentDescription("Schritt 1").assertExists()
        compose.onNodeWithContentDescription("Nährwerte").performClick()
        compose.warteAufText("Energie")
        compose.onNodeWithText("3 PORTIONEN").assertExists()
    }

    @Test
    fun grimoireAktionen() {
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("AUS DEM GRIMOIRE")
        compose.onNodeWithContentDescription("Kochen").performClick()
        assertEquals(listOf("r1" to 2), gekocht)
        compose.onNodeWithContentDescription("Als Favorit merken").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Favorit entfernen").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Auf die Einkaufsliste").performClick()
        compose.warteAufText("Hinzufügen")
        compose.onNodeWithText("Abbrechen").performClick()
        compose.onNodeWithContentDescription("Weitere Aktionen").performClick()
        compose.onNodeWithText("Neu niederschreiben").performClick()
        assertEquals(listOf("r1"), bearbeitet)
        compose.onNodeWithContentDescription("Zurück").performClick()
        assertEquals(1, zurueck)
    }

    @Test
    fun grimoireArchivUndZurueckholen() {
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("AUS DEM GRIMOIRE")
        compose.onNodeWithContentDescription("Weitere Aktionen").performClick()
        compose.onNodeWithText("Ins Archiv verbannen").performClick()
        compose.warteAufText("Dieses Rezept ruht im Archiv.")
        compose.onNodeWithContentDescription("Wiederherstellen").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Dieses Rezept ruht im Archiv.").fetchSemanticsNodes().isEmpty() }
    }
}
