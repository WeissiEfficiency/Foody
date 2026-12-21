package de.foody.feature.heute.tagebuch

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.bestand
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import de.foody.feature.heute.tagebuchEintrag
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.warteAufText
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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Das Tagebuch in den ruhenden Stilen (ADR 0025): Uhrzeiten in den Szenen, die Chronik der Sage. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h891dp")
class TagebuchTagStileTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val heute = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private lateinit var tagebuch: TagebuchRepository
    private var aktuell = heute

    /** Was „Eintragen“ geöffnet hätte (in der App: die Seite Eintragen). */
    private val eintragen = mutableListOf<EintragenStart>()

    @Before
    fun setUp() {
        db = testDatenbank()
        tagebuch = TagebuchRepository(db) { 1L }
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    private fun zeigen(stil: FoodyStil = FoodyStil.MILCHGLAS) {
        val kontext = RuntimeEnvironment.getApplication()
        val vm = halter.behalten(TagebuchTagViewModel(tagebuch, TageszielSpeicher(kontext), VorlagenRepository(db) { 1L }))
        compose.setContent {
            FoodyTheme(stil = stil) {
                var datum by remember { mutableStateOf(heute) }
                val inhalt = @androidx.compose.runtime.Composable {
                    TagebuchTagRoute(datum, onDatum = { datum = it; aktuell = it }, onEintragen = { eintragen += it }, vm = vm)
                }
                inhalt()
            }
        }
    }

    /** Je Eintrag die Uhrzeit des Eintragens; nachgetragen (am Folgetag angelegt) ohne Uhrzeit. */
    private fun uhrzeiten(stil: FoodyStil) {
        runBlocking {
            db.tagebuchDao().upsert(tagebuchEintrag("e1", "Linsensuppe", heute, angelegt = LocalDateTime.of(heute, LocalTime.of(12, 40))))
            db.tagebuchDao().upsert(tagebuchEintrag("e2", "Apfel", heute, angelegt = LocalDateTime.of(heute.plusDays(1), LocalTime.of(9, 15)), mahlzeit = "SNACK"))
        }
        zeigen(stil)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("12:40", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodes(hasText("9:15", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun uhrzeitSage() = uhrzeiten(FoodyStil.SAGE)

    @Test fun uhrzeitEdo() = uhrzeiten(FoodyStil.EDO)

    @Test fun uhrzeitKreuzer() = uhrzeiten(FoodyStil.KREUZER)

    // Ohne Breitenangabe: Unter Robolectric läuft ein Textfeld in einem Dialog mit `w…dp`-Qualifier endlos (Testumgebung,
    // nicht die App – Prüfung auf dem Emulator in der Sichtprüfung)

    // Ohne Breitenangabe wie bei eintragAendernSkaliert (Textfeld im Dialog)

    @Test
    fun chronikBerichtigenUndTilgen() {
        runBlocking { tagebuch.frei(heute, Mahlzeit.SNACK, "Apfel", 500, null, null, null) }
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("CHRONIK")
        compose.warteAufText("ZWISCHENMAHL")
        compose.onNodeWithText("Apfel").performClick()
        compose.warteAufText("EINTRAG BERICHTIGEN")
        compose.onNodeWithContentDescription("Apfel löschen").performClick()
        compose.warteAufText("Eintrag gelöscht")
        compose.onNodeWithText("Apfel").assertDoesNotExist()
    }

    @Test
    fun chronikBlaetternUndEintragen() {
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("SAMSTAG, 24. OKT.")
        compose.onNodeWithContentDescription("Vorheriger Tag").performClick()
        compose.warteAufText("FREITAG, 23. OKT.")
        assertEquals(heute.minusDays(1), aktuell)
        compose.onAllNodesWithContentDescription("Noch nichts eingetragen", substring = true)[0].performClick()
        // Die Seite Eintragen für den gezeigten Tag, mit der Mahlzeit der Zeile
        compose.runOnIdle { assertEquals(listOf(EintragenStart(heute.minusDays(1), Mahlzeit.FRUEHSTUECK)), eintragen) }
    }

    /** „+“ der Chronik öffnet Eintragen ohne Mahlzeit (nach Uhrzeit). */
    @Test
    fun chronikPlusOeffnetEintragen() {
        zeigen(stil = FoodyStil.SAGE)
        compose.warteAufText("CHRONIK")
        compose.onNodeWithContentDescription("Eintragen").performClick()
        compose.runOnIdle { assertEquals(listOf(EintragenStart(heute, null)), eintragen) }
    }

    // Ohne Breitenangabe wie bei eintragAendernSkaliert (Textfeld im Dialog)
}
