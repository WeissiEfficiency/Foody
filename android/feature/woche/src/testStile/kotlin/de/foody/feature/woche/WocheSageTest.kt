package de.foody.feature.woche

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.RezeptZutatEntity
import de.foody.core.data.db.ZutatEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.domain.MeasureUnit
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
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Die Karte der Woche der Sage (ruhender Stil, ADR 0025): Blätter öffnen, hinzufügen, füllen, blättern. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class WocheSageTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: FoodyDatenbank
    private lateinit var u: WocheTestUmgebung
    private val gekocht = mutableListOf<Pair<String, Int>>()
    private val rezepte = mutableListOf<String>()

    @Before
    fun setUp() {
        prefs().edit().clear().commit()
        db = testDatenbank()
        u = WocheTestUmgebung(db)
        runBlocking { db.bestand() }
    }

    @After
    fun tearDown() {
        u.viewModels.schliessen()
        db.close()
    }

    private fun prefs() = RuntimeEnvironment.getApplication().getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE)

    private fun zeigen(stil: FoodyStil = FoodyStil.MILCHGLAS) {
        val vm = u.vm()
        compose.setContent {
            FoodyTheme(stil = stil) {
                val inhalt = @androidx.compose.runtime.Composable {
                    WocheRoute(onKochen = { r, p -> gekocht += r to p }, onRezept = { rezepte += it }, vm = vm)
                }
                inhalt()
            }
        }
    }

    private fun planen(tag: Long, slot: String) = runBlocking { db.planen("p$tag$slot", MONTAG.plusDays(tag), slot) }

    private fun blattOeffnen(tag: Long = 2) {
        planen(tag, "ABENDESSEN")
        zeigen()
        compose.warteAufText("Reispfanne")
        compose.onNodeWithText("Reispfanne").performClick()
        compose.warteAufText("Rezept ansehen")
    }

    private fun eintrag() = runBlocking { db.planEintragDao().alle().single() }

    @Test
    fun karteDerWocheOeffnetBlaetter() {
        planen(2, "ABENDESSEN")
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("KARTE DER WOCHE")
        compose.onNodeWithContentDescription("Mittwoch", substring = true).performClick()
        compose.warteAufText("Reispfanne")
        compose.onNodeWithText("Reispfanne").performScrollTo().performClick()
        compose.warteAufText("Rezept ansehen")
        compose.onNodeWithText("Rezept ansehen").performClick()
        assertEquals(listOf("r1"), rezepte)
    }

    @Test
    fun karteDerWocheHinzufuegenUndFuellen() {
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("KARTE DER WOCHE")
        // Die Sage plant wie im Entwurf auf einer eigenen Seite („Den Weg planen“) statt in Mahlzeitwahl und Blatt
        compose.onNodeWithText("+ MAHL HINZUFÜGEN").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Selbst wählen") and isSelectable()).fetchSemanticsNodes().isNotEmpty() }
        Espresso.pressBack()
        compose.onNodeWithText("LEERE TAGE FÜLLEN").performScrollTo().performClick()
        compose.warteAufText("Neu mischen")
    }

    @Test
    fun karteDerWocheBlaettert() {
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("KW 44 · 26.10.–1.11.")
        compose.onNodeWithContentDescription("Nächste Woche").performClick()
        compose.warteAufText("KW 45 · 2.11.–8.11.")
    }
}
