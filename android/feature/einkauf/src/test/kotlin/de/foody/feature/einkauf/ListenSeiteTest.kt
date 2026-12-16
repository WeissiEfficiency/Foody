package de.foody.feature.einkauf

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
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

/**
 * Listen in den Stilen Q–V wie in den Entwürfen: eine eigene Seite „Einkaufslisten“ mit den Reitern „Neue Liste ·
 * Abgleich · Frühere“ statt drei Blättern, im Kopf „Diese Liste löschen“; Milchglas behält die Blätter.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class ListenSeiteTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: FoodyDatenbank
    private lateinit var u: EinkaufTestUmgebung
    private val geoeffnet = mutableListOf<String>()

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

    private fun zeigen(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV): EinkaufViewModel {
        val vm = u.vm()
        compose.setContent {
            FoodyTheme(stil = stil, variante = variante, unschaerfe = false) { EinkaufRoute(null, onListe = { geoeffnet += it }, onAktuelle = {}, vm = vm) }
        }
        return vm
    }

    /** Liste „26.10.–1.11.“ aus dem Curry am Mittwoch (mit Zeitraum, also abgleichbar). */
    private fun planListe(): String = runBlocking {
        db.planen("s1", MITTWOCH, "c")
        u.repo.ausPlanAnlegen(MONTAG, MONTAG.plusDays(6), emptySet())!!
    }

    private fun seiteDa() = compose.onAllNodes(hasContentDescription("Einkaufslisten") and isHeading()).fetchSemanticsNodes().isNotEmpty()

    /** Szenen (Q–V) haben den Knopf „Listen“, Milchglas das Menü ⋮ mit „Frühere Listen“. */
    private fun listenOeffnen() {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription("Einkaufslisten") or hasContentDescription("Weitere Aktionen")).fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodes(hasContentDescription("Einkaufslisten")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onAllNodes(hasContentDescription("Einkaufslisten")).onFirst().performClick()
        } else {
            compose.onNodeWithContentDescription("Weitere Aktionen").performClick()
            compose.onNodeWithText("Frühere Listen").performClick()
        }
    }

    /** Milchglas hat keinen Entwurf: „Frühere Listen“ bleibt ein Blatt, keine Seite. */
    @Test
    fun milchglasBlatt() {
        planListe()
        zeigen(FoodyStil.MILCHGLAS)
        listenOeffnen()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Frühere Listen")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(!seiteDa())
    }
}
