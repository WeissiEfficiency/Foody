package de.foody.feature.einstellungen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.gesundheit.ERLAUBNIS_ERNAEHRUNG
import de.foody.core.gesundheit.GesundheitStatus
import de.foody.core.gesundheit.LoeschErgebnis
import de.foody.core.testing.nachProzessende
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals

/**
 * Abschnitt „Health Connect“ (ADR 0028): Zustände und Klicks. Der Dialog der Erlaubnis selbst gehört Health Connect;
 * hier liefert [erteilt] sein Ergebnis.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class HealthConnectAbschnittTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var u: EinstellungenTestUmgebung

    /** Was der Erlaubnis-Dialog „zurückgibt“; gezählt wird, wie oft er geöffnet wurde. */
    private var erteilt = emptySet<String>()
    private var angefragt = 0
    private var rechteGeoeffnet = 0
    private var rechteOeffnenGeht = true

    private val erlaubnis: @Composable ((Set<String>) -> Unit) -> () -> Unit = { ergebnis ->
        remember { { angefragt++; ergebnis(erteilt) } }
    }
    private val rechte: @Composable () -> () -> Boolean = { remember { { rechteGeoeffnet++; rechteOeffnenGeht } } }

    @Before
    fun setUp() {
        u = EinstellungenTestUmgebung()
    }

    @After
    fun tearDown() = u.schliessen()

    private fun zeigen(): EinstellungenViewModel {
        val vm = u.vm()
        compose.setContent {
            FoodyTheme {
                EinstellungenRoute({}, {}, {}, vm = vm, gesundheitErlaubnis = erlaubnis, gesundheitRechte = rechte)
            }
        }
        compose.warteAufText(HealthConnect.SCHALTER)
        return vm
    }

    private fun schalter() = compose.onNodeWithText(HealthConnect.SCHALTER).performScrollTo()

    @Test
    fun ausAlsStandardMitHinweisUndErklaerung() {
        zeigen()
        schalter().assertIsOff()
        compose.onNodeWithText(HealthConnect.NUR_EIN_GERAET, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Aus").performScrollTo()
        compose.onNodeWithText("Foody liest nichts aus Health Connect.").performScrollTo()
        compose.onNodeWithText(HealthConnect.OHNE_ERLAUBNIS).assertDoesNotExist()
        // Beim Öffnen der Seite wird die Erlaubnis geprüft
        compose.waitUntil(5_000) { "prüfen" in u.gesundheit.aufrufe }
    }

    @Test
    fun einschaltenMitErlaubnis() {
        erteilt = setOf(ERLAUBNIS_ERNAEHRUNG)
        zeigen()
        schalter().performClick()
        compose.waitUntil(5_000) { "einschalten" in u.gesundheit.aufrufe }
        assertEquals(1, angefragt)
        schalter().assertIsOn()
        compose.warteAufText("An, noch nichts geschrieben")
    }

    @Test
    fun abgelehntBleibtAusMitWegZuHealthConnect() {
        zeigen()
        schalter().performClick()
        compose.warteAufText(HealthConnect.OHNE_ERLAUBNIS)
        schalter().assertIsOff()
        assertEquals(false, "einschalten" in u.gesundheit.aufrufe)
        compose.onNodeWithText(HealthConnect.ERLAUBNIS_OEFFNEN).performScrollTo().performClick()
        assertEquals(1, rechteGeoeffnet)
        compose.onNodeWithText(HealthConnect.NICHT_ZU_OEFFNEN).assertDoesNotExist()
    }

    @Test
    fun healthConnectLaesstSichNichtOeffnen() {
        rechteOeffnenGeht = false
        u.gesundheit.status.value = GesundheitStatus.ErlaubnisFehlt
        zeigen()
        compose.onNodeWithText(HealthConnect.ERLAUBNIS_OEFFNEN).performScrollTo().performClick()
        compose.onNodeWithText(HealthConnect.NICHT_ZU_OEFFNEN).performScrollTo()
    }

    @Test
    fun hinweisNachAblehnungUeberstehtProzessende() {
        val saved = SavedStateHandle()
        u.vm(saved = saved).gesundheitErlaubnis(emptySet())
        val neu = u.vm(saved = saved.nachProzessende())
        compose.setContent {
            FoodyTheme { EinstellungenRoute({}, {}, {}, vm = neu, gesundheitErlaubnis = erlaubnis, gesundheitRechte = rechte) }
        }
        compose.warteAufText(HealthConnect.OHNE_ERLAUBNIS)
        assertEquals(true, neu.zustand.value.gesundheitAbgelehnt)
    }

    @Test
    fun spaeterEntzogenZeigtErlaubnisFehlt() {
        u.gesundheit.status.value = GesundheitStatus.ErlaubnisFehlt
        zeigen()
        schalter().assertIsOn()
        compose.onNodeWithText("Erlaubnis fehlt").performScrollTo()
        compose.onNodeWithText(HealthConnect.OHNE_ERLAUBNIS).performScrollTo()
        compose.onNodeWithText(HealthConnect.ERLAUBNIS_OEFFNEN).performScrollTo()
    }

    @Test
    fun ausschaltenLoeschtNichts() {
        u.gesundheit.status.value = GesundheitStatus.Bereit(LocalDateTime.of(2026, 10, 28, 9, 5).toInstant(ZoneOffset.UTC).toEpochMilli())
        zeigen()
        compose.onNodeWithText("Zuletzt geschrieben am 28.10.2026 um 09:05").performScrollTo()
        schalter().performClick()
        compose.waitUntil(5_000) { "ausschalten" in u.gesundheit.aufrufe }
        schalter().assertIsOff()
        assertEquals(false, "löschen" in u.gesundheit.aufrufe)
        assertEquals(0, angefragt)
    }

    @Test
    fun fehlerInDerStatuszeile() {
        u.gesundheit.status.value = GesundheitStatus.Fehler("Health Connect war nicht erreichbar")
        zeigen()
        compose.onNodeWithText("Fehler: Health Connect war nicht erreichbar. Foody versucht es wieder.").performScrollTo()
    }

    @Test
    fun loeschenMitRueckfrage() {
        zeigen()
        compose.onNodeWithText(HealthConnect.LOESCHEN).performScrollTo().performClick()
        compose.warteAufText("Foody-Daten löschen?")
        compose.onNodeWithText("Abbrechen").performClick()
        assertEquals(false, "löschen" in u.gesundheit.aufrufe)
        compose.onNodeWithText(HealthConnect.LOESCHEN).performScrollTo().performClick()
        compose.onNodeWithText("Löschen").performClick()
        compose.warteAufText("Foody-Daten in Health Connect gelöscht")
    }

    @Test
    fun loeschenOhneErlaubnisMeldetEs() {
        u.gesundheit.loeschErgebnis = LoeschErgebnis.OHNE_ERLAUBNIS
        zeigen()
        compose.onNodeWithText(HealthConnect.LOESCHEN).performScrollTo().performClick()
        compose.onNodeWithText("Löschen").performClick()
        compose.warteAufText("Ohne Erlaubnis kann Foody in Health Connect nichts löschen")
    }

    @Test
    fun nichtVerfuegbarNurHinweis() {
        u.gesundheit.status.value = GesundheitStatus.NichtVerfuegbar(an = false)
        val vm = u.vm()
        compose.setContent {
            FoodyTheme { EinstellungenRoute({}, {}, {}, vm = vm, gesundheitErlaubnis = erlaubnis, gesundheitRechte = rechte) }
        }
        compose.warteAufText(HealthConnect.NICHT_VERFUEGBAR)
        compose.onNodeWithText(HealthConnect.SCHALTER).assertDoesNotExist()
        compose.onNodeWithText(HealthConnect.LOESCHEN).assertDoesNotExist()
    }

    @Test
    fun nichtVerfuegbarAberEingeschaltetLaesstSichAusschalten() {
        u.gesundheit.status.value = GesundheitStatus.NichtVerfuegbar(an = true)
        val vm = u.vm()
        compose.setContent {
            FoodyTheme { EinstellungenRoute({}, {}, {}, vm = vm, gesundheitErlaubnis = erlaubnis, gesundheitRechte = rechte) }
        }
        compose.warteAufText(HealthConnect.NICHT_VERFUEGBAR)
        schalter().assertIsOn().performClick()
        compose.waitUntil(5_000) { "ausschalten" in u.gesundheit.aufrufe }
        compose.onNodeWithText(HealthConnect.SCHALTER).assertDoesNotExist()
        assertEquals(0, angefragt)
    }

    @Test
    fun datenschutzSeite() {
        compose.setContent { FoodyTheme { HealthConnectDatenschutzRoute(onZurueck = {}) } }
        compose.onNodeWithText("Foody schreibt nur Ernährung nach Health Connect und liest dort nichts.").assertExists()
    }
}
