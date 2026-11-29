package de.foody.feature.heute.stil

import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.testing.FoodyBildvergleich
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.HeuteAktionen
import de.foody.feature.heute.HeuteScreen
import de.foody.feature.heute.beispielZustand
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.test.assertEquals

/** „Heute“ im Kosmischen Grauen (Immersiv): „Das Auge“ statt normaler Ansicht, mit denselben Aktionen. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h1600dp")
class HeuteGrauenTest {
    @get:Rule
    val compose = createComposeRule()

    private val ausgeloest = mutableListOf<String>()
    private val aktionen = HeuteAktionen(
        onKochen = { id, p -> ausgeloest += "kochen $id $p" },
        onRezept = { ausgeloest += "rezept $it" },
        onEinkauf = { ausgeloest += "einkauf $it" },
        onAlleEintraege = { ausgeloest += "alle" },
        onEinstellungen = { ausgeloest += "einstellungen" },
        onEintragen = { ausgeloest += "eintragen ${it?.name}" },
        onSofort = { ausgeloest += "sofort $it" },
        onGegessen = { ausgeloest += "gegessen $it" },
        onNichtGegessen = { ausgeloest += "nicht ${it.planEintragId}" },
    )

    /** Animationen aus: Schweben und Blinzeln ruhen, der Test wartet nicht auf sie. */
    @Before
    fun animationenAus() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private fun zeigen(variante: StilVariante = StilVariante.IMMERSIV) {
        compose.setContent {
            FoodyTheme(stil = FoodyStil.GRAUEN, variante = variante, unschaerfe = false) {
                HeuteScreen(beispielZustand(), aktionen)
            }
        }
    }

    /** Im Necronomicon (Immersiv) heißt die Seite wie im Entwurf „Heute“ mit „Liber I · Vom Tage“; das Auge bleibt. */
    @Test
    fun necronomiconHeisstHeuteMitDemAuge() {
        zeigen()
        compose.onNodeWithText("Heute").assertExists()
        compose.onNodeWithText("Liber I · Vom Tage").assertExists()
        compose.onNodeWithText("Das Auge").assertDoesNotExist()
        compose.onNodeWithText("Das Ritual des Abends").assertExists()
        // Das Auge liest TalkBack als nüchternen Satz
        compose.onNodeWithContentDescription("860 von 2.000 kcal: Eiweiß 42 g, Kohlenhydrate 96 g, Fett 31 g").assertExists()
        compose.onNodeWithContentDescription("Heute").assertExists()
    }

    /** Das Auge öffnet das Energietagebuch; ohne Ziel führt „Tagesziel festlegen“ in die Einstellungen. */
    @Test
    fun augeUndZiel() {
        var ziel by mutableStateOf<Int?>(2000)
        compose.setContent {
            FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                val z = beispielZustand()
                HeuteScreen(z.copy(tagebuch = z.tagebuch.copy(ziel = ziel)), aktionen)
            }
        }
        compose.onNodeWithContentDescription("860 von 2.000 kcal", substring = true).performClick()
        compose.onNodeWithContentDescription("Tagesziel festlegen").assertDoesNotExist()
        ziel = null
        compose.onNodeWithContentDescription("Tagesziel festlegen").performScrollTo().performClick()
        assertEquals(listOf("alle", "einstellungen"), ausgeloest)
    }

    /**
     * Übergang: Mit Animationen reißt das Auge auf und stürzt heran; erst danach öffnet das Tagebuch, ein zweiter Tipp
     * währenddessen zählt nicht. Das Bild zeigt die Mitte des Blicks.
     */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun augeStuerztHeranUndOeffnetDanach() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        compose.setContent {
            FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                FoodyHintergrund { HeuteScreen(beispielZustand(), aktionen) }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val auge = compose.onNodeWithContentDescription("860 von 2.000 kcal", substring = true)
        auge.performClick()
        compose.mainClock.advanceTimeBy(BLICK_MS / 2L)
        auge.performClick()
        assertEquals(emptyList(), ausgeloest)
        captureScreenRoboImage("src/test/screenshots/stil_grauen_blick_mitte.png", roborazziOptions = ZWISCHENBILD)
        compose.mainClock.advanceTimeBy(BLICK_MS * 3L / 10L)
        captureScreenRoboImage("src/test/screenshots/stil_grauen_blick_spaet.png", roborazziOptions = ZWISCHENBILD)
        compose.mainClock.advanceTimeBy(BLICK_MS.toLong())
        assertEquals(listOf("alle"), ausgeloest)
    }

    @Test
    fun ominoesZeigtDasAuge() {
        // Ruhig ist beim Grauen „Ominös“ (ADR 0022): die volle Szene mit dem Auge, nicht mehr das schlichte Pergament
        zeigen(StilVariante.RUHIG)
        compose.onNodeWithText("Das Auge").assertExists()
        compose.onNodeWithText("Tagebuch ›").assertDoesNotExist()
    }

    @Test
    fun ritualKochtUndTitelOeffnetRezept() {
        zeigen()
        compose.onNodeWithText("Das Ritual beginnen").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Ofengemüse mit Feta und Kräuterquark, Rezept öffnen").performScrollTo().performClick()
        assertEquals(listOf("kochen r1 2", "rezept r1"), ausgeloest)
    }

    @Test
    fun protokollNotierenUndAlleEintraege() {
        zeigen()
        compose.onNodeWithText("Die Zwischenmahlzeit fehlt noch …").performScrollTo()
        compose.onNodeWithContentDescription("Snack eintragen").performClick()
        compose.onNodeWithContentDescription("Tagebuch, alle Einträge").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Einkauf, 9 offen").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Einstellungen").performClick()
        assertEquals(listOf("eintragen ${Mahlzeit.SNACK.name}", "alle", "einkauf l1", "einstellungen"), ausgeloest)
    }

    @Test
    fun eintragLiestMahlzeitUndKcal() {
        zeigen()
        compose.onNodeWithContentDescription("Frühstück: Haferflocken mit Apfel, um 7:30, 380 kcal").assertExists()
    }

    @Test
    fun vorgesehenFragtGegessen() {
        zeigen()
        compose.onNodeWithContentDescription("Abendessen Ofengemüse mit Feta und Kräuterquark: gegessen?").performScrollTo().performClick()
        compose.onNodeWithText("Ja").performClick()
        assertEquals(listOf("gegessen p1"), ausgeloest)
    }

    @Test
    fun texte() {
        assertEquals("Sa · 24. Oktober", grauenDatum(LocalDate.of(2026, 10, 24)))
        assertEquals("Es hat 860 von 2.000 kcal gesehen.", augenSatz(860, 2000))
        assertEquals("Es hat 860 kcal gesehen.", augenSatz(860, null))
        assertEquals("Es hat ≥ 860 von 2.000 kcal gesehen.", augenSatz(860, 2000, vollstaendig = false))
        assertEquals("Es hat ≥ 860 kcal gesehen.", augenSatz(860, null, vollstaendig = false))
        assertEquals("Es hat 2.300 von 2.000 kcal gesehen. Mehr, als es wollte.", augenSatz(2300, 2000))
        assertEquals("Das Ritual des Abends", ritualName("ABENDESSEN", morgen = false))
        assertEquals("Das Ritual des Morgens · morgen", ritualName("FRUEHSTUECK", morgen = true))
        assertEquals("Brunch", ritualName("Brunch", morgen = false))
        assertEquals("Die Zwischenmahlzeit fehlt noch …", Mahlzeit.SNACK.fehltNoch())
    }
}

/**
 * Zwischenbilder des heranstürzenden Auges: Der Zoom steigt dort steil (kubisch). Schon eine winzige Verschiebung des
 * Startbilds rückt den Rand der Pupille um ein paar Pixel – in der CI einmal rot, beim nächsten Lauf grün (gemessen
 * 2026-11-28 auf dem Linux-Runner: 0,53 %, zwei schmale Sicheln am Pupillenrand). 1 % statt 0,1 % fangen das ab; ein
 * Bild ohne Auge oder in falscher Farbe weicht weit mehr ab.
 */
@OptIn(ExperimentalRoborazziApi::class)
private val ZWISCHENBILD = FoodyBildvergleich.copy(
    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
)
