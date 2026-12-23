package de.foody.feature.heute.tagebuch

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.test.FakeImageLoaderEngine
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.fotos.KameraDatei
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.data.zutaten.kcalHinweisText
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.GEBAUTE_STILE
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.erkennung.ErkennungStatus
import de.foody.core.erkennung.ErkennungTexte
import de.foody.core.erkennung.FotoGedaechtnis
import de.foody.core.erkennung.MahlzeitErkenner
import de.foody.core.scan.PackungScan
import de.foody.core.scan.ScanStatus
import de.foody.core.scan.ScanTexte
import de.foody.core.scan.StrichcodeStatus
import de.foody.core.scan.ZutatTreffer
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.ansage
import de.foody.core.testing.nachProzessende
import de.foody.domain.FotoVorschlag
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.ScanErgebnis
import de.foody.feature.heute.bestand
import de.foody.feature.heute.haferflocken
import de.foody.feature.heute.keinErkenner
import de.foody.feature.heute.planen
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import de.foody.feature.heute.testBls
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.testErkennung
import de.foody.feature.heute.testGedaechtnis
import de.foody.feature.heute.testScan
import de.foody.feature.heute.warteAufText
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Die Seite Eintragen mit Erfassen und Bestätigen: Foto und Scannen starten sofort, Abbrechen lässt den Nutzer, wo er
 * war (beim Sofort-Start geht die Seite zu), Speichern und Zurück kehren zur Herkunft zurück, und der Aufbau ist in allen
 * Stilen derselbe. Kamera und Galerie liefern über [FesteErgebnisse] feste Ergebnisse.
 */
@OptIn(DelicateCoilApi::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w360dp-h1600dp")
class EintragenSeiteTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val tag = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private val ergebnisse = FesteErgebnisse()

    /** Wie oft die Seite fertig gemeldet hat (in der App: zurück zur Herkunft). */
    private var fertig = 0

    /** Stil und Variante des Themes; ein Wechsel setzt den Inhalt nicht neu. */
    private var auswahl by mutableStateOf(FoodyStil.MILCHGLAS to StilVariante.IMMERSIV)

    private val erkannt = MahlzeitErkenner {
        ErkennungStatus.Erkannt(FotoVorschlag("Leberkässemmel", 480, BigDecimal("18.5"), BigDecimal("40"), null, gramm = 200), 20_000)
    }

    /** Stellt den FileProvider nach dem Test wieder her. */
    private lateinit var kameraZurueck: () -> Unit

    @Before
    fun setUp() {
        db = testDatenbank()
        runBlocking { db.bestand() }
        val app = RuntimeEnvironment.getApplication()
        kameraZurueck = kameraUrisOhneFileProvider(app)
        // Fotos ohne Dekodieren (Robolectric kann unter Windows keine Bilder dekodieren)
        val bilder = FakeImageLoaderEngine.Builder().default(ColorImage(android.graphics.Color.rgb(200, 90, 40))).build()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(app).components { add(bilder) }.build())
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
        SingletonImageLoader.reset()
        kameraZurueck()
    }

    private fun vm(
        scan: PackungScan = testScan(),
        erkenner: MahlzeitErkenner = keinErkenner,
        modell: Boolean = true,
        gedaechtnis: FotoGedaechtnis = testGedaechtnis(),
        h: SavedStateHandle = SavedStateHandle(),
    ) = halter.behalten(
        EintragenViewModel(
            h, HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, scan, erkenner,
            testErkennung(modell), gedaechtnis, testBls(), ZutatenRepository(db) { 1L },
        ),
    )

    private fun zeigen(vm: EintragenViewModel, sofort: SofortStart? = null) {
        compose.setContent { Seite(vm, sofort) }
    }

    /** Die Seite im gewählten Stil ([auswahl]), Kamera und Galerie aus [ergebnisse]. */
    @Composable
    private fun Seite(vm: EintragenViewModel, sofort: SofortStart? = null) {
        val (stil, variante) = auswahl
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides ergebnisse.besitzer) {
            FoodyTheme(stil = stil, variante = variante, unschaerfe = false) {
                EintragenRoute(EintragenStart(tag, Mahlzeit.MITTAGESSEN, sofort), "auftrag-1", { fertig++ }, vm)
            }
        }
    }

    /** Erfassen mit dem Foto-Knopf (er erscheint, sobald die Einstellung gelesen ist). */
    private fun erfassenMitFoto() = compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_FOTO).fetchSemanticsNodes().isNotEmpty() }

    /** Foto mit der Kamera (sie liefert gleich): weiter nach Bestätigen, die Erkennung läuft. */
    private fun fotoMachen() {
        erfassenMitFoto()
        compose.onNodeWithTag(ERFASSEN_FOTO).performClick()
    }

    /** Strichcode scannen (der Fake liest gleich): weiter nach Bestätigen. */
    private fun scannen() {
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_SCANNEN).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(ERFASSEN_SCANNEN).performClick()
    }

    private fun zurueck() = compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun rezeptWaehlen() {
        compose.warteAufText("Reispfanne")
        compose.onNodeWithText("Reispfanne").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(EINTRAGEN_SPEICHERN).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun anzahl(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    /** Knoten, deren Text [text] enthält (auch mitten im Satz). */
    private fun teilText(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    @Test
    fun fotoKnopfStartetDieKameraSofort() {
        ergebnisse.halten = true
        zeigen(vm())
        erfassenMitFoto()
        compose.onNodeWithTag(ERFASSEN_FOTO).performClick()
        compose.runOnIdle { assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single()) }
        assertEquals(0, anzahl("Foto aufnehmen"), "kein Menü")
    }

    /** Zwei schnelle Tipps öffnen die Kamera nur einmal; solange sie offen ist, startet auch die Galerie nicht. */
    @Test
    fun doppeltippStartetNurEineKamera() {
        ergebnisse.halten = true
        zeigen(vm())
        erfassenMitFoto()
        compose.onNodeWithTag(ERFASSEN_FOTO).performClick()
        compose.onNodeWithTag(ERFASSEN_FOTO).performClick()
        compose.onNodeWithText("Aus der Galerie").performClick()
        compose.runOnIdle { assertEquals(1, ergebnisse.gestartet.size, "${ergebnisse.gestartet}") }
        assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single())
    }

    /** Zwei schnelle Tipps auf „Aus der Galerie“ öffnen die Auswahl nur einmal; ist sie zurück, geht es wieder. */
    @Test
    fun doppeltippStartetNurEineGalerie() {
        ergebnisse.halten = true
        zeigen(vm())
        erfassenMitFoto()
        compose.onNodeWithText("Aus der Galerie").performClick()
        compose.onNodeWithText("Aus der Galerie").performClick()
        compose.runOnIdle { assertEquals(1, ergebnisse.gestartet.size, "${ergebnisse.gestartet}") }
        assertIs<ActivityResultContracts.PickVisualMedia>(ergebnisse.gestartet.single())

        // Ohne Bild zurück: Der Nutzer bleibt in Erfassen, und die Galerie geht wieder auf
        compose.runOnIdle { ergebnisse.liefern() }
        compose.onNodeWithText("Aus der Galerie").performClick()
        compose.runOnIdle { assertEquals(2, ergebnisse.gestartet.size, "${ergebnisse.gestartet}") }
    }

    /** Ebenso die Galerie für die Nährwerttabelle in Bestätigen (nach einem Scan ohne Werte). */
    @Test
    fun doppeltippStartetNurEineTabellenGalerie() {
        ergebnisse.halten = true
        zeigen(vm())
        scannen()
        compose.warteAufText(ScanTexte.GALERIE)
        compose.onNodeWithText(ScanTexte.GALERIE).performScrollTo().performClick()
        compose.onNodeWithText(ScanTexte.GALERIE).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, ergebnisse.gestartet.size, "${ergebnisse.gestartet}") }
        assertIs<ActivityResultContracts.PickVisualMedia>(ergebnisse.gestartet.single())
    }

    /**
     * Beim Öffnen springt kein Knopf: Bis die Einstellung gelesen ist, steht neben „Scannen“ ein leerer Platz (nicht
     * „Frei eintragen“), die Nebenwege und „Nicht dabei?“ kommen erst danach.
     */
    @Test
    fun fotoKnopfSpringtNicht() {
        compose.mainClock.autoAdvance = false
        zeigen(vm())
        val scannen = compose.onNodeWithTag(ERFASSEN_SCANNEN).getBoundsInRoot()
        assertEquals(0, anzahl("Frei eintragen"), "erstes Bild")
        assertEquals(0, anzahl("Aus der Galerie"))
        assertEquals(0, anzahl("Nicht dabei? Frei eintragen"))
        compose.onNodeWithTag(ERFASSEN_FOTO).assertDoesNotExist()

        compose.mainClock.autoAdvance = true
        erfassenMitFoto()
        assertEquals(0, anzahl("Frei eintragen"))
        assertEquals(1, anzahl("Nicht dabei? Frei eintragen"))
        assertEquals(scannen, compose.onNodeWithTag(ERFASSEN_SCANNEN).getBoundsInRoot(), "„Scannen“ bleibt, wo es war")
        assertEquals(scannen.top, compose.onNodeWithTag(ERFASSEN_FOTO).getBoundsInRoot().top)
    }

    /** Das Aufräumen beim Aufbau lässt das Foto der offenen Kamera und das Vorschaubild liegen, nur Reste gehen weg. */
    @Test
    fun aufraeumenBehaeltOffenesFoto() {
        val ordner = KameraDatei.ordner(RuntimeEnvironment.getApplication(), KameraDatei.MAHLZEIT)
        val offen = File(ordner, "offen.jpg").apply { writeText("jpg") }
        val vorschau = File(ordner, "vorschau.jpg").apply { writeText("jpg") }
        val rest = File(ordner, "rest.jpg").apply { writeText("jpg") }
        val vm = vm()
        // Wie nach einem Prozessende: dieselbe Seite (Auftrag) mit Kamerafoto in Bestätigen und gemerkter Kamera
        vm.oeffnen(tag, Mahlzeit.MITTAGESSEN, auftrag = "auftrag-1")
        vm.fotoGemacht(Uri.fromFile(vorschau).toString(), vorschau.path)
        vm.fotoLauf.kameraGestartet(offen.path)
        zeigen(vm)
        compose.waitUntil(5_000) { !rest.exists() }
        assertTrue(offen.exists(), "Foto der offenen Kamera")
        assertTrue(vorschau.exists(), "Vorschaubild")
    }

    @Test
    fun kameraAbbruchBleibtBeimErfassen() {
        ergebnisse.foto = false
        zeigen(vm())
        erfassenMitFoto()
        compose.onNodeWithTag(ERFASSEN_FOTO).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(ERFASSEN_SCANNEN).assertExists()
        compose.runOnIdle { assertEquals(0, fertig) }
    }

    @Test
    fun sofortFotoAbbruchSchliesst() {
        ergebnisse.foto = false
        zeigen(vm(), SofortStart.FOTO)
        compose.waitUntil(5_000) { fertig > 0 }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, fertig) }
        assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single())
        assertEquals(0, anzahl("Scannen"))
    }

    @Test
    fun sofortFotoZeigtBestaetigenMitFortschritt() {
        zeigen(vm(erkenner = { awaitCancellation() }), SofortStart.FOTO)
        compose.warteAufText(ErkennungTexte.LAEUFT)
        compose.onNodeWithText(ErkennungTexte.ABBRECHEN).assertExists()
        compose.onNodeWithContentDescription(VORSCHAU).assertExists()
    }

    /** Regel 40 und 37: Hinweis bei unpassenden kcal, darunter was zum Anlegen fehlt (wie beim Proteinshake 2026-12-06). */
    @Test
    fun packungZeigtWerteHinweisUndWasFehlt() {
        val vm = vm()
        zeigen(vm)
        compose.runOnIdle {
            vm.packungUebernehmen(Packungswerte(null, NutrientBasis.PER_100_G, emptyMap(), null, "Packung (Foto)"))
            vm.pName("Protein Shake")
            vm.pMenge("50")
            vm.pKcal("300")
            vm.pEiweiss("0,88")
            vm.pKh("0,2")
            vm.pFett("0,2")
        }
        compose.waitUntil(5_000) { anzahl(kcalHinweisText(6)) == 1 }
        assertEquals(1, anzahl("Zum Anlegen fehlt: Zucker"))
        compose.runOnIdle { vm.pZucker("0,1") }
        compose.waitUntil(5_000) { anzahl("Zum Anlegen fehlt: Zucker") == 0 }
    }

    /** Proteinshake wie am 2026-12-06, mit allen Pflichtfeldern fürs Produkt; die kcal passen nicht zum Eiweiß. */
    private fun shakeMitAuffaelligenWerten(vm: EintragenViewModel) {
        compose.runOnIdle {
            vm.packungUebernehmen(Packungswerte(null, NutrientBasis.PER_100_G, emptyMap(), null, "Packung (Foto)"))
            vm.pName("Protein Shake")
            vm.pMenge("50")
            vm.pKcal("300")
            vm.pEiweiss("0,88")
            vm.pKh("0,2")
            vm.pFett("0,2")
            vm.pZucker("0,1")
        }
        compose.waitUntil(5_000) { anzahl(kcalHinweisText(6)) == 1 }
    }

    private fun imDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    /** V9: Fallen die Werte auf, fragt „Eintragen“ erst nach; „Prüfen“ lässt alles stehen, „Eintragen“ speichert. */
    @Test
    fun auffaelligeWerteFragenVorDemEintragen() {
        val vm = vm()
        zeigen(vm)
        shakeMitAuffaelligenWerten(vm)
        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).performClick()
        compose.warteAufText("Werte trotzdem eintragen?")
        imDialog(kcalHinweisText(6)).assertExists()
        imDialog("Prüfen").performClick()
        compose.waitUntil(5_000) { anzahl("Werte trotzdem eintragen?") == 0 }
        assertEquals(0, fertig)
        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).performClick()
        compose.warteAufText("Werte trotzdem eintragen?")
        imDialog("Eintragen").performClick()
        compose.waitUntil(5_000) { fertig == 1 }
    }

    /** V9: Auch „Als Produkt anlegen“ fragt bei auffälligen Werten erst nach; „Eintragen“ danach nicht noch einmal. */
    @Test
    fun auffaelligeWerteFragenVorDemAnlegen() {
        val vm = vm()
        zeigen(vm)
        shakeMitAuffaelligenWerten(vm)
        compose.onNodeWithTag(PRODUKT_ANLEGEN).performScrollTo().performClick()
        compose.warteAufText("Werte trotzdem anlegen?")
        imDialog("Anlegen").performClick()
        compose.warteAufText("✓ Angelegt")
        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).performClick()
        compose.waitUntil(5_000) { fertig == 1 }
        assertEquals(0, anzahl("Werte trotzdem eintragen?"))
    }

    /** Die offene Rückfrage übersteht ein Prozessende (rememberSaveable, Eingaben im SavedStateHandle). */
    @Test
    fun rueckfrageUeberstehtProzessende() {
        val h = SavedStateHandle()
        var vm = vm(h = h)
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent { Seite(vm) }
        shakeMitAuffaelligenWerten(vm)
        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).performClick()
        compose.warteAufText("Werte trotzdem eintragen?")
        vm = vm(h = h.nachProzessende())
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.warteAufText("Werte trotzdem eintragen?")
        imDialog("Eintragen").performClick()
        compose.waitUntil(5_000) { fertig == 1 }
    }

    /** V9 „Keine Dubletten“: Vor dem Anlegen steht die vorhandene Zutat, „Nehmen“ wechselt zu ihr. */
    @Test
    fun gibtEsSchonMitNehmen() {
        runBlocking {
            db.zutatDao().upsert(
                ZutatEntity(id = "shake", canonicalName = "Protein-Shake Vanille", energyKj = BigDecimal("1500"), protein = BigDecimal("80"), createdAt = 1, updatedAt = 1),
            )
        }
        val vm = vm()
        zeigen(vm)
        shakeMitAuffaelligenWerten(vm)
        compose.runOnIdle { vm.pName("Proteinshake Vanile") }
        compose.warteAufText("Gibt es schon: Protein-Shake Vanille")
        // TalkBack nennt, was genommen wird
        compose.onNodeWithContentDescription("Protein-Shake Vanille nehmen").assertExists()
        compose.onNodeWithTag(DUBLETTE_NEHMEN).performScrollTo().performClick()
        compose.waitUntil(5_000) { vm.zustand.value.eingaben.zutatId == "shake" }
        assertEquals(0, anzahl("Gibt es schon: Protein-Shake Vanille"))
    }

    /**
     * Sofort-Foto: Die Seite wird abgebaut und neu aufgebaut, während die Kamera offen und die Seite leer ist – wie nach
     * einem Prozessende, mit einem neuen ViewModel aus dem gesicherten Zustand. Das Foto kommt trotzdem an und führt nach
     * Bestätigen mit dem Vorschaubild; die Kamera geht nicht noch einmal auf.
     */

    @Test
    fun fotoUeberstehtNeuaufbauUndProzessende() {
        ergebnisse.halten = true
        val h = SavedStateHandle()
        var vm = vm(erkenner = { awaitCancellation() }, h = h)
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent { Seite(vm, SofortStart.FOTO) }
        compose.waitUntil(5_000) { ergebnisse.gestartet.isNotEmpty() }
        compose.onNodeWithTag(ERFASSEN_SCANNEN).assertDoesNotExist()
        val pfad = assertNotNull(vm.fotoLauf.zustand.value.fotoPfad)

        vm = vm(erkenner = { awaitCancellation() }, h = h.nachProzessende())
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.runOnIdle { ergebnisse.liefern() }
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription(VORSCHAU).fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle {
            assertEquals(Uri.fromFile(File(pfad)).toString(), vm.zustand.value.eingaben.fotoBild)
            assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single())
            assertEquals(0, fertig)
        }
    }

    /**
     * Widget „KI-Foto“ bzw. „Scannen“: Der Sofort-Start ist erledigt und Bestätigen offen; dann wird die Seite neu
     * aufgebaut (Drehen), mit demselben ViewModel und weiter mit dem Sofort-Start in der Route. Kamera und Scanner gehen
     * dabei nicht noch einmal auf (bisher prüfte das nur das ViewModel).
     */
    @Test
    fun sofortFotoNachNeuaufbauNichtNochEinmal() {
        val vm = vm(erkenner = { awaitCancellation() })
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent { Seite(vm, SofortStart.FOTO) }
        compose.warteAufText(ErkennungTexte.LAEUFT)
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.warteAufText(ErkennungTexte.LAEUFT)
        compose.runOnIdle {
            assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single())
            assertEquals(0, fertig)
        }
    }

    @Test
    fun sofortScanNachNeuaufbauNichtNochEinmal() {
        var gelesen = 0
        val vm = vm(scan = testScan(packung = haferflocken(), beimLesen = { gelesen++ }))
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent { Seite(vm, SofortStart.SCANNEN) }
        compose.warteAufText("Haferflocken")
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.warteAufText("Haferflocken")
        compose.runOnIdle {
            assertEquals(1, gelesen)
            assertEquals(0, fertig)
        }
    }

    /** Ebenso das Foto der Nährwerttabelle, aufgenommen aus Bestätigen: Es kommt an und füllt die Packung. */
    @Test
    fun tabellenfotoUeberstehtNeuaufbauUndProzessende() {
        ergebnisse.halten = true
        val h = SavedStateHandle()
        val scan = testScan(tabelle = { ScanStatus.Erkannt(ScanErgebnis(NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(1590)))) })
        var vm = vm(scan = scan, h = h)
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent { Seite(vm) }
        scannen()
        compose.warteAufText(ScanTexte.FOTO)
        compose.onNodeWithText(ScanTexte.FOTO).performScrollTo().performClick()
        compose.runOnIdle { assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single()) }

        vm = vm(scan = scan, h = h.nachProzessende())
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.warteAufText(ScanTexte.FOTO)
        compose.runOnIdle { ergebnisse.liefern() }
        // 1590 kJ je 100 g
        compose.waitUntil(5_000) { compose.onAllNodes(hasSetTextAction() and hasText("380")).fetchSemanticsNodes().isNotEmpty() }
    }

    /** V6: Heute „Nährwerttabelle“ – gleich die Kamera; abgebrochen geht die Seite zu. */
    @Test
    fun sofortTabelleAbbruchSchliesst() {
        ergebnisse.foto = false
        zeigen(vm(), SofortStart.TABELLE)
        compose.waitUntil(5_000) { fertig > 0 }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, fertig) }
        assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single())
        assertEquals(0, anzahl("Scannen"))
    }

    /** V6/V8: Tabellenfoto vom Sofort-Start – Fortschritt, dann Bestätigen mit Werten, Namensvorschlag und Menge. */
    @Test
    fun sofortTabelleFuelltPackung() {
        ergebnisse.halten = true
        val scan = testScan(tabelle = { ScanStatus.Erkannt(ScanErgebnis(NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(1590)))) })
        zeigen(vm(scan = scan), SofortStart.TABELLE)
        compose.waitUntil(5_000) { ergebnisse.gestartet.isNotEmpty() }
        assertEquals(0, anzahl("Scannen"), "Erfassen blitzt nicht auf")
        compose.runOnIdle { ergebnisse.liefern() }
        compose.waitUntil(5_000) { compose.onAllNodes(hasSetTextAction() and hasText("380")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction() and hasText("Name")).assert(hasText("Packung vom", substring = true))
        compose.onNode(hasSetTextAction() and hasText("Menge", substring = true)).assert(hasText(STANDARD_MENGE, substring = true))
        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).assertIsEnabled()
        assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single())
    }

    /** Während das Tabellenfoto vom Sofort-Start ausgewertet wird, ein Fortschritt; nach Neuaufbau keine zweite Kamera. */
    @Test
    fun sofortTabelleFortschrittUndNeuaufbau() {
        val vm = vm(scan = testScan(tabelle = { awaitCancellation() }))
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent { Seite(vm, SofortStart.TABELLE) }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(EINTRAGEN_LAEUFT).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Nährwerttabelle wird ausgewertet").assertExists()
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(EINTRAGEN_LAEUFT).fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle {
            assertIs<ActivityResultContracts.TakePicture>(ergebnisse.gestartet.single())
            assertEquals(0, fertig)
        }
    }

    @Test
    fun speichernKehrtZurueck() {
        zeigen(vm())
        rezeptWaehlen()
        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).performClick()
        compose.waitUntil(5_000) { fertig > 0 }
        compose.runOnIdle { assertEquals(1, fertig) }
        assertEquals(1, runBlocking { db.tagebuchDao().alle().size })
    }

    @Test
    fun zurueckFuehrtZuErfassenDannHinaus() {
        zeigen(vm())
        rezeptWaehlen()
        zurueck()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_SCANNEN).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, fertig) }

        zurueck()
        compose.runOnIdle { assertEquals(1, fertig) }
    }

    /**
     * Treffer in Erfassen (Geplantes, Rezepte, Zutaten) sind Knöpfe, die weiterführen, keine Optionsfelder: TalkBack
     * sagt nicht „Optionsfeld, nicht ausgewählt“.
     */
    @Test
    fun trefferSindKnoepfe() {
        runBlocking { db.planen("p1", tag, "MITTAGESSEN") }
        zeigen(vm())
        compose.onNode(hasSetTextAction()).performTextReplacement("Reis")
        val geplant = hasText("Mittagessen · je Portion")
        compose.warteAufText("Mittagessen · je Portion")
        // Geplant (mit Mahlzeit), Rezept (je Portion) und Zutat
        for (wahl in listOf(hasText("Reispfanne") and geplant, hasText("Reispfanne") and !geplant, hasText("Reis"))) {
            compose.onNode(wahl and !hasSetTextAction())
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        }
    }

    @Test
    fun mahlzeitUeberPillen() {
        zeigen(vm())
        rezeptWaehlen()
        compose.onNodeWithText("Mittagessen").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Snack").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Snack").assertIsSelected()
        compose.onNodeWithText("Mittagessen").assertIsNotSelected()

        compose.onNodeWithTag(EINTRAGEN_SPEICHERN).performClick()
        compose.waitUntil(5_000) { fertig > 0 }
        assertEquals(Mahlzeit.SNACK.name, runBlocking { db.tagebuchDao().alle().single().mahlzeit })
    }

    /**
     * Namen der Knöpfe in Bildschirmreihenfolge (oben nach unten, links nach rechts), wie TalkBack sie liest: die
     * Beschreibung, sonst der erste Text (Sage zeigt unter den Inventarfeldern kürzere Namen; in Treffern folgen kcal und Bezug).
     */
    private fun knopfTexte(): List<String> =
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .fetchSemanticsNodes()
            .filter { SemanticsProperties.Text in it.config || SemanticsProperties.ContentDescription in it.config }
            .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            .map { n ->
                n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.joinToString(" ")
                    ?: n.config[SemanticsProperties.Text].first().text
            }
            // Der Pfeil im Kopf gehört nicht zu Erfassen
            .filterNot { it == "Zurück" }

    @Test
    fun gleicherAufbauInAllenStilen() {
        val vm = vm()
        zeigen(vm)
        erfassenMitFoto()
        // Mit dem Rezept aus dem Bestand als Treffer (auch ein Knopf)
        val erwartet = listOf("Foto", "Scannen", "Aus der Galerie", "Nährwerttabelle", "Nicht dabei? Frei eintragen", "Reispfanne")
        val verboten = listOf("Siegel", "Deuten", "Ins Bordbuch", "Eintragen! ✓", "In die Chronik", "Ins Logbuch")
        val fehler = mutableListOf<String>()
        for (stil in GEBAUTE_STILE) {
            for (variante in StilVariante.entries) {
                auswahl = stil to variante
                compose.waitForIdle()
                val knoepfe = knopfTexte()
                if (knoepfe != erwartet) fehler += "$stil/$variante Erfassen: $knoepfe"
                verboten.filter { teilText(it) > 0 }.forEach { fehler += "$stil/$variante Erfassen zeigt „$it“" }

                rezeptWaehlen()
                if (anzahl("Mahlzeit") != 1) fehler += "$stil/$variante Bestätigen ohne Mahlzeit"
                if (compose.onAllNodes(hasTestTag(EINTRAGEN_SPEICHERN) and hasText("Eintragen")).fetchSemanticsNodes().size != 1) {
                    fehler += "$stil/$variante Bestätigen ohne „Eintragen“"
                }
                verboten.filter { teilText(it) > 0 }.forEach { fehler += "$stil/$variante Bestätigen zeigt „$it“" }
                zurueck()
                compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_SCANNEN).fetchSemanticsNodes().isNotEmpty() }
            }
        }
        assertTrue(fehler.isEmpty(), fehler.joinToString("\n"))
    }

    @Test
    fun ohneModellFreiStattFoto() {
        zeigen(vm(modell = false))
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_SCANNEN).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(ERFASSEN_FOTO).assertDoesNotExist()
        assertEquals(0, anzahl("Aus der Galerie"))
        assertEquals(0, anzahl("Nicht dabei? Frei eintragen"))
        // „Frei eintragen“ steht oben neben „Scannen“
        val frei = compose.onNodeWithText("Frei eintragen").getBoundsInRoot()
        val scannen = compose.onNodeWithTag(ERFASSEN_SCANNEN).getBoundsInRoot()
        assertEquals(scannen.top, frei.top)
    }

    @Test
    fun scanOhneWerteZeigtTabellenKnoepfe() {
        zeigen(vm(scan = testScan()))
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_SCANNEN).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(ERFASSEN_SCANNEN).performClick()
        compose.warteAufText(ScanTexte.NICHT_GEFUNDEN)
        // V8: Der Name ist schon vorgeschlagen
        compose.onNode(hasSetTextAction() and hasText("Name")).assert(hasText("Packung vom", substring = true))
        compose.onNodeWithText(ScanTexte.FOTO).assertExists()
        compose.onNodeWithText(ScanTexte.GALERIE).assertExists()
        // Eine leere Packung ist noch nichts zum Prüfen
        assertEquals(0, compose.onAllNodes(hasText("bitte prüfen", substring = true)).fetchSemanticsNodes().size)
    }

    /** Die Packung ist da, ohne Werte und ohne laufende Suche: Meldung (falls eine) und die Knöpfe zur Nährwerttabelle. */
    private fun leerePackungMitTabellenKnoepfen(meldung: String?) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasSetTextAction() and hasText("Menge")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        meldung?.let { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText(ScanTexte.FOTO).assertExists()
        compose.onNodeWithText(ScanTexte.GALERIE).assertExists()
    }

    /** Spec, Tabelle der Quellen: Auch nach einem Fehler führen die Knöpfe zur Nährwerttabelle weiter. */
    @Test
    fun scanFehlerZeigtTabellenKnoepfe() {
        zeigen(vm(scan = testScan(lesen = { StrichcodeStatus.Fehler })))
        scannen()
        leerePackungMitTabellenKnoepfen(ScanTexte.FEHLER)
    }

    /** Ebenso, wenn die Play-Dienste beim Scannen nicht (mehr) da sind. */
    @Test
    fun scanOhnePlayDiensteZeigtTabellenKnoepfe() {
        var play = true
        zeigen(vm(scan = testScan(play = { play })))
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(ERFASSEN_SCANNEN).fetchSemanticsNodes().isNotEmpty() }
        play = false
        compose.onNodeWithTag(ERFASSEN_SCANNEN).performClick()
        leerePackungMitTabellenKnoepfen(ScanTexte.NICHT_VERFUEGBAR)
    }

    /**
     * Prozessende, während Open Food Facts sucht: Die Suche ist weg (ihr „läuft“ wird nicht gesichert), die leere
     * Packung mit dem Strichcode bleibt. Die Knöpfe zur Nährwerttabelle führen weiter, statt nur das leere Formular.
     */
    @Test
    fun prozessendeWaehrendDerSucheZeigtTabellenKnoepfe() {
        val h = SavedStateHandle()
        vm(scan = testScan(suchen = { awaitCancellation() }), h = h).apply {
            oeffnen(tag, Mahlzeit.MITTAGESSEN, auftrag = "auftrag-1")
            scanLauf.strichcode()
            assertTrue(scanLauf.zustand.laeuft)
        }
        zeigen(vm(h = h.nachProzessende()))
        leerePackungMitTabellenKnoepfen(meldung = null)
        compose.onNodeWithText("Sucht das Produkt …").assertDoesNotExist()
    }

    @Test
    fun vorschlagInDenFeldern() {
        zeigen(vm(erkenner = erkannt))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.BITTE_PRUEFEN)
        compose.onNode(hasSetTextAction() and hasText("Leberkässemmel")).assertExists()
        compose.onNode(hasSetTextAction() and hasText("480")).assertExists()
        compose.onNode(hasSetTextAction() and hasText("18,5")).assertExists()

        // Alles von Hand geändert: kein Hinweis mehr
        compose.onNode(hasSetTextAction() and hasText("Leberkässemmel")).performTextReplacement("Semmel")
        compose.onNode(hasSetTextAction() and hasText("480")).performTextReplacement("300")
        compose.onNode(hasSetTextAction() and hasText("18,5")).performTextReplacement("10")
        compose.onNode(hasSetTextAction() and hasText("40")).performTextReplacement("41")
        compose.waitForIdle()
        assertEquals(1, anzahl(ErkennungTexte.BITTE_PRUEFEN), "die geschätzte Menge ist noch zu prüfen")
        compose.onNode(hasSetTextAction() and hasText("200")).performTextReplacement("210")
        compose.waitForIdle()
        assertEquals(0, anzahl(ErkennungTexte.BITTE_PRUEFEN))
    }

    /** Was TalkBack am Feld mit [beschriftung] liest. */
    private fun feldAnsage(beschriftung: String) =
        compose.onNode(hasSetTextAction() and hasText(beschriftung)).performScrollTo().fetchSemanticsNode().ansage()

    /** Welche der Felder ihre Herkunft [text] ansagen. */
    private fun sagen(text: String, felder: List<String>) = felder.filter { text in feldAnsage(it) }

    private val angesagt = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private fun rolle(r: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, r)

    /** V15: Vorausgefüllte Felder sagen TalkBack ihre Herkunft, nicht nur der Rahmen; mit der Änderung ist sie weg. */
    @Test
    fun geschaetzteFelderSagenHerkunft() {
        zeigen(vm(erkenner = erkannt))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.BITTE_PRUEFEN)
        val herkunft = "geschätzt aus dem Foto, bitte prüfen"
        val felder = listOf("Name", "Menge (geschätzt)", "kcal", "Eiweiß (g)", "Kohlenhydrate (g)", "Fett (g)", "Zucker (g)")
        // Fett lieferte das Foto nicht, Zucker nie
        assertEquals(felder.take(5), sagen(herkunft, felder))
        assertEquals(listOf("480", "kcal", herkunft), feldAnsage("kcal"))
        compose.onNode(hasSetTextAction() and hasText("480")).performTextReplacement("300")
        compose.waitForIdle()
        assertEquals(listOf("300", "kcal"), feldAnsage("kcal"))
        assertEquals(felder.take(5) - "kcal", sagen(herkunft, felder))
    }

    /** V15: Der Erfolg nach Foto oder Scan wird angesagt wie eine Meldung, nicht nur ein Fehlschlag. */
    @Test
    fun hinweisNachFotoWirdAngesagt() {
        zeigen(vm(erkenner = erkannt))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.BITTE_PRUEFEN)
        compose.onNodeWithText(ErkennungTexte.BITTE_PRUEFEN).assert(angesagt)
    }

    @Test
    fun gescannteFelderSagenHerkunft() {
        zeigen(vm(scan = testScan(packung = haferflocken())))
        scannen()
        compose.warteAufText("Werte aus Open Food Facts – bitte prüfen")
        compose.onNodeWithText("Werte aus Open Food Facts – bitte prüfen").assert(angesagt)
        val felder = listOf("Name", "Menge", "kcal", "Eiweiß (g)", "Kohlenhydrate (g)", "Fett (g)", "Zucker (g)")
        assertEquals(felder.drop(2), sagen("vorausgefüllt aus Open Food Facts, bitte prüfen", felder))
    }

    /**
     * V15: „bitte prüfen“ mit dem Symbol nur, solange ein Feld es trägt. Danach nennt die Zeile noch die Quelle: Der
     * Eintrag behält sie und die übrigen Werte der Packung.
     */
    @Test
    fun hinweisOhneMarkiertesFeldNurQuelle() {
        zeigen(vm(scan = testScan(packung = haferflocken())))
        scannen()
        compose.warteAufText("Werte aus Open Food Facts – bitte prüfen")
        // 170 kcal passen zu je 10 g: Die Werteprüfung schweigt
        for ((feld, wert) in listOf("kcal" to "170", "Eiweiß (g)" to "10", "Kohlenhydrate (g)" to "10", "Fett (g)" to "10")) {
            compose.onNode(hasSetTextAction() and hasText(feld)).performScrollTo().performTextReplacement(wert)
        }
        compose.waitForIdle()
        assertEquals(1, anzahl("Werte aus Open Food Facts – bitte prüfen"), "Zucker ist noch zu prüfen")
        compose.onNode(hasSetTextAction() and hasText("Zucker (g)")).performScrollTo().performTextReplacement("2")
        compose.waitForIdle()
        assertEquals(0, teilText("– bitte prüfen"))
        assertEquals(1, anzahl("Werte aus Open Food Facts"))
    }

    /** V15: Selbst ausgefüllte Packung über „Zuletzt“: „aus deiner letzten Eingabe“ statt „aus Eigene Angabe“. */
    @Test
    fun eigenePackungUeberZuletzt() {
        val eigene = haferflocken().copy(quelle = PackungScan.QUELLE_HAND)
        runBlocking {
            TagebuchRepository(db) { 1L }.ausPackung(tag.minusDays(1), Mahlzeit.SNACK, "Haferflocken", BigDecimal("50"), MeasureUnit.GRAM, eigene)
        }
        zeigen(vm())
        compose.warteAufText("Haferflocken")
        compose.onNodeWithText("Haferflocken").performScrollTo().performClick()
        compose.warteAufText("Werte aus deiner letzten Eingabe – bitte prüfen")
        assertEquals(listOf("359", "kcal", "vorausgefüllt aus deiner letzten Eingabe, bitte prüfen"), feldAnsage("kcal"))
    }

    /** V15: Abschnitte sind Überschriften, TalkBack springt von einem zum nächsten. */
    @Test
    fun abschnitteSindUeberschriften() {
        zeigen(vm())
        compose.warteAufText("Rezepte")
        compose.onNodeWithText("Rezepte").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    /** V15: Einheiten ausgeschrieben statt „EL“; Einheiten und Mahlzeiten sind je eine Gruppe aus Optionsfeldern. */
    @Test
    fun einheitenAusgeschrieben() {
        zeigen(vm(scan = testScan(imKatalog = ZutatTreffer("z-reis", "Reis"))))
        scannen()
        compose.waitUntil(5_000) { compose.onAllNodes(hasSetTextAction() and hasText("Menge")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Gramm").assert(hasText("g")).assert(rolle(Role.RadioButton))
        compose.onNodeWithText("Stück").assert(rolle(Role.RadioButton))
        compose.onNodeWithText("Mittagessen").assert(rolle(Role.RadioButton))
        val gruppen = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).fetchSemanticsNodes().size
        assertEquals(2, gruppen)
    }

    /** V15: TalkBack liest die Meldung nach dem Foto von selbst vor. */
    @Test
    fun meldungWirdAngesagt() {
        zeigen(vm(erkenner = { ErkennungStatus.Unlesbar }))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.UNLESBAR)
        compose.onNodeWithText(ErkennungTexte.UNLESBAR).assert(angesagt)
    }

    /** Zucker schätzt das Foto nicht: Das Feld bleibt leer und ist erreich- und füllbar. */
    @Test
    fun zuckerNachFotoLeerUndFuellbar() {
        zeigen(vm(erkenner = erkannt))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.BITTE_PRUEFEN)
        val zucker = hasSetTextAction() and hasText("Zucker (g)")
        compose.onNode(zucker).performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
            .performTextReplacement("4,5")
        compose.onNode(zucker and hasText("4,5")).assertExists()
    }

    @Test
    fun mengeInGrammRechnetUm() {
        zeigen(vm(erkenner = erkannt))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.BITTE_PRUEFEN)
        assertEquals(0, anzahl("klein"), "keine Portions-Chips mehr")
        val menge = hasSetTextAction() and hasText("Menge (geschätzt)")
        compose.onNode(menge and hasText("200")).performScrollTo().performTextReplacement("280")
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("672")).assertExists()
        compose.onNode(hasSetTextAction() and hasText("25,9")).assertExists()
        compose.onNodeWithText("für die 280 g").assertExists()
    }

    /** „Was ist drauf?“: Der Knopf wartet auf einen Text und erkennt dasselbe Foto dann noch einmal mit ihm (Regel 29). */
    @Test
    fun mitHinweisErkennen() {
        val hinweise = mutableListOf<String>()
        zeigen(
            vm(
                erkenner = {
                    hinweise += it.hinweis
                    ErkennungStatus.Erkannt(FotoVorschlag(it.hinweis.ifEmpty { "Suppe" }, 480, null, null, null, gramm = 200), 1)
                },
            ),
        )
        fotoMachen()
        compose.warteAufText(ErkennungTexte.BITTE_PRUEFEN)
        compose.onNodeWithText(ErkennungTexte.MIT_HINWEIS).assertIsNotEnabled()
        compose.onNode(hasSetTextAction() and hasText(ErkennungTexte.HINWEIS_FELD)).performTextReplacement("Reis, Hähnchen")
        compose.onNodeWithText(ErkennungTexte.MIT_HINWEIS).assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(listOf("", "Reis, Hähnchen"), hinweise)
        compose.onNode(hasSetTextAction() and hasText("Name") and hasText("Reis, Hähnchen")).assertExists()
    }

    /** Kamera-Widget auf einem Gerät ohne Modell: kein Hinweisfeld, das nichts bewirken kann. */
    @Test
    fun ohneModellKeinHinweisfeld() {
        zeigen(vm(modell = false), SofortStart.FOTO)
        compose.warteAufText(ErkennungTexte.KEIN_MODELL)
        assertEquals(0, anzahl(ErkennungTexte.HINWEIS_FELD))
        assertEquals(0, anzahl(ErkennungTexte.MIT_HINWEIS))
    }

    @Test
    fun wieBeimLetztenMal() {
        val gedaechtnis = testGedaechtnis()
        val gespeichert = FotoVorschlag("Leberkässemmel mit Senf", 520, null, null, null, gramm = 220)
        runBlocking { gedaechtnis.merken(FotoVorschlag("Leberkässemmel", 480, null, null, null), false, gespeichert) }
        zeigen(vm(erkenner = erkannt, gedaechtnis = gedaechtnis))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.WIE_LETZTES_MAL)
        compose.onNode(hasSetTextAction() and hasText("Leberkässemmel mit Senf")).assertExists()
        val herkunft = "vorausgefüllt wie beim letzten Mal, bitte prüfen"
        assertEquals(listOf("520", "kcal", herkunft), feldAnsage("kcal"))
        // Die Menge hat der Nutzer beim letzten Mal selbst bestätigt: keine Schätzung mehr
        assertEquals(listOf("Menge"), sagen(herkunft, listOf("Menge")))
        assertEquals(0, anzahl("Menge (geschätzt)"))
    }

    @Test
    fun meldungOhneVorschlag() {
        zeigen(vm(erkenner = { ErkennungStatus.Unlesbar }))
        fotoMachen()
        compose.warteAufText(ErkennungTexte.UNLESBAR)
        compose.onNodeWithContentDescription(VORSCHAU).assertExists()
        compose.onNode(hasSetTextAction() and hasText("Name"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }

    @Test
    fun chipsOhneBasis() {
        zeigen(vm(scan = testScan(packung = haferflocken(basis = null))))
        scannen()
        compose.warteAufText("Werte aus Open Food Facts – bitte prüfen")
        compose.onNode(hasText("g") and isSelected()).assert(rolle(Role.RadioButton))
        compose.onNode(hasText("ml") and hasClickAction()).performScrollTo().performClick()
        compose.onNode(hasText("ml") and isSelected()).assertExists()
        compose.onNodeWithText("je 100 ml").assertExists()
    }

    /** Regel 47: Nach „im Katalog“ steht die Menge schon da. */
    @Test
    fun imKatalogMengeVorbelegt() {
        zeigen(vm(scan = testScan(imKatalog = ZutatTreffer("z-reis", "Reis"))))
        scannen()
        compose.waitUntil(5_000) { compose.onAllNodes(hasSetTextAction() and hasText("Menge")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Reis").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Menge")).assertTextContains(STANDARD_MENGE)
    }

    /** V6: Erfassen öffnet mit dem Fokus in der Suche (Tastatur gleich offen). */
    @Test
    fun sucheHatDenFokus() {
        zeigen(vm())
        val suche = hasSetTextAction() and hasContentDescription("Rezept oder Zutat suchen")
        compose.waitUntil(5_000) { compose.onAllNodes(suche).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(suche).assertIsFocused()
    }

    private companion object {
        /** Beschreibung des Vorschaubilds in Bestätigen. */
        const val VORSCHAU = "Foto der Mahlzeit"
    }
}
