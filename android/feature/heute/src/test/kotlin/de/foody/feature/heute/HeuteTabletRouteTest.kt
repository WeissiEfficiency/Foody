package de.foody.feature.heute

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.NichtGegessenSpeicher
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.sync.SyncLage
import de.foody.core.sync.SyncLageQuelle
import de.foody.core.testing.ViewModelHalter
import de.foody.feature.heute.tagebuch.TagebuchTagViewModel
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

/** Heute auf dem Tablet mit echten ViewModels: rechts ändern und löschen wie in „Alle Einträge“, neuer Tag um Mitternacht. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w1170dp-h731dp")
class HeuteTabletRouteTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val heute = LocalDate.of(2026, 10, 24)
    private val zeit = MutableStateFlow(LocalDateTime.of(heute, LocalTime.of(17, 30)))
    private val lage = MutableStateFlow(SyncLage(aktiv = false, laeuft = false, letzterFehler = null))
    private lateinit var db: FoodyDatenbank

    @Before
    fun setUp() {
        db = testDatenbank()
        runBlocking { db.tagebuchDao().upsert(tagebuchEintrag("e1", "Linsensuppe", heute, angelegt = LocalDateTime.of(heute, LocalTime.of(12, 40)))) }
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    private fun zeigen(wiederherstellen: StateRestorationTester? = null) {
        val kontext = RuntimeEnvironment.getApplication()
        val tagebuch = TagebuchRepository(db) { 1L }
        val vm = halter.behalten(
            HeuteViewModel(
                HeuteRepository(db, EmptyCoroutineContext), tagebuch, SyncLageQuelle { lage }, TageszielSpeicher(kontext), Zeitgeber { zeit },
                NichtGegessenSpeicher(kontext), testErkennung(),
            ),
        )
        val tagVm = halter.behalten(TagebuchTagViewModel(tagebuch, TageszielSpeicher(kontext), VorlagenRepository(db) { 1L }))
        val inhalt: @Composable () -> Unit = {
            FoodyTheme {
                HeuteRoute(
                    onKochen = { _, _ -> }, onRezept = {}, onEinkauf = {}, onAlleEintraege = {}, onEinstellungen = {}, onEintragen = {},
                    vm = vm, tagVm = tagVm,
                )
            }
        }
        if (wiederherstellen == null) compose.setContent(inhalt) else wiederherstellen.setContent(inhalt)
        compose.waitUntil(5_000) { rechtsGibt("Linsensuppe") }
    }

    private fun rechtsGibt(text: String) =
        compose.onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag(HEUTE_RECHTS)), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun loeschenRueckgaengig() {
        zeigen()
        compose.onNodeWithContentDescription("Linsensuppe löschen").performScrollTo().performClick()
        compose.warteAufText("Eintrag gelöscht")
        compose.waitUntil(5_000) { runBlocking { db.tagebuchDao().alle().isEmpty() } }
        compose.onNodeWithText("Rückgängig").performClick()
        compose.waitUntil(5_000) { rechtsGibt("Linsensuppe") }
        assertEquals(listOf("e1"), runBlocking { db.tagebuchDao().alle().map { it.id } })
    }

    @Test
    fun aendernOeffnetDialog() {
        zeigen()
        compose.onNodeWithText("Linsensuppe").performScrollTo().performClick()
        compose.warteAufText("Speichern")
    }

    /** Der Ändern-Dialog rechts übersteht einen Neuaufbau bei gleicher Breite. */
    @Test
    fun aendernUeberstehtNeuaufbau() {
        val wiederherstellen = StateRestorationTester(compose)
        zeigen(wiederherstellen)
        compose.onNodeWithText("Linsensuppe").performScrollTo().performClick()
        compose.warteAufText("Speichern")
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.warteAufText("Speichern")
    }

    @Test
    fun neuerTag() {
        val morgen = heute.plusDays(1)
        runBlocking { db.tagebuchDao().upsert(tagebuchEintrag("e2", "Apfel", morgen, angelegt = LocalDateTime.of(morgen, LocalTime.of(0, 0)))) }
        zeigen()
        zeit.value = LocalDateTime.of(morgen, LocalTime.of(0, 1))
        compose.waitUntil(5_000) { rechtsGibt("Apfel") && !rechtsGibt("Linsensuppe") }
    }
}
