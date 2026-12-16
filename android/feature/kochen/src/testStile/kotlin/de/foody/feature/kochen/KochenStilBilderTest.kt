package de.foody.feature.kochen

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import de.foody.core.data.db.FoodyDatenbank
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Referenzbilder des Kochmodus in den ruhenden Stilen (ADR 0025), mit demselben erfundenen Rezept wie Milchglas. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class KochenStilBilderTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: FoodyDatenbank
    private lateinit var u: KochTestUmgebung

    @Before
    fun setUp() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        KochTestUmgebung.leeren()
        db = testDatenbank()
        u = KochTestUmgebung(db)
        runBlocking { db.reistopf() }
    }

    @After
    fun tearDown() {
        u.viewModels.schliessen()
        db.close()
    }

    /** Alter Geschmack, Immersiv: „Lege bereit“ und ein Schritt mit Sanduhr. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun sage() {
        val bereit = u.vm().apply { starten("r1", null); abhaken(0) }
        bild("sage_bereitlegen_handy", FoodyStil.SAGE) { KochenRoute("r1", null, { _, _ -> }, {}, vm = bereit) }
        KochTestUmgebung.leeren()
        val schritt = u.vm().apply { starten("r1", null); abhaken(0); seiteWaehlen(2) }
        bild("sage_schritt_handy", FoodyStil.SAGE) { KochenRoute("r1", null, { _, _ -> }, {}, vm = schritt) }
        KochTestUmgebung.leeren()
    }

    /** Kreuzer, Immersiv: laufende Timer als Bögen (Entwurf `V-Kochen`), einer davon aus einem anderen Rezept. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun kreuzerTimerBoegen() {
        val schritt = u.vm().apply { starten("r1", null); abhaken(0); seiteWaehlen(2) }
        val a = u.timer.starten("r1", 2, "Reistopf", "20 Minuten", Duration.ofMinutes(20))
        val b = u.timer.starten("r2", 4, "Ofengemüse", "Ofen", Duration.ofMinutes(45))
        bild("stil_kreuzer_timer_handy", FoodyStil.KREUZER) { KochenRoute("r1", null, { _, _ -> }, {}, vm = schritt) }
        u.timer.entfernen(a)
        u.timer.entfernen(b)
        KochTestUmgebung.leeren()
    }

    /** Die Stile R–V, Immersiv: Bereitlegen und ein Schritt mit Timer. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun stileHandy() {
        for (stil in listOf(FoodyStil.ANIME, FoodyStil.EDO, FoodyStil.BAYRISCH, FoodyStil.GRAUEN, FoodyStil.KREUZER)) {
            val name = stil.name.lowercase()
            val bereit = u.vm().apply { starten("r1", null); abhaken(0) }
            bild("stil_${name}_bereitlegen_handy", stil) { KochenRoute("r1", null, { _, _ -> }, {}, vm = bereit) }
            KochTestUmgebung.leeren()
            val schritt = u.vm().apply { starten("r1", null); abhaken(0); seiteWaehlen(2) }
            bild("stil_${name}_schritt_handy", stil) { KochenRoute("r1", null, { _, _ -> }, {}, vm = schritt) }
            KochTestUmgebung.leeren()
        }
    }

    private fun bild(name: String, stil: FoodyStil, inhalt: @Composable () -> Unit) {
        captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = FoodyBildvergleich) {
            FoodyTheme(dunkel = false, stil = stil, unschaerfe = false) { FoodyHintergrund { inhalt() } }
        }
    }
}
