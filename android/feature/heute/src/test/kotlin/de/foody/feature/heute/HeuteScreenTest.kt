package de.foody.feature.heute

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.NichtGegessenSpeicher
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.erkennung.ErkennungEinstellung
import de.foody.core.sync.SyncLage
import de.foody.core.sync.SyncLageQuelle
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.tagebuch.EintragenStart
import de.foody.feature.heute.tagebuch.SofortStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h891dp")
class HeuteScreenTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val heute = LocalDate.of(2026, 10, 24)
    private val zeit = MutableStateFlow(LocalDateTime.of(heute, LocalTime.of(17, 30)))
    private val lage = MutableStateFlow(SyncLage(aktiv = false, laeuft = false, letzterFehler = null))
    private lateinit var db: FoodyDatenbank

    private var gekocht: Pair<String, Int>? = null
    private var einstellungen = 0

    /** Was „Eintragen“ geöffnet hätte (in der App: die Seite Eintragen). */
    private val eintragen = mutableListOf<EintragenStart>()

    @Before
    fun setUp() {
        db = testDatenbank()
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    /** [erkennung]: ohne Modell (wie auf dem Tablet) fehlt „Foto“. */
    private fun viewModel(erkennung: ErkennungEinstellung = testErkennung()) = halter.behalten(
        HeuteViewModel(
            HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, SyncLageQuelle { lage },
            TageszielSpeicher(RuntimeEnvironment.getApplication()), Zeitgeber { zeit },
            NichtGegessenSpeicher(RuntimeEnvironment.getApplication()), erkennung,
        ),
    )

    private fun zeigen(erkennung: ErkennungEinstellung = testErkennung()) {
        val vm = viewModel(erkennung)
        compose.setContent {
            FoodyTheme {
                val inhalt = @androidx.compose.runtime.Composable {
                    HeuteRoute(
                        onKochen = { id, p -> gekocht = id to p }, onRezept = {}, onEinkauf = {}, onAlleEintraege = {},
                        onEinstellungen = { einstellungen++ }, onEintragen = { eintragen += it }, vm = vm,
                    )
                }
                inhalt()
            }
        }
        compose.warteAufText("Heute")
    }

    /** Uhrzeit des Eintragens an der Zeile; ein am Vortag angelegter Eintrag für heute zeigt keine. */
    @Test
    fun uhrzeitAmEintrag() {
        runBlocking {
            db.tagebuchDao().upsert(tagebuchEintrag("e1", "Linsensuppe", heute, angelegt = LocalDateTime.of(heute, LocalTime.of(12, 40))))
            db.tagebuchDao().upsert(tagebuchEintrag("e2", "Apfel", heute, angelegt = LocalDateTime.of(heute.minusDays(1), LocalTime.of(20, 0)), mahlzeit = "SNACK"))
        }
        zeigen()
        compose.warteAufText("Linsensuppe")
        // TalkBack: erst der Name, dann „um 12:40“
        compose.onNodeWithText("12:40", useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TraversalIndex, 1f))
            .assert(hasContentDescription("um 12:40"))
        compose.onNodeWithText("20:00").assertDoesNotExist()
    }

    /** V6: drei Knöpfe – Erfassen, gleich der Scanner, gleich die Kamera der Fotoerkennung. */
    @Test
    fun eintragenScannenFoto() {
        zeigen(testErkennung(modell = true))
        compose.warteAufText("Foto")
        compose.onNodeWithTag(HEUTE_EINTRAGEN).performScrollTo().performClick()
        compose.onNodeWithTag(HEUTE_SCANNEN).performScrollTo().performClick()
        compose.onNodeWithTag(HEUTE_FOTO).performScrollTo().performClick()
        assertEquals(listOf(null, SofortStart.SCANNEN, SofortStart.FOTO), eintragen.map { it.sofort })
        compose.onNodeWithTag(HEUTE_TABELLE).assertDoesNotExist()
    }

    /** V6: Ohne Fotoerkennung (Tablet ohne Modell) steht „Nährwerte“ (Nährwerttabelle) an der Stelle von „Foto“. */
    @Test
    fun ohneModellNaehrwerttabelle() {
        zeigen()
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Nährwerttabelle fotografieren")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Foto").assertDoesNotExist()
        compose.onNodeWithTag(HEUTE_FOTO).assertDoesNotExist()
        compose.onNodeWithTag(HEUTE_TABELLE).performScrollTo().performClick()
        assertEquals(listOf(SofortStart.TABELLE), eintragen.map { it.sofort })
    }

    @Test
    fun geplantZeigtKarteUndKochen() {
        runBlocking { db.bestand(); db.planen("p1", heute, "ABENDESSEN") }
        zeigen()
        compose.warteAufText("Reispfanne")
        compose.onNodeWithText("2 Portionen · 717 kcal je Portion · 30 Min.").assertExists()
        compose.onNodeWithText("Kochen").performScrollTo().performClick()
        assertEquals("r1" to 2, gekocht)
    }

    @Test
    fun nichtsGeplantZeigtInspiration() {
        runBlocking { db.bestand() }
        zeigen()
        compose.warteAufText("Ansehen")
        compose.onNodeWithText("Reispfanne").assertExists()
    }

    @Test
    fun geplantKeineInspiration() {
        // Frühstück ist um 17:30 vorbei: keine Karte, aber der Plan existiert – also auch keine Inspiration
        runBlocking { db.bestand(); db.planen("p1", heute, "FRUEHSTUECK") }
        zeigen()
        compose.warteAufText("FRÜHSTÜCK · GEPLANT")
        compose.onNodeWithText("Reispfanne").assertExists()
        compose.onNodeWithText("Ansehen").assertDoesNotExist()
        compose.onNodeWithText("Kochen").assertDoesNotExist()
    }

    @Test
    fun leererEinkaufOhneBereich() {
        runBlocking { db.bestand() }
        zeigen()
        compose.warteAufText("Reispfanne")
        compose.onNodeWithText("Einkauf").assertDoesNotExist()
    }

    @Test
    fun offenerEinkaufZeigtAnzahlUndKacheln() {
        runBlocking { db.bestand(); db.einkauf("Tomaten", "Paprika", "Zwiebeln") }
        zeigen()
        compose.warteAufText("3 offen")
        compose.onNodeWithText("Einkauf").assertExists()
        compose.onNodeWithText("Paprika").assertExists()
    }

    @Test
    fun leereDatenbankZeigtVerbinden() {
        zeigen()
        compose.warteAufText("Noch keine Rezepte")
        compose.onNodeWithText("Server verbinden").performScrollTo().performClick()
        assertEquals(1, einstellungen)
    }

    /** „Gegessen?“ fragt nach; der Knopf allein trägt noch nichts ein. */
    private fun gegessenFragen() {
        compose.warteAufText("Gegessen?")
        compose.onNodeWithText("Gegessen?").performScrollTo().performClick()
        compose.warteAufText("„Reispfanne“ als Mittagessen eintragen? Bei „Nein“ verschwindet der Vorschlag für heute.")
        assertEquals(0, runBlocking { db.tagebuchDao().alle().size })
    }

    @Test
    fun vorschlagGegessenJaTraegtEin() {
        runBlocking { db.bestand(); db.planen("p1", heute, "MITTAGESSEN") }
        zeigen()
        gegessenFragen()
        compose.onNodeWithText("Ja").performClick()
        compose.waitUntil(5_000) { runBlocking { db.tagebuchDao().alle().size == 1 } }
        compose.warteAufText("Noch kein Frühstück")
        compose.onAllNodesWithText("Gegessen?").assertCountEquals(0)
    }

    @Test
    fun vorschlagGegessenNeinBlendetAus() {
        runBlocking { db.bestand(); db.planen("p1", heute, "MITTAGESSEN") }
        zeigen()
        gegessenFragen()
        compose.onNodeWithText("Nein").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Gegessen?").fetchSemanticsNodes().isEmpty() }
        // Nichts eingetragen, die Mahlzeit steht wieder leer da
        compose.warteAufText("Noch kein Mittagessen")
        assertEquals(0, runBlocking { db.tagebuchDao().alle().size })
    }

    @Test
    fun vorschlagGegessenDanebenAendertNichts() {
        runBlocking { db.bestand(); db.planen("p1", heute, "MITTAGESSEN") }
        zeigen()
        gegessenFragen()
        Espresso.pressBack()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Gegessen?").fetchSemanticsNodes().size == 1 }
        assertEquals(0, runBlocking { db.tagebuchDao().alle().size })
    }

    /** „Eintragen“ in der Zeile „Noch kein Snack“ öffnet Eintragen für den Tag mit dieser Mahlzeit. */
    @Test
    fun eintragenAusZeile() {
        runBlocking { db.bestand() }
        zeigen()
        compose.warteAufText("Noch kein Snack")
        // Der Knopf „Eintragen“ in derselben Zeile, nicht einer der anderen (statt über seine Stelle in der Liste)
        val zeile = compose.onNodeWithText("Noch kein Snack").performScrollTo().fetchSemanticsNode().boundsInRoot
        val knoepfe = compose.onAllNodesWithText("Eintragen")
        val index = knoepfe.fetchSemanticsNodes().withIndex().single { it.value.boundsInRoot.center.y in zeile.top..zeile.bottom }.index
        knoepfe[index].performClick()
        compose.runOnIdle { assertEquals(listOf(EintragenStart(heute, Mahlzeit.SNACK)), eintragen) }
    }

    @Test
    fun syncFehlerImKopf() {
        lage.value = SyncLage(aktiv = true, laeuft = false, letzterFehler = "anmeldung_abgelaufen")
        zeigen()
        compose.warteAufText("Anmeldung abgelaufen")
    }

    @Test
    fun mitternachtWechseltDatum() {
        zeit.value = LocalDateTime.of(heute, LocalTime.of(23, 59))
        zeigen()
        compose.warteAufText("SAMSTAG, 24. OKTOBER")
        zeit.value = LocalDateTime.of(heute.plusDays(1), LocalTime.MIDNIGHT)
        compose.warteAufText("SONNTAG, 25. OKTOBER")
    }
}
