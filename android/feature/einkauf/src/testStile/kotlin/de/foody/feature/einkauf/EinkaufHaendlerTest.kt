package de.foody.feature.einkauf

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Der Händler der Sage (ruhender Stil, ADR 0025): abhaken und wieder aufhaken, „Listen“ öffnet die Listen-Seite. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class EinkaufHaendlerTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: FoodyDatenbank
    private lateinit var u: EinkaufTestUmgebung
    private val geoeffnet = mutableListOf<String>()
    private var aktuelle = 0

    @Before
    fun setUp() {
        db = testDatenbank()
        u = EinkaufTestUmgebung(db)
        runBlocking { db.einkaufBestand() }
    }

    @After
    fun tearDown() {
        u.viewModels.schliessen()
        db.close()
    }

    private fun zeigen(listeId: String? = null, stil: FoodyStil = FoodyStil.MILCHGLAS): EinkaufViewModel {
        val vm = u.vm()
        compose.setContent {
            FoodyTheme(stil = stil) {
                val inhalt = @androidx.compose.runtime.Composable {
                    EinkaufRoute(listeId, onListe = { geoeffnet += it }, onAktuelle = { aktuelle++ }, vm = vm)
                }
                inhalt()
            }
        }
        return vm
    }

    /** Liste „26.10.–1.11.“ aus dem Curry am Mittwoch: Zwiebeln 200 g, Reis 300 g. */
    private fun planListe(): String = runBlocking {
        db.planen("s1", MITTWOCH, "c")
        u.repo.ausPlanAnlegen(MONTAG, MONTAG.plusDays(6), emptySet())!!
    }

    private fun artikel() = runBlocking { db.einkaufsartikelDao().alle() }

    // ---- Blätter ----

    private fun milchListe() = runBlocking {
        db.einkaufslisteDao().upsert(liste("l1", 1))
        db.einkaufsartikelDao().upsert(artikel("a1", "l1", "Milch"))
    }

    @Test
    fun haendlerHaktAbUndWiederAuf() {
        planListe()
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("DER HÄNDLER")
        compose.warteAufText("Was führt Euch her? Zwei Dinge fehlen Euch noch.")
        compose.onNodeWithContentDescription("Zwiebeln", substring = true).performScrollTo().performClick()
        compose.warteAufText("Was führt Euch her? Ein Ding fehlt Euch noch.")
        compose.onNodeWithContentDescription("Zwiebeln", substring = true).assert(hasStateDescription("gekauft"))
        compose.onNodeWithContentDescription("Zwiebeln", substring = true).performScrollTo().performClick()
        compose.warteAufText("Was führt Euch her? Zwei Dinge fehlen Euch noch.")
    }

    @Test
    fun haendlerListenOeffnetListen() {
        planListe()
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("DER HÄNDLER")
        compose.onNodeWithContentDescription("Einkaufslisten").performClick()
        compose.warteAufText("Listen des Händlers")
    }

    private fun hasStateDescription(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)
}
