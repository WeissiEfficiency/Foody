package de.foody.feature.heute

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.testing.FoodyBildvergleich
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Summe
import de.foody.domain.TagebuchArt
import de.foody.feature.heute.stil.TagebuchSage
import de.foody.feature.heute.stil.TagebuchStil
import de.foody.feature.heute.tagebuch.TagAbschnitt
import de.foody.feature.heute.tagebuch.TagZustand
import de.foody.feature.heute.tagebuch.TagebuchTagInhalt
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.time.LocalTime
import java.time.ZoneId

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

    @Test
    @Config(qualifiers = "w1280dp-h1200dp")
    fun tablet() = alle("tablet")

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

    /** „Heute“ in jedem Stil (Immersiv) auf einem schmalen Handy: Titel, Datum und Zahnrad passen in den Kopf. */
    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun stileSchmal() {
        for (stil in FoodyStil.entries) {
            captureRoboImage("src/test/screenshots/heute_360_${stil.name.lowercase()}.png", roborazziOptions = vergleich) {
                FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund { HeuteScreen(beispielZustand(), KEINE_AKTIONEN) }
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
                    FoodyHintergrund { HeuteScreen(beispielZustand().copy(fotoMoeglich = false), KEINE_AKTIONEN) }
                }
            }
        }
    }

    private val vergleich = FoodyBildvergleich

    private fun alle(geraet: String) {
        for (dunkel in listOf(false, true)) {
            val modus = if (dunkel) "dunkel" else "hell"
            bild("heute_${modus}_$geraet", dunkel) { HeuteScreen(beispielZustand(), KEINE_AKTIONEN) }
            bild("tagebuch_${modus}_$geraet", dunkel) {
                TagebuchTagInhalt(BEISPIEL_TAG, beispielTag(), {}, {}, {}, {}, {})
            }
        }
    }

    /** Düstere Sage, Immersiv: die Chronik (Tagebuch) mit dem Beispieltag. */
    @Test
    @Config(qualifiers = "w411dp-h1100dp")
    fun sageChronik() {
        captureRoboImage("src/test/screenshots/sage_tagebuch_handy.png", roborazziOptions = vergleich) {
            FoodyTheme(stil = FoodyStil.SAGE, unschaerfe = false) {
                FoodyHintergrund { TagebuchSage(BEISPIEL_TAG, BEISPIEL_TAG, beispielTag(), {}, {}, {}, {}, {}, onZurueck = {}) }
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
                    FoodyHintergrund { TagebuchStil(stil, BEISPIEL_TAG, BEISPIEL_TAG, beispielTag(), {}, {}, {}, {}, {}, onZurueck = {}) }
                }
            }
        }
    }

    /** Necronomicon (Grauen, Immersiv) auf dem Tablet: Heute mit dem Auge in Tinte und das Logbuch. */
    @Test
    @Config(qualifiers = "w1280dp-h1200dp")
    fun grauenBuchTablet() {
        buch("stil_grauen_buch_heute_tablet") { HeuteScreen(beispielZustand(), KEINE_AKTIONEN) }
        buch("stil_grauen_buch_logbuch_tablet") {
            TagebuchStil(FoodyStil.GRAUEN, BEISPIEL_TAG, BEISPIEL_TAG, beispielTag(), {}, {}, {}, {}, {}, onZurueck = {})
        }
    }

    /** Necronomicon mit 130 % Schrift auf dem Handy: Fraktur-Titel und Datum passen in den Kopf. */
    @Test
    @Config(qualifiers = "w360dp-h1200dp")
    fun grauenBuch130() {
        buch("stil_grauen_buch_heute_130") { MitSchrift(1.3f) { HeuteScreen(beispielZustand(), KEINE_AKTIONEN) } }
        buch("stil_grauen_buch_logbuch_130") {
            MitSchrift(1.3f) { TagebuchStil(FoodyStil.GRAUEN, BEISPIEL_TAG, BEISPIEL_TAG, beispielTag(), {}, {}, {}, {}, {}, onZurueck = {}) }
        }
    }

    private fun buch(name: String, inhalt: @Composable () -> Unit) {
        captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = vergleich) {
            FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.IMMERSIV, unschaerfe = false) { FoodyHintergrund { inhalt() } }
        }
    }

    private fun bild(name: String, dunkel: Boolean, inhalt: @Composable () -> Unit) {
        captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = vergleich) {
            FoodyTheme(dunkel = dunkel, unschaerfe = false) { FoodyHintergrund { inhalt() } }
        }
    }

    private fun eintrag(id: String, m: Mahlzeit, name: String, kj: String, art: TagebuchArt = TagebuchArt.FREI, um: LocalTime) = TagebuchEintragEntity(
        id = id, datum = BEISPIEL_TAG, mahlzeit = m.name, art = art, name = name, energieKj = BigDecimal(kj),
        portionen = if (art == TagebuchArt.REZEPT) BigDecimal.ONE else null,
        menge = if (art == TagebuchArt.ZUTAT) BigDecimal("150") else null, einheit = if (art == TagebuchArt.ZUTAT) MeasureUnit.GRAM else null,
        createdAt = BEISPIEL_TAG.atTime(um).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), updatedAt = 1,
    )

    private fun beispielTag() = TagZustand(
        datum = BEISPIEL_TAG,
        summe = Summe(kcal = 1_420, eiweiss = 68, kohlenhydrate = 160, fett = 52, vollstaendig = false),
        ziel = 2000,
        abschnitte = listOf(
            TagAbschnitt(Mahlzeit.FRUEHSTUECK, listOf(eintrag("e1", Mahlzeit.FRUEHSTUECK, "Haferflocken mit Apfel und Zimt", "1590", um = LocalTime.of(7, 30)))),
            TagAbschnitt(Mahlzeit.MITTAGESSEN, listOf(eintrag("e2", Mahlzeit.MITTAGESSEN, "Linsensuppe", "2008", TagebuchArt.REZEPT, LocalTime.of(12, 40)))),
            TagAbschnitt(Mahlzeit.SNACK, listOf(eintrag("e3", Mahlzeit.SNACK, "Walnüsse", "1300", TagebuchArt.ZUTAT, LocalTime.of(16, 5)))),
            TagAbschnitt(Mahlzeit.ABENDESSEN, emptyList()),
        ),
    )
}
