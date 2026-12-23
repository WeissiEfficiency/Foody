package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.bls.BlsNachschlag
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.OffProdukte
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.scan.Markensuche
import de.foody.core.scan.ProduktSuche
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.nachProzessende
import de.foody.domain.GesagteMenge
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.feature.heute.bestand
import de.foody.feature.heute.keinErkenner
import de.foody.feature.heute.testBls
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.testErkennung
import de.foody.feature.heute.testGedaechtnis
import de.foody.feature.heute.testScan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ein Satz wie „200 Gramm Skyr“ in der Suche (Regel 60). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EintragenSatzTest {
    private val halter = ViewModelHalter()
    private val gestern = LocalDate.of(2026, 12, 22)
    private val heute = LocalDate.of(2026, 12, 23)
    private lateinit var db: FoodyDatenbank
    private lateinit var tagebuch: TagebuchRepository
    private val zuseher = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var uhr = 0L

    private val cola = Packungswerte(
        "Cola", NutrientBasis.PER_100_ML, mapOf(Nutrient.ENERGY_KJ to BigDecimal(180)), "4000000000017", Packungswerte.QUELLE_OFF,
        packungsgroesse = "6 x 330 ml",
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = testDatenbank()
        tagebuch = TagebuchRepository(db) { ++uhr }
        runBlocking {
            db.bestand()
            zutat("z-skyr", "Skyr")
        }
    }

    @After
    fun tearDown() {
        zuseher.cancel()
        halter.schliessen()
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun zutat(id: String, name: String, aendern: ZutatEntity.() -> ZutatEntity = { this }) = db.zutatDao().upsert(
        ZutatEntity(id = id, canonicalName = name, nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("260"), createdAt = 1, updatedAt = 1)
            .aendern(),
    )

    private fun vm(
        h: SavedStateHandle = SavedStateHandle(),
        bls: BlsNachschlag = testBls(),
        marken: Markensuche = Markensuche(ProduktSuche { ProduktSuche.Antwort.Offline }, { false }, { 0L }),
    ) = halter.behalten(
        EintragenViewModel(
            h, HeuteRepository(db, EmptyCoroutineContext), tagebuch, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), bls,
            ZutatenRepository(db) { 1L }, markensuche = marken,
        ),
    ).also { vm ->
        zuseher.launch { vm.zustand.collect {} }
        zuseher.launch { vm.speichernMoeglich.collect {} }
        vm.oeffnen(heute, Mahlzeit.SNACK, auftrag = "a")
    }

    private val EintragenViewModel.e get() = zustand.value.eingaben
    private val EintragenViewModel.menge get() = e.menge to e.einheit

    /** Gesucht wird nur der Name; ein Tipp bringt die gesagte Menge mit, und erst „Eintragen“ speichert. */
    @Test
    fun satzSuchtDenNamenUndBringtDieMengeMit() = runTest {
        val vm = vm()
        vm.suche("zweihundert Gramm Skyr")
        assertEquals(listOf("Skyr"), vm.zustand.value.lebensmittel.map { it.name })
        assertNull(vm.zustand.value.ersatzFuer)
        vm.zutatWaehlen("z-skyr")
        assertEquals("200" to MeasureUnit.GRAM, vm.menge)
        assertNull(vm.e.mengeOffen)
        assertEquals(emptyList(), db.tagebuchDao().amTagEinmal(heute), "erst mit „Eintragen“")
        assertNotNull(vm.speichern())
        assertEquals(BigDecimal("200"), db.tagebuchDao().amTagEinmal(heute).single().menge)
    }

    /** Die gesagte Menge geht vor der vom letzten Mal (Regel 47), auch unter „Zuletzt & oft“ (Regel 38). */
    @Test
    fun gesagtesGehtVorDemLetztenMal() = runTest {
        tagebuch.ausZutat(gestern, Mahlzeit.SNACK, "z-skyr", BigDecimal("150"), MeasureUnit.GRAM)
        val vm = vm()
        vm.suche("ein halbes Kilo Skyr")
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single().id)
        assertEquals("0,5" to MeasureUnit.KILOGRAM, vm.menge)
        // Zählt als vorbelegt: Ein Wechsel der Einheit rechnet um
        vm.einheit(MeasureUnit.GRAM)
        assertEquals("500", vm.e.menge)
        assertTrue(vm.zurueck())
        assertEquals("ein halbes Kilo Skyr", vm.e.suche)
        vm.suche("Skyr")
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single().id)
        assertEquals("150" to MeasureUnit.GRAM, vm.menge)
    }

    /** Stück mit dem geschätzten Gewicht (Regel 34); eine Packung mit ihrem Inhalt; ohne Umrechnung bleibt das Vorbelegte mit Hinweis. */
    @Test
    fun stueckPackungUndNichtRechenbares() = runTest {
        OffProdukte(db) { 1L }.merken(cola.copy(name = "Nudeln", basis = NutrientBasis.PER_100_G, packungsgroesse = "500 g"))
        zutat("z-nudeln", "Nudeln") { copy(barcode = cola.strichcode) }
        zutat("z-mais", "Mais")
        val vm = vm()
        vm.suche("zwei Becher Skyr")
        vm.zutatWaehlen("z-skyr")
        assertEquals("2" to MeasureUnit.PIECE, vm.menge)
        assertEquals("150", vm.e.stueckG)
        vm.zurueck()
        vm.suche("eine halbe Packung Nudeln")
        vm.zutatWaehlen("z-nudeln")
        assertEquals("250" to MeasureUnit.GRAM, vm.menge)
        vm.zurueck()
        vm.suche("2 Dosen Mais")
        vm.zutatWaehlen("z-mais")
        assertEquals("570" to MeasureUnit.GRAM, vm.menge)
        vm.zurueck()
        vm.suche("200 ml Skyr")
        vm.zutatWaehlen("z-skyr")
        assertEquals("100" to MeasureUnit.GRAM, vm.menge)
        assertEquals("200 ml", vm.e.mengeOffen)
        vm.zurueck()
        assertNull(vm.e.mengeOffen)
    }

    /** Ein BLS-Treffer ist gerade erst angelegt; der Satz bleibt für „Zurück“ in der Suche stehen. */
    @Test
    fun blsTreffer() = runTest {
        val vm = vm(bls = testBls("M711100	Frischkäse, Doppelrahmstufe	1400	8	3	3	30		"))
        vm.suche("30 g Frischkäse")
        vm.blsWaehlen(vm.zustand.value.bls.single()).join()
        assertEquals("30" to MeasureUnit.GRAM, vm.menge)
        vm.zurueck()
        assertEquals("30 g Frischkäse", vm.e.suche)
        vm.suche("300 ml Frischkäse")
        vm.zutatWaehlen(vm.zustand.value.zutaten.single().id)
        assertEquals("300 ml", vm.e.mengeOffen)
    }

    /** Produkt aus Open Food Facts: Milliliter und Liter, eine Dose aus dem Sechserpack; danach ebenso unter „Zuletzt“. */
    @Test
    fun produktAusOpenFoodFacts() = runTest {
        OffProdukte(db) { 1L }.merken(cola)
        val vm = vm()
        vm.suche("ein halber Liter Cola")
        vm.offWaehlen(vm.zustand.value.lebensmittel.single().off!!)
        assertEquals("500", vm.e.pMenge)
        vm.zurueck()
        vm.suche("eine Dose Cola")
        vm.offWaehlen(vm.zustand.value.lebensmittel.single().off!!)
        assertEquals("330", vm.e.pMenge)
        assertNotNull(vm.speichern())
        vm.oeffnen(heute, Mahlzeit.SNACK, auftrag = "b")
        vm.suche("zwei Dosen Cola")
        vm.zuletztWaehlen(vm.zustand.first { it.zuletzt.isNotEmpty() }.zuletzt.single().id)
        assertEquals("660", vm.e.pMenge)
        vm.zurueck()
        vm.suche("zwei Becher Cola")
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single().id)
        assertEquals("330" to "2 Stück", vm.e.pMenge to vm.e.mengeOffen)
    }

    /** Je 100 ml ohne Dichte hilft auch ein Gewicht je Stück nichts: lieber der Hinweis als ein gesperrtes „Eintragen“. */
    @Test
    fun stueckNurWennEsSichRechnenLaesst() = runTest {
        zutat("z-limo", "Limo") { copy(nutrientBasis = NutrientBasis.PER_100_ML) }
        val vm = vm()
        vm.suche("zwei Limo")
        vm.zutatWaehlen("z-limo")
        assertEquals("100" to MeasureUnit.MILLILITER, vm.menge)
        assertEquals("2 Stück", vm.e.mengeOffen)
        assertTrue(vm.speichernMoeglich.value)
    }

    /** Ein freier Eintrag mit Gramm rechnet auf die gesagte Menge um (Regel 39). */
    @Test
    fun freierEintragMitGrammRechnetUm() = runTest {
        tagebuch.frei(gestern, Mahlzeit.SNACK, "Kantinen-Lasagne", 600, BigDecimal("30"), null, BigDecimal("24"), mengeG = BigDecimal("400"))
        val vm = vm()
        vm.suche("300 Gramm Lasagne")
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single().id)
        assertEquals(listOf("300", "450", "22,5", "", "18"), vm.e.run { listOf(freiMenge, freiKcal, freiEiweiss, freiKh, freiFett) })
        assertNull(vm.e.mengeOffen)
    }

    /** Rezepte zählen in Portionen; Freies unter „Zuletzt“ ohne Gramm bleibt, wie es war. */
    @Test
    fun rezeptUndFreierEintrag() = runTest {
        tagebuch.frei(gestern, Mahlzeit.SNACK, "Cappuccino", 120, null, null, null)
        val vm = vm()
        vm.suche("anderthalb Portionen Reispfanne")
        vm.rezeptWaehlen(vm.zustand.value.rezepte.single().id)
        assertEquals("1,5" to null, vm.e.portionen to vm.e.mengeOffen)
        vm.zurueck()
        vm.suche("300 g Reispfanne")
        vm.rezeptWaehlen("r1")
        assertEquals("1" to "300 g", vm.e.portionen to vm.e.mengeOffen)
        vm.zurueck()
        vm.suche("ein Cappuccino")
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single().id)
        assertNull(vm.e.mengeOffen)
        vm.zurueck()
        vm.suche("zwei Cappuccino")
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single().id)
        assertEquals("120" to "2 Stück", vm.e.freiKcal to vm.e.mengeOffen)
    }

    /** Open Food Facts bekommt nur den Namen (Regel 46), die Lücken-Liste ebenso (Regel 45). */
    @Test
    fun onlineUndLueckenListeNurMitDemNamen() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val gefragt = mutableListOf<String>()
        val marken = Markensuche(
            object : ProduktSuche {
                override suspend fun suche(code: String) = ProduktSuche.Antwort.Unbekannt
                override suspend fun namen(text: String): ProduktSuche.NamenAntwort {
                    gefragt += text
                    return ProduktSuche.NamenAntwort.Gefunden(listOf(cola))
                }
            },
            { true },
            { 0L },
        )
        val vm = vm(marken = marken)
        vm.suche("330 ml Cola")
        vm.zustand.first { it.lebensmittel.any { l -> l.off != null } }
        assertEquals(listOf("cola"), gefragt)
        assertFalse(vm.zurueck())
        assertEquals(listOf("cola"), db.sucheOhneTrefferDao().alle().first().map { it.begriff })
    }

    /** Heißt der Treffer selbst so, ist die Zahl Teil des Namens; für andere Treffer gilt sie. */
    @Test
    fun zahlImEigenenNamenIstKeineMenge() = runTest {
        zutat("z-pizza", "Vier Käse Pizza")
        zutat("z-kaese", "Käse Pizza")
        val vm = vm()
        for (text in listOf("vier käse", "Vier Käse Pizza")) {
            vm.suche(text)
            vm.zutatWaehlen("z-pizza")
            assertEquals("100" to MeasureUnit.GRAM, vm.menge, text)
            vm.zurueck()
        }
        vm.zutatWaehlen("z-kaese")
        assertEquals("4" to MeasureUnit.PIECE, vm.menge)
        vm.zurueck()
        tagebuch.frei(gestern, Mahlzeit.SNACK, "Drei Gänge Menü", 900, null, null, null)
        vm.suche("Drei Gänge Menü")
        vm.zuletztWaehlen(vm.zustand.first { it.zuletzt.isNotEmpty() }.zuletzt.single().id)
        assertNull(vm.e.mengeOffen)
    }

    /** Eine Packungsgröße in ml hilft einer Zutat je 100 g ohne Dichte nicht: Dann zählt die übliche Dose. */
    @Test
    fun ueblicheDoseWennDieGroesseNichtPasst() = runTest {
        OffProdukte(db) { 1L }.merken(cola.copy(name = "Mais", basis = NutrientBasis.PER_100_G, packungsgroesse = "425 ml"))
        zutat("z-mais", "Mais") { copy(barcode = cola.strichcode) }
        val vm = vm()
        vm.suche("eine Dose Mais")
        vm.zutatWaehlen("z-mais")
        assertEquals("285" to MeasureUnit.GRAM, vm.menge)
    }

    /** „Gibt es schon › Nehmen“: Der Hinweis der Packung gilt nicht für die Zutat. */
    @Test
    fun hinweisEndetMitDerDublette() = runTest {
        val vm = vm()
        vm.suche("zwei Becher Skyr")
        vm.offWaehlen(cola.copy(name = "Skyr", basis = NutrientBasis.PER_100_G))
        assertEquals("2 Stück", vm.e.mengeOffen?.replace("Becher", "Stück"))
        vm.dubletteNehmen("z-skyr")
        assertNull(vm.e.mengeOffen)
    }

    @Test
    fun hinweisUeberstehtProzessende() = runTest {
        val h = SavedStateHandle()
        val vm = vm(h)
        vm.suche("200 ml Skyr")
        vm.zutatWaehlen("z-skyr")
        val neu = vm(h.nachProzessende())
        assertEquals("200 ml", neu.zustand.first { it.eingaben.zutatId != null }.eingaben.mengeOffen)
    }

    @Test
    fun mengeAlsText() {
        fun text(menge: String, einheit: MeasureUnit?, name: String, gesprochen: Boolean = false) =
            mengeText(GesagteMenge(BigDecimal(menge), einheit, name), gesprochen)
        assertEquals("200 g", text("200", MeasureUnit.GRAM, "Skyr"))
        assertEquals("0,5 l", text("0.5", MeasureUnit.LITER, "Milch"))
        assertEquals("2 Scheiben", text("2", MeasureUnit.PIECE, "Vollkornbrot"))
        assertEquals("1 Stück", text("1", MeasureUnit.PIECE, "Apfel"))
        assertEquals("0,5 Packungen", text("0.5", MeasureUnit.PACKAGE, "Nudeln"))
        assertEquals("1 Dose", text("1", MeasureUnit.CAN, "Cola"))
        assertEquals("2 Portionen", text("2", null, "Lasagne"))
        assertEquals("2 Esslöffel", text("2", MeasureUnit.TABLESPOON, "Öl", gesprochen = true))
        assertEquals("2 Scheiben", text("2", MeasureUnit.PIECE, "Brot", gesprochen = true))
    }
}
