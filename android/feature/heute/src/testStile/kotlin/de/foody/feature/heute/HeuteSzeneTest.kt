package de.foody.feature.heute

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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

/** Heute als Szene eines ruhenden Stils (ADR 0025): Foto und Scannen starten sofort. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h891dp")
class HeuteSzeneTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val heute = LocalDate.of(2026, 10, 24)
    private val zeit = MutableStateFlow(LocalDateTime.of(heute, LocalTime.of(17, 30)))
    private val lage = MutableStateFlow(SyncLage(aktiv = false, laeuft = false, letzterFehler = null))
    private lateinit var db: FoodyDatenbank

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

    /**
     * In einer Szene (Edo) öffnen „Scannen“ und „Foto“ Eintragen für den Tag gleich mit Scanner bzw. Kamera. „Foto“
     * folgt dem Schalter „Fotoerkennung“ (und dem Modell auf dem Gerät).
     */
    @Test
    fun sofortAusSzene() {
        val erkennung = testErkennung(modell = true)
        val vm = viewModel(erkennung)
        compose.setContent {
            FoodyTheme(stil = FoodyStil.EDO) {
                HeuteRoute({ _, _ -> }, {}, {}, {}, {}, onEintragen = { eintragen += it }, vm = vm)
            }
        }
        compose.warteAufText("Foto")
        compose.onNodeWithText("Scannen").performScrollTo().performClick()
        compose.onNodeWithText("Foto").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf(EintragenStart(heute, null, SofortStart.SCANNEN), EintragenStart(heute, null, SofortStart.FOTO)), eintragen)
        }
        compose.runOnIdle { erkennung.setzen(false) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Foto").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Scannen").assertExists()
    }
}
