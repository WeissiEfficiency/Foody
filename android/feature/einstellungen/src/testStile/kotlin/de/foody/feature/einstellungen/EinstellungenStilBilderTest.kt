package de.foody.feature.einstellungen

import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.foody.core.data.db.ZutatEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.testing.FoodyBildvergleich
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/** Referenzbilder der Einstellungen in den ruhenden Stilen (ADR 0025), mit denselben Daten wie Milchglas. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EinstellungenStilBilderTest {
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

    /** Stile R–V, Immersiv, verbunden: Einstellungen wie in den Entwürfen (Rahmen, Zeilen, Schalter, Tagesziel mit − und +). */
    @Test
    @Config(qualifiers = "w411dp-h1600dp")
    fun stile() {
        u.verbinden()
        for (stil in listOf(FoodyStil.ANIME, FoodyStil.EDO, FoodyStil.BAYRISCH, FoodyStil.GRAUEN, FoodyStil.KREUZER)) {
            // Der gewählte Stil steht auch in der Wahl, mit seinen Farben
            u.darstellung.stilSetzen(stil.name)
            u.darstellung.stilVarianteSetzen("IMMERSIV")
            val vm = vm()
            captureRoboImage("src/test/screenshots/stil_${stil.name.lowercase()}_einstellungen_handy.png", roborazziOptions = vergleich) {
                FoodyTheme(stil = stil, unschaerfe = false) {
                    FoodyHintergrund { EinstellungenRoute({}, {}, {}, vm = vm, dateiwahl = keineDateien) }
                }
            }
        }
    }

    /** Alter Geschmack, Immersiv: „Das Lager“. */
    @Test
    @Config(qualifiers = "w411dp-h1600dp")
    fun sage() {
        val vm = vm()
        captureRoboImage("src/test/screenshots/sage_einstellungen_handy.png", roborazziOptions = vergleich) {
            FoodyTheme(stil = FoodyStil.SAGE, unschaerfe = false) {
                FoodyHintergrund { EinstellungenRoute({}, {}, {}, vm = vm, dateiwahl = keineDateien) }
            }
        }
    }
}
