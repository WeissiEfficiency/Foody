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
import de.foody.feature.heute.tagebuch.TagebuchTagInhalt
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Referenzbilder von „Heute“ und „Alle Einträge“ mit erfundenen Daten: hell/dunkel × Handy/Tablet. Robolectric rendert
 * keine Unschärfe und (unter Windows) keine Fotos – die Karten zeigen den Platzhalter.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class HeuteScreenshotTest {
    /** Animationen systemweit aus: sonst wartet die Aufnahme auf endlose Animationen (Sync-Symbol). */
    @Before
    fun animationenAus() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @Test
    @Config(qualifiers = "w411dp-h1600dp")
    fun handy() = alle("handy")

    // Das Tablet hat kein Modell für die Fotoerkennung: „Nährwerte“ (Nährwerttabelle) statt „Foto“
    @Test
    @Config(qualifiers = "w1280dp-h1200dp")
    fun tablet() = alle("tablet", beispielHeuteTag(), beispielZustand().copy(fotoMoeglich = false))

    /** Handy ohne Modell für die Fotoerkennung: „Nährwerte“ (Nährwerttabelle) statt „Foto“, die drei Knöpfe gleich hoch. */
    @Test
    @Config(qualifiers = "w411dp-h1600dp")
    fun handyOhneModell() = bild("heute_hell_handy_ohne_modell", false) {
        HeuteScreen(beispielZustand().copy(fotoMoeglich = false), KEINE_AKTIONEN)
    }

    /** „Heute“ in jedem gebauten Stil (Immersiv) auf einem schmalen Handy: Titel, Datum und Zahnrad passen in den Kopf. */
    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun stileSchmal() {
        for (stil in GEBAUTE_STILE) {
            captureRoboImage("src/test/screenshots/heute_360_${stil.name.lowercase()}.png", roborazziOptions = vergleich) {
                FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund { HeuteScreen(beispielZustand(), KEINE_AKTIONEN) }
                }
            }
        }
    }

    private val vergleich = FoodyBildvergleich

    private fun alle(geraet: String, tag: HeuteTag? = null, zustand: HeuteZustand = beispielZustand()) {
        for (dunkel in listOf(false, true)) {
            val modus = if (dunkel) "dunkel" else "hell"
            bild("heute_${modus}_$geraet", dunkel) { HeuteScreen(zustand, KEINE_AKTIONEN, tag = tag) }
            bild("tagebuch_${modus}_$geraet", dunkel) {
                TagebuchTagInhalt(BEISPIEL_TAG, beispielTagZustand(), {}, {}, {}, {}, {})
            }
        }
    }

    private fun bild(name: String, dunkel: Boolean, inhalt: @Composable () -> Unit) {
        captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = vergleich) {
            FoodyTheme(dunkel = dunkel, unschaerfe = false) { FoodyHintergrund { inhalt() } }
        }
    }
}
