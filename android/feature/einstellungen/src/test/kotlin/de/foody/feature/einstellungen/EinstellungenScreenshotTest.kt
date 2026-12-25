package de.foody.feature.einstellungen

import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.sanitas.SanitasLage
import de.foody.core.data.sanitas.SanitasStand
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.gesundheit.GesundheitStatus
import de.foody.core.testing.FoodyBildvergleich
import de.foody.domain.Wochenziel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals

/**
 * Referenzbilder der Einstellungsseite: nicht verbunden und verbunden (gesperrt) – hell/dunkel × Handy/Tablet –, dazu
 * die Rückfrage „Alle Daten löschen?“ als ganzer Bildschirm und die Abschnitte „Health Connect“ (aus, Erlaubnis fehlt),
 * „Tagesziel“ mit Sanitas und „Tagebuch als Tabelle“. Drei Zutaten im Katalog (Zeile „Zutatenkatalog 3“).
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EinstellungenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var u: EinstellungenTestUmgebung

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        u = EinstellungenTestUmgebung()
        u.ziel.setzen(2000)
        runBlocking {
            listOf("Reis", "Zwiebel", "Haferflocken").forEachIndexed { i, n ->
                u.db.zutatDao().upsert(ZutatEntity(id = "z$i", canonicalName = n, createdAt = 1, updatedAt = 1))
            }
        }
    }

    /** ViewModel mit fertigem Zustand: Die Katalog-Anzahl muss vor der Aufnahme da sein, sonst fehlt sie im Bild. */
    private fun vm(): EinstellungenViewModel = u.vm().also {
        // SolangeAppOffen startet über die Hauptschleife
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(3, it.zustand.value.zutaten)
    }

    @After
    fun tearDown() = u.schliessen()

    private val vergleich = FoodyBildvergleich

    private val keineDateien: @Composable ((android.net.Uri) -> Unit, (android.net.Uri) -> Unit) -> Dateiwahl = { _, _ ->
        remember { Dateiwahl({}, {}) }
    }

    @Test
    @Config(qualifiers = "w411dp-h1600dp")
    fun handy() = alle("handy")

    @Test
    @Config(qualifiers = "w1280dp-h1200dp")
    fun tablet() = alle("tablet")

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun loeschenRueckfrageHandy() {
        val vm = vm()
        compose.setContent {
            FoodyTheme(dunkel = false, unschaerfe = false) {
                FoodyHintergrund { EinstellungenRoute({}, {}, {}, vm = vm, dateiwahl = keineDateien) }
            }
        }
        compose.warteAufText("Alle Daten löschen")
        compose.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()
        compose.warteAufText("Alle Daten löschen?")
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/loeschen_hell_handy.png", roborazziOptions = vergleich)
    }

    /** Health Connect (ADR 0028): aus (hell) und eingeschaltet ohne Erlaubnis (dunkel), der Abschnitt allein. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun healthConnect() {
        val faelle = listOf(
            Triple("aus_hell", false, GesundheitStatus.Aus),
            Triple("erlaubnis_fehlt_dunkel", true, GesundheitStatus.ErlaubnisFehlt),
        )
        for ((name, dunkel, status) in faelle) {
            val z = EinstellungenZustand(gesundheit = status, gesundheitText = gesundheitStatusText(status, ZoneOffset.UTC))
            captureRoboImage("src/test/screenshots/health_connect_${name}_handy.png", roborazziOptions = vergleich) {
                FoodyTheme(dunkel = dunkel, unschaerfe = false) {
                    FoodyHintergrund {
                        Box(Modifier.padding(16.dp)) {
                            HealthConnectAbschnitt(z, {}, {}, { true }, {})
                        }
                    }
                }
            }
        }
    }

    /** Tagesziel aus Sanitas (Regel 61): ein Ziel von dort (hell und dunkel) und Sanitas 0.1.0 ohne Schnittstelle, der Abschnitt allein. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun tageszielAusSanitas() {
        val heute = LocalDate.of(2026, 12, 25)
        val gelesen = SanitasStand(true, SanitasLage.GELESEN, listOf(Wochenziel(LocalDate.of(2026, 12, 21), 2150)))
        val ohne = SanitasStand(true, SanitasLage.VERALTET)
        for ((name, dunkel, stand) in listOf(Triple("an_hell", false, gelesen), Triple("an_dunkel", true, gelesen), Triple("veraltet_hell", false, ohne))) {
            captureRoboImage("src/test/screenshots/tagesziel_sanitas_${name}_handy.png", roborazziOptions = vergleich) {
                FoodyTheme(dunkel = dunkel, unschaerfe = false) {
                    FoodyHintergrund {
                        Box(Modifier.padding(16.dp)) { TageszielAbschnitt("2000", false, sanitasAnzeige(stand, 2000, heute), {}, {}) {} }
                    }
                }
            }
        }
    }

    /** Tagebuch als Tabelle (Regel 59): das ganze Tagebuch (hell) und ein gewählter Zeitraum (dunkel), der Abschnitt allein. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun tabelle() {
        val ganz = TabelleZustand(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 23), 412)
        for ((name, dunkel, t) in listOf(
            Triple("alles_hell", false, ganz),
            Triple("zeitraum_dunkel", true, ganz.copy(von = LocalDate.of(2026, 12, 1), eintraege = 187, gewaehlt = true)),
        )) {
            captureRoboImage("src/test/screenshots/tabelle_${name}_handy.png", roborazziOptions = vergleich) {
                FoodyTheme(dunkel = dunkel, unschaerfe = false) {
                    FoodyHintergrund {
                        Box(Modifier.padding(16.dp)) { TabelleAbschnitt(EinstellungenZustand(tabelle = t), {}, {}, {}, {}) }
                    }
                }
            }
        }
    }

    private fun alle(geraet: String) {
        for (verbunden in listOf(false, true)) {
            if (verbunden) u.verbinden()
            for (dunkel in listOf(false, true)) {
                val vm = vm()
                val name = "${if (verbunden) "verbunden" else "getrennt"}_${if (dunkel) "dunkel" else "hell"}_$geraet"
                captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = vergleich) {
                    FoodyTheme(dunkel = dunkel, unschaerfe = false) {
                        FoodyHintergrund { EinstellungenRoute({}, {}, {}, vm = vm, dateiwahl = keineDateien) }
                    }
                }
            }
        }
    }
}
