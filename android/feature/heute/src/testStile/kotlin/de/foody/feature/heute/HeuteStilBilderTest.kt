package de.foody.feature.heute

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.GEBAUTE_STILE
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.testing.FoodyBildvergleich
import de.foody.feature.heute.stil.TagebuchSage
import de.foody.feature.heute.stil.TagebuchStil
import de.foody.feature.heute.tagebuch.TagebuchTagInhalt
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Referenzbilder von Heute und Tagebuch in den ruhenden Stilen (ADR 0025), mit denselben Daten wie Milchglas. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class HeuteStilBilderTest {
    /** Animationen systemweit aus: sonst wartet die Aufnahme auf endlose Animationen (Sync-Symbol). */
    @Before
    fun animationenAus() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    /** „Heute“ in jedem Stil und jeder Variante (nur Handy), damit Farben, Formen und Muster sichtbar geprüft werden. */
    @Test
    @Config(qualifiers = "w411dp-h1600dp")
    fun stile() {
        for (stil in FoodyStil.entries.filter { it != FoodyStil.MILCHGLAS }) {
            for (variante in StilVariante.entries) {
                captureRoboImage("src/test/screenshots/stil_${stil.name.lowercase()}_${variante.name.lowercase()}.png", roborazziOptions = vergleich) {
                    FoodyTheme(stil = stil, variante = variante, unschaerfe = false) {
                        FoodyHintergrund { HeuteScreen(beispielZustand(), KEINE_AKTIONEN) }
                    }
                }
            }
        }
    }

    /**
     * Ohne Fotomodell (wie auf dem Tablet) fehlt „Foto“: Bayrisch behält einen runden Knopf „Scannen“, Edo zieht
     * „Scannen“ über die volle Breite. Beides auf dem Tablet, wo es ohne Modell die Regel ist.
     */
    @Test
    @Config(qualifiers = "w1280dp-h1200dp")
    fun ohneFotoTablet() {
        for (stil in listOf(FoodyStil.BAYRISCH, FoodyStil.EDO)) {
            captureRoboImage("src/test/screenshots/stil_${stil.name.lowercase()}_ohne_foto_tablet.png", roborazziOptions = vergleich) {
                FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund { HeuteScreen(beispielZustand().copy(fotoMoeglich = false), KEINE_AKTIONEN, tag = beispielHeuteTag()) }
                }
            }
        }
    }

    /** Heute auf dem Tablet quer in den Stilen: links die Szene, rechts der Tag. */
    @Test
    @Config(qualifiers = "w1170dp-h1000dp")
    fun stileTablet() {
        val stile = listOf(
            FoodyStil.EDO to StilVariante.IMMERSIV, FoodyStil.EDO to StilVariante.RUHIG,
            FoodyStil.ANIME to StilVariante.IMMERSIV, FoodyStil.SAGE to StilVariante.IMMERSIV,
            FoodyStil.BAYRISCH to StilVariante.IMMERSIV, FoodyStil.GRAUEN to StilVariante.IMMERSIV,
            FoodyStil.KREUZER to StilVariante.IMMERSIV, FoodyStil.KREUZER to StilVariante.RUHIG,
        )
        for ((stil, variante) in stile) {
            val ruhig = if (variante == StilVariante.RUHIG) "_ruhig" else ""
            captureRoboImage("src/test/screenshots/stil_${stil.name.lowercase()}${ruhig}_tablet.png", roborazziOptions = vergleich) {
                FoodyTheme(stil = stil, variante = variante, unschaerfe = false) {
                    FoodyHintergrund { HeuteScreen(beispielZustand(), KEINE_AKTIONEN, tag = beispielHeuteTag()) }
                }
            }
        }
    }

    private val vergleich = FoodyBildvergleich

    /** Alter Geschmack, Immersiv: die Chronik (Tagebuch) mit dem Beispieltag. */
    @Test
    @Config(qualifiers = "w411dp-h1100dp")
    fun sageChronik() {
        captureRoboImage("src/test/screenshots/sage_tagebuch_handy.png", roborazziOptions = vergleich) {
            FoodyTheme(stil = FoodyStil.SAGE, unschaerfe = false) {
                FoodyHintergrund { TagebuchSage(BEISPIEL_TAG, BEISPIEL_TAG, beispielTagZustand(), {}, {}, {}, {}, {}, onZurueck = {}) }
            }
        }
    }

    /** Die Stile R–V, Immersiv: das Tagebuch mit dem Beispieltag. */
    @Test
    @Config(qualifiers = "w411dp-h1100dp")
    fun stileTagebuch() {
        for (stil in listOf(FoodyStil.ANIME, FoodyStil.EDO, FoodyStil.BAYRISCH, FoodyStil.GRAUEN, FoodyStil.KREUZER)) {
            captureRoboImage("src/test/screenshots/stil_${stil.name.lowercase()}_tagebuch_handy.png", roborazziOptions = vergleich) {
                FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund { TagebuchStil(stil, BEISPIEL_TAG, BEISPIEL_TAG, beispielTagZustand(), {}, {}, {}, {}, {}, onZurueck = {}) }
                }
            }
        }
    }

    /** Necronomicon (Grauen, Immersiv) auf dem Tablet: Heute mit dem Auge in Tinte und das Logbuch. */
    @Test
    @Config(qualifiers = "w1280dp-h1200dp")
    fun grauenBuchTablet() {
        buch("stil_grauen_buch_heute_tablet") { HeuteScreen(beispielZustand(), KEINE_AKTIONEN, tag = beispielHeuteTag()) }
        buch("stil_grauen_buch_logbuch_tablet") {
            TagebuchStil(FoodyStil.GRAUEN, BEISPIEL_TAG, BEISPIEL_TAG, beispielTagZustand(), {}, {}, {}, {}, {}, onZurueck = {})
        }
    }

    private fun buch(name: String, inhalt: @Composable () -> Unit) {
        captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = vergleich) {
            FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.IMMERSIV, unschaerfe = false) { FoodyHintergrund { inhalt() } }
        }
    }
}
