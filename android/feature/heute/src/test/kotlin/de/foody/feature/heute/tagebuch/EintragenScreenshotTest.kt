package de.foody.feature.heute.tagebuch

import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.test.FakeImageLoaderEngine
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.foody.core.data.bls.BlsNachschlag
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.OffProdukte
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.GEBAUTE_STILE
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.erkennung.ErkennungStatus
import de.foody.core.erkennung.ErkennungTexte
import de.foody.core.erkennung.MahlzeitErkenner
import de.foody.core.testing.FoodyBildvergleich
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.FotoVorschlag
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.feature.heute.bestand
import de.foody.feature.heute.planen
import de.foody.feature.heute.testBls
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.testErkennung
import de.foody.feature.heute.testGedaechtnis
import de.foody.feature.heute.testScan
import de.foody.feature.heute.warteAufText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Referenzbilder der Seite Eintragen auf einem kleinen Handy (360 × 800 dp), in jedem Stil (immersiv, hell): Erfassen
 * mit Foto, Scannen, Suche und Geplantem, Bestätigen nach einem Foto (Fake-Erkenner, Hinweis „bitte prüfen“) und
 * Bestätigen mit einem Rezept, dazu Erfassen mit „Zuletzt“. Bilder `eintragen_<stil>_<zustand>.png`. Dazu nur in
 * Milchglas ([milchglas]): dunkel, auf dem Tablet und Bestätigen nach BLS und Packung.
 */
@OptIn(ExperimentalRoborazziApi::class, DelicateCoilApi::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w360dp-h800dp")
class EintragenScreenshotTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val tag = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank

    /** Der Stil des Themes; ein Wechsel setzt den Inhalt nicht neu. */
    private var stil by mutableStateOf(FoodyStil.MILCHGLAS)
    private var dunkel by mutableStateOf(false)

    private val erkenner = MahlzeitErkenner {
        ErkennungStatus.Erkannt(FotoVorschlag("Leberkässemmel", 480, BigDecimal("18"), BigDecimal("40"), BigDecimal("27"), gramm = 180), 20_000)
    }

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        db = testDatenbank()
        runBlocking {
            db.bestand()
            db.planen("p1", tag, "MITTAGESSEN")
        }
        // Fotos ohne Dekodieren (Robolectric kann unter Windows keine Bilder dekodieren)
        val bilder = FakeImageLoaderEngine.Builder().default(ColorImage(android.graphics.Color.rgb(200, 90, 40))).build()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(app).components { add(bilder) }.build())
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
        SingletonImageLoader.reset()
    }

    /** Mit [modell] der Fotoerkennung wie auf dem Handy; das Tablet hat keins. */
    private fun zeigen(bls: BlsNachschlag = testBls(), modell: Boolean = true): EintragenViewModel {
        val vm = halter.behalten(
            EintragenViewModel(
                SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), erkenner,
                testErkennung(modell = modell), testGedaechtnis(), bls, ZutatenRepository(db) { 1L },
            ),
        )
        val start = EintragenStart(tag, Mahlzeit.MITTAGESSEN)
        compose.setContent {
            FoodyTheme(dunkel = dunkel, stil = stil, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                FoodyHintergrund { EintragenRoute(start, "auftrag-1", {}, vm) }
            }
        }
        // Erfassen steht, sobald die Einstellung gelesen ist („Foto“ bzw. „Frei eintragen“ statt des leeren Platzes)
        if (modell) {
            compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_FOTO).fetchSemanticsNodes().isNotEmpty() }
        } else {
            compose.warteAufText("Frei eintragen")
        }
        return vm
    }

    /** Ein Bild je Stil vom jetzigen Zustand. */
    private fun jeStil(zustand: String) {
        GEBAUTE_STILE.forEach {
            stil = it
            compose.waitForIdle()
            captureScreenRoboImage("src/test/screenshots/eintragen_${it.name.lowercase()}_$zustand.png", roborazziOptions = FoodyBildvergleich)
        }
    }

    /** Der jetzige Zustand nur in Milchglas, hell und dunkel. */
    private fun milchglas(zustand: String, modi: List<Boolean> = listOf(false, true)) {
        stil = FoodyStil.MILCHGLAS
        modi.forEach {
            dunkel = it
            compose.waitForIdle()
            val datei = "eintragen_milchglas_$zustand${if (it) "_dunkel" else ""}.png"
            captureScreenRoboImage("src/test/screenshots/$datei", roborazziOptions = FoodyBildvergleich)
        }
    }

    @Test
    fun erfassen() {
        zeigen()
        compose.warteAufText("Geplant")
        jeStil("erfassen")
        milchglas("erfassen", modi = listOf(true))
    }

    /** „Zuletzt & oft“ (Regel 38) mit einer Zutat und einem freien Eintrag von gestern, über den Rezepten. */
    @Test
    fun erfassenZuletzt() {
        runBlocking {
            // Feste Reihenfolge: Bei gleicher Zeit entschiede die zufällige ID, und das Bild wäre mal so, mal so
            var uhr = 0L
            val t = TagebuchRepository(db) { ++uhr }
            t.ausZutat(tag.minusDays(1), Mahlzeit.MITTAGESSEN, "z-reis", BigDecimal("250"), MeasureUnit.GRAM)
            t.frei(tag.minusDays(1), Mahlzeit.FRUEHSTUECK, "Cappuccino", 120, null, null, null)
        }
        zeigen()
        compose.warteAufText("Zuletzt & oft")
        jeStil("erfassen_zuletzt")
    }

    /**
     * Suche (Regel 44, 46): Rezept, darunter Katalog, BLS und ein gemerktes Produkt aus Open Food Facts gemeinsam nach
     * Rang, jede Zeile mit Quelle und kcal.
     */
    @Test
    fun erfassenSuche() {
        runBlocking {
            OffProdukte(db) { 1L }.merken(
                Packungswerte(
                    "Reiswaffeln Natur", NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(1630)), "4000000000017",
                    Packungswerte.QUELLE_OFF, marke = "Kornfeld",
                ),
            )
        }
        val vm = zeigen(
            testBls(
                "C134000	Reis, parboiled, roh	1471	7.4	77	1.2			",
                "C131000	Reis Mehl	1460	6	79	1.1			",
                "X999000	Milchreis, gekocht	490	3.1	18	2.8			",
            ),
        )
        compose.runOnIdle { vm.suche("Reis") }
        compose.warteAufText("Reis, parboiled, roh")
        compose.warteAufText("Reiswaffeln Natur")
        jeStil("erfassen_suche")
        milchglas("erfassen_suche", modi = listOf(true))
    }

    /** Ein Satz (Regel 60): gesucht ist „Reis“, die erkannte Menge steht unter dem Suchfeld. */
    @Test
    fun erfassenSatz() {
        val vm = zeigen()
        compose.runOnIdle { vm.suche("zweihundert Gramm Reis") }
        compose.warteAufText("Menge: 200 g")
        compose.warteAufText("Reis")
        jeStil("erfassen_satz")
    }

    /** Die gesagte Menge lässt sich nicht umrechnen (Reis hat keine Dichte): Bestätigen sagt es über der vorbelegten. */
    @Test
    fun bestaetigenSatzOhneUmrechnung() {
        val vm = zeigen()
        compose.runOnIdle {
            vm.suche("200 ml Reis")
            vm.zutatWaehlen("z-reis")
        }
        compose.warteAufText("Gesagt: 200 ml. Das lässt sich hier nicht umrechnen, bitte die Menge prüfen.")
        jeStil("bestaetigen_satz")
    }

    @Test
    fun bestaetigenFoto() {
        val vm = zeigen()
        compose.runOnIdle { vm.fotoGemacht("content://foto", null) }
        compose.warteAufText(ErkennungTexte.BITTE_PRUEFEN)
        jeStil("bestaetigen_foto")
        milchglas("bestaetigen_foto", modi = listOf(true))
    }

    @Test
    fun bestaetigenRezept() {
        zeigen()
        compose.warteAufText("Reispfanne")
        // Dieselbe Reispfanne steht auch unter „Geplant“
        compose.onNode(hasText("Reispfanne") and hasText("je Portion")).performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(EINTRAGEN_SPEICHERN).fetchSemanticsNodes().isNotEmpty() }
        jeStil("bestaetigen_rezept")
    }

    /** Zutat mit Einheiten und Packungsgröße (Regel 57): Brot in Scheiben. */
    @Test
    fun bestaetigenZutat() {
        runBlocking {
            OffProdukte(db) { 1L }.merken(
                Packungswerte(
                    "Vollkornbrot", NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(900)), "4000000000024",
                    Packungswerte.QUELLE_OFF, packungsgroesse = "500 g",
                ),
            )
            db.zutatDao().upsert(
                ZutatEntity(
                    id = "z-brot", canonicalName = "Vollkornbrot", nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal(900),
                    pieceWeightG = BigDecimal(50), barcode = "4000000000024", createdAt = 1, updatedAt = 1,
                ),
            )
        }
        val vm = zeigen()
        compose.runOnIdle { vm.suche("Vollkornbrot") }
        compose.waitUntil(5_000) { vm.zustand.value.zutaten.any { it.id == "z-brot" } }
        compose.runOnIdle { vm.zutatWaehlen("z-brot") }
        compose.warteAufText("Packung · 500 g")
        jeStil("bestaetigen_zutat")
    }

    /** Ein Treffer aus dem BLS: gerade in den Katalog übernommen, mit Menge und Einheiten. */
    @Test
    fun bestaetigenBls() {
        val vm = zeigen(testBls("X999000	Milchreis, gekocht	490	3.1	18	2.8			"))
        compose.runOnIdle { vm.suche("Milchreis") }
        compose.warteAufText("Milchreis, gekocht")
        compose.runOnIdle { vm.blsWaehlen(vm.zustand.value.bls.single()) }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(EINTRAGEN_SPEICHERN).fetchSemanticsNodes().isNotEmpty() }
        milchglas("bestaetigen_bls")
    }

    /** Ein Produkt aus Open Food Facts: Werte je 100 g zum Prüfen, Menge und Packungsgröße. */
    @Test
    fun bestaetigenPackung() {
        val vm = zeigen()
        compose.runOnIdle { vm.offWaehlen(skyr) }
        compose.warteAufText("Packung · 450 g")
        milchglas("bestaetigen_packung")
    }

    /** Tablet quer, ohne Modell für die Fotoerkennung. */
    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun erfassenTablet() {
        zeigen(modell = false)
        compose.warteAufText("Geplant")
        milchglas("erfassen_tablet")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun bestaetigenTablet() {
        val vm = zeigen(modell = false)
        compose.runOnIdle { vm.offWaehlen(skyr) }
        compose.warteAufText("Packung · 450 g")
        milchglas("bestaetigen_tablet")
    }

    private val skyr = Packungswerte(
        "Skyr Natur", NutrientBasis.PER_100_G,
        mapOf(
            Nutrient.ENERGY_KJ to BigDecimal(264), Nutrient.PROTEIN_G to BigDecimal("11"), Nutrient.CARBS_G to BigDecimal("4"),
            Nutrient.SUGAR_G to BigDecimal("4"), Nutrient.FAT_G to BigDecimal("0.2"),
        ),
        "4000000000031", Packungswerte.QUELLE_OFF, marke = "Almhof", packungsgroesse = "450 g",
    )
}
