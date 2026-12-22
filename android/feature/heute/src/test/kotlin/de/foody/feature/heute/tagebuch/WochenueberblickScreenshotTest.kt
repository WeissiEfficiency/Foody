package de.foody.feature.heute.tagebuch

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.testing.FoodyBildvergleich
import de.foody.domain.Profil
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Referenzbilder des Wochenüberblicks (Regel 55) mit erfundenen Daten: vergleichbar, „mind.“, „zu wenig Daten“ und
 * „unbekannt“, hell/dunkel × Handy/Tablet; dazu ohne Profil. Das Fenster ist so hoch, dass die ganze Seite zu sehen ist.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class WochenueberblickScreenshotTest {
    @Test
    @Config(qualifiers = "w411dp-h2650dp")
    fun handy() = alle("handy")

    @Test
    @Config(qualifiers = "w1280dp-h1500dp")
    fun tablet() = alle("tablet")

    @Test
    @Config(qualifiers = "w411dp-h2650dp")
    fun ohneProfil() = bild("wochenueberblick_ohne_profil_hell_handy", false, beispielWoche(Profil()))

    private fun alle(geraet: String) {
        for (dunkel in listOf(false, true)) bild("wochenueberblick_${if (dunkel) "dunkel" else "hell"}_$geraet", dunkel, beispielWoche())
    }

    private fun bild(name: String, dunkel: Boolean, z: WochenueberblickZustand) {
        captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = FoodyBildvergleich) {
            FoodyTheme(dunkel = dunkel, unschaerfe = false) { FoodyHintergrund { WochenueberblickInhalt(z, WochenueberblickAktionen()) } }
        }
    }
}
