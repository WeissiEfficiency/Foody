package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.designsystem.SolangeAppOffen
import de.foody.core.scan.ScanAusgang
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.nachProzessende
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NutrientBasis
import de.foody.domain.TagebuchArt
import de.foody.feature.heute.bestand
import de.foody.feature.heute.haferflocken
import de.foody.feature.heute.keinErkenner
import de.foody.feature.heute.testBls
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.testErkennung
import de.foody.feature.heute.testGedaechtnis
import de.foody.feature.heute.testScan
import de.foody.feature.heute.wiederholenBis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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

/** Bestätigen mit gescannter Packung: Übernahme, Prüfregeln, „Als Produkt anlegen“ und Speichern. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EintragenPackungTest {
    private val halter = ViewModelHalter()

    private val heute = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private lateinit var vm: EintragenViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = testDatenbank()
        vm = halter.behalten(EintragenViewModel(SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L })).sichtbar()
        vm.oeffnen(heute, Mahlzeit.FRUEHSTUECK)
    }

    @After
    fun tearDown() {
        zuseher.cancel()
        halter.schliessen()
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun katalogMit(name: String) = db.zutatDao().upsert(
        ZutatEntity(id = "z-$name", canonicalName = name, energyKj = BigDecimal("1000"), protein = BigDecimal("9"), createdAt = 1, updatedAt = 1),
    )

    private val e get() = vm.zustand.value.eingaben

    /** Wie die offene Seite: Im Test ist die App zu, der Zustand rechnet nur mit Zuseher ([SolangeAppOffen]). */
    private val zuseher = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private fun EintragenViewModel.sichtbar() = also { vm ->
        zuseher.launch { vm.zustand.collect {} }
        zuseher.launch { vm.speichernMoeglich.collect {} }
    }

    @Test
    fun ueberstehtProzessende() {
        // Foto aus dem Tagebuch: Während die Kamera offen ist, beendet Android die App (R-W7/D1)
        val h = SavedStateHandle()
        val vor = halter.behalten(EintragenViewModel(h, HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L })).sichtbar()
        vor.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        vor.packungUebernehmen(haferflocken())
        vor.pMenge("60")

        val nach = halter.behalten(EintragenViewModel(h.nachProzessende(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L })).sichtbar()
        // Die Seite baut sich mit demselben Auftrag wieder auf: Die Eingaben bleiben
        nach.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        val wieder = nach.zustand.value.eingaben
        assertEquals(EintragenWeg.FREI, wieder.weg)
        assertEquals(haferflocken(), wieder.packung)
        assertEquals("60", wieder.pMenge)
        assertEquals("Haferflocken", wieder.pName)
        assertTrue(nach.speichernMoeglich.value)
    }

    @Test
    fun uebernimmtPackung() {
        val p = haferflocken(name = "  Haferflocken   zart ")
        vm.packungUebernehmen(p)
        assertEquals(p, e.packung)
        assertEquals("Haferflocken zart", e.pName)
        assertEquals(STANDARD_MENGE, e.pMenge, "Regel 47: ohne letztes Mal 100")
        assertEquals(NutrientBasis.PER_100_G, e.pBasis)
        assertEquals("359", e.pKcal)
        assertEquals("13,5", e.pEiweiss)
        assertEquals("58,7", e.pKh)
        assertEquals("7", e.pFett)
    }

    /** Regel 57: Größen der Packung zum Antippen, aber nur in der Einheit ihrer Werte. */
    @Test
    fun packungsgroesseZumAntippen() {
        vm.packungUebernehmen(haferflocken().copy(packungsgroesse = "4 x 125 g"))
        val mengen = vm.zustand.value.packungsMengen
        assertEquals(listOf("1 von 4 · 125 g", "Packung · 500 g"), mengen.map { it.text })
        vm.packungsMenge(mengen.first())
        assertEquals("125", e.pMenge)
        vm.packungUebernehmen(haferflocken().copy(packungsgroesse = "1 l"))
        assertEquals(emptyList(), vm.zustand.value.packungsMengen)
    }

    /** Aus „Zuletzt“ kommt eine Packung ohne Größe zurück; dann hilft das gemerkte Produkt zum Strichcode. */
    @Test
    fun packungsgroesseNachStrichcode() {
        val zuletzt = haferflocken().copy(strichcode = "4001234567890", packungsgroesse = null)
        assertEquals(listOf("½ Packung · 250 g", "Packung · 500 g"), gescannteMengen(zuletzt, mapOf("4001234567890" to "500 g")).map { it.text })
        assertEquals(emptyList(), gescannteMengen(zuletzt, emptyMap()))
    }

    /** Ob eine Menge getippt ist, übersteht ein Prozessende: Danach passt sie sich der Einheit nicht plötzlich an. */
    @Test
    fun getippteMengeUeberstehtProzessende() {
        val h = SavedStateHandle()
        fun neu(s: SavedStateHandle) = halter.behalten(EintragenViewModel(s, HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L })).sichtbar()
        neu(h).run { oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1"); menge("2") }
        val nach = neu(h.nachProzessende())
        nach.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        nach.einheit(MeasureUnit.KILOGRAM)
        assertEquals("2", nach.zustand.value.eingaben.menge)
    }

    @Test
    fun ohneNameUndBasis() {
        vm.packungUebernehmen(haferflocken(name = null, basis = null))
        // V8 (Regel 48): Ohne Suchtext heißt sie nach dem Tag
        assertEquals("Packung vom 24.10.", e.pName)
        // Foto ohne Basis: Vorgabe g
        assertEquals(NutrientBasis.PER_100_G, e.pBasis)
        vm.pBasis(NutrientBasis.PER_100_ML)
        assertEquals(NutrientBasis.PER_100_ML, e.pBasis)
    }

    @Test
    fun nameGekuerzt() {
        vm.packungUebernehmen(haferflocken(name = "a".repeat(250)))
        assertEquals(200, e.pName.length)
    }

    private val knopf get() = assertNotNull(vm.zustand.value.produkt)

    @Test
    fun knopfNeuOderAktualisieren() = runTest {
        db.bestand()
        vm.packungUebernehmen(haferflocken(name = "MY-Müsli Riegel"))
        assertEquals("Als Produkt anlegen", knopf.text)
        katalogMit("Haferflocken")
        vm.pName("haferflocken")
        assertEquals("Produkt aktualisieren", knopf.text)
        // Nur gleicher Name ohne Groß/klein, keine Katalog-Schreibweise
        vm.pName("Haferflocken fein")
        assertEquals("Als Produkt anlegen", knopf.text)
    }

    @Test
    fun anlegenBrauchtAllePflichtfelder() = runTest {
        vm.packungUebernehmen(haferflocken())
        vm.pMenge("50")
        assertTrue(knopf.aktiv, "Scan bringt kcal, Makros und Zucker mit")
        for (feld in listOf(vm::pEiweiss, vm::pKh, vm::pFett, vm::pZucker)) {
            feld("")
            assertFalse(knopf.aktiv)
            assertTrue(vm.speichernMoeglich.first(), "Eintragen geht trotzdem")
            feld("1")
            assertTrue(knopf.aktiv)
        }
        vm.pMenge("")
        assertFalse(knopf.aktiv, "Menge fehlt")
        vm.pMenge("50")
        vm.pStueckG("0")
        assertFalse(knopf.aktiv, "Stückgewicht 0")
        vm.pStueckG("")
        assertTrue(knopf.aktiv, "Stückgewicht ist optional")
        assertEquals(ZUM_ANLEGEN_NOETIG, zumAnlegen(" "))
        assertNull(zumAnlegen("0"))
    }

    @Test
    fun anlegenUndEintragen() = runTest {
        vm.packungUebernehmen(haferflocken(name = "MY-Müsli Riegel"))
        vm.pMenge("50")
        vm.pKcal("360")
        vm.pEiweiss("14")
        vm.pZucker("21,5")
        vm.pStueckG("25")
        assertTrue(db.zutatDao().alle().isEmpty(), "erst der Knopf legt an")
        vm.produktAnlegen().join()
        val zutat = db.zutatDao().alle().single()
        assertEquals("MY-Müsli Riegel", zutat.canonicalName)
        assertEquals(zutat.id, e.produktId)
        assertEquals(ProduktKnopf("✓ Angelegt", aktiv = false, angelegt = true), knopf)
        // kcal geändert → umgerechnet (360 × 4,184); Eiweiß und Zucker aus den Feldern
        assertEquals(0, BigDecimal("1506.24").compareTo(zutat.energyKj))
        assertEquals(0, BigDecimal("14").compareTo(zutat.protein))
        assertEquals(0, BigDecimal("21.5").compareTo(zutat.sugar))
        assertEquals(0, BigDecimal("25").compareTo(zutat.pieceWeightG))
        assertEquals("4000000000000", zutat.barcode)
        assertEquals("Open Food Facts, von Hand geändert", zutat.nutrientSource)

        val eintrag = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(TagebuchArt.ZUTAT, eintrag.art)
        assertEquals(zutat.id, eintrag.zutatId)
        assertEquals(MeasureUnit.GRAM, eintrag.einheit)
        assertEquals(1, db.zutatDao().alle().size)
    }

    /** Unveränderte Werte aus Open Food Facts bleiben ohne Zusatz, auch anders getippt (Regel 42). */
    @Test
    fun anlegenUnveraendertOhneZusatz() = runTest {
        vm.packungUebernehmen(haferflocken(name = "MY-Müsli Riegel"))
        vm.pMenge("50")
        vm.pFett("7,0")
        vm.produktAnlegen().join()
        assertEquals("Open Food Facts", db.zutatDao().alle().single().nutrientSource)
    }

    @Test
    fun aendernNachAnlegenZeigtAktualisieren() = runTest {
        vm.packungUebernehmen(haferflocken())
        vm.pMenge("50")
        vm.produktAnlegen().join()
        vm.pMenge("50")
        assertNotNull(e.produktId, "gleicher Wert ändert nichts")
        vm.pZucker("3")
        assertNull(e.produktId)
        assertEquals(ProduktKnopf("Produkt aktualisieren", aktiv = true, angelegt = false), knopf)
        // Eintragen ohne erneutes Anlegen: frei mit den Feldern, das Produkt bleibt, wie es war
        val eintrag = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(TagebuchArt.FREI, eintrag.art)
        assertEquals(0, BigDecimal("1.5").compareTo(eintrag.zucker))
        assertEquals(0, BigDecimal("1.2").compareTo(db.zutatDao().alle().single().sugar))
    }

    @Test
    fun anlegenDoppeltippEinmal() = runTest {
        vm.packungUebernehmen(haferflocken())
        vm.pMenge("50")
        listOf(vm.produktAnlegen(), vm.produktAnlegen()).forEach { it.join() }
        assertEquals(1, db.zutatDao().alle().size)
    }

    @Test
    fun anlegenUeberstehtProzessende() {
        val h = SavedStateHandle()
        val vor = halter.behalten(EintragenViewModel(h, HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L })).sichtbar()
        vor.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        vor.packungUebernehmen(haferflocken())
        vor.pMenge("50")
        vor.pZucker("2")
        vor.pStueckG("30")
        kotlinx.coroutines.runBlocking { vor.produktAnlegen().join() }
        val id = assertNotNull(vor.zustand.value.eingaben.produktId)

        val nach = halter.behalten(EintragenViewModel(h.nachProzessende(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L })).sichtbar()
        nach.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        val wieder = nach.zustand.value.eingaben
        assertEquals(listOf("2", "30", id), listOf(wieder.pZucker, wieder.pStueckG, wieder.produktId))
    }

    @Test
    fun regeln() = runTest {
        vm.packungUebernehmen(haferflocken())
        vm.pMenge("100")
        assertTrue(vm.speichernMoeglich.first())
        vm.pKcal("")
        assertFalse(vm.speichernMoeglich.first(), "kcal fehlt")
        vm.pKcal("1001")
        assertFalse(vm.speichernMoeglich.first(), "kcal über 1.000")
        vm.pKcal("1000")
        assertTrue(vm.speichernMoeglich.first())
        vm.pEiweiss("101")
        assertFalse(vm.speichernMoeglich.first(), "Makro über 100")
        vm.pEiweiss("")
        assertTrue(vm.speichernMoeglich.first(), "Makro leer ist erlaubt")
        vm.pFett("-1")
        assertFalse(vm.speichernMoeglich.first(), "Makro negativ")
        vm.pFett("7")
        vm.pMenge("0")
        assertFalse(vm.speichernMoeglich.first(), "Menge 0")
        vm.pMenge("50")
        vm.pName("  ")
        assertFalse(vm.speichernMoeglich.first(), "Name fehlt")
        vm.pName("x".repeat(201))
        assertFalse(vm.speichernMoeglich.first(), "Name zu lang")
    }

    @Test
    fun speichernFreiOhneAnlegen() = runTest {
        vm.packungUebernehmen(haferflocken())
        vm.pMenge("200")
        val eintrag = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(TagebuchArt.FREI, eintrag.art)
        assertEquals("Haferflocken", eintrag.name)
        assertEquals(Mahlzeit.FRUEHSTUECK.name, eintrag.mahlzeit)
        // kcal unverändert → genauer kJ-Wert der Packung × 2
        assertEquals(0, BigDecimal("3004").compareTo(eintrag.energieKj))
        assertEquals(0, BigDecimal("27").compareTo(eintrag.eiweiss))
        assertTrue(db.zutatDao().alle().isEmpty())
    }

    @Test
    fun speichernMlBeiGewaehlterBasis() = runTest {
        vm.packungUebernehmen(haferflocken(name = "Milch", basis = null))
        vm.pBasis(NutrientBasis.PER_100_ML)
        vm.pMenge("200")
        vm.pStueckG("30")
        vm.produktAnlegen().join()
        val eintrag = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(MeasureUnit.MILLILITER, eintrag.einheit)
        val produkt = db.zutatDao().alle().single()
        assertEquals(NutrientBasis.PER_100_ML, produkt.nutrientBasis)
        assertNull(produkt.pieceWeightG, "Stück nur bei je 100 g")
    }

    @Test
    fun imKatalogWechseltZuZutat() = runTest {
        db.bestand()
        vm.imKatalog(ScanAusgang.ImKatalog("z-reis", "Reis", "4000000000000"))
        val z = vm.zustand.first()
        assertEquals(EintragenWeg.ZUTAT, z.eingaben.weg)
        assertEquals("z-reis", z.eingaben.zutatId)
        assertEquals("Reis", z.eingaben.suche)
        assertEquals(listOf("Reis"), z.zutaten.map { it.name })
        // Regel 47: Menge vorbelegt, Eintragen geht sofort
        assertEquals(STANDARD_MENGE, z.eingaben.menge)
        assertTrue(vm.speichernMoeglich.first { it })
    }

    @Test
    fun doppeltipp() = runTest {
        vm.packungUebernehmen(haferflocken())
        vm.pMenge("100")
        val ids = kotlinx.coroutines.coroutineScope {
            listOf(async { vm.speichern() }, async { vm.speichern() }).map { it.await() }
        }
        assertEquals(1, ids.filterNotNull().size)
        assertEquals(1, db.tagebuchDao().alle().size)
    }

    /**
     * Angelegte Produkte stehen beim nächsten Mal in der Suche wie andere Zutaten; einmal gegessen oben unter „Zuletzt &
     * oft“ (Regel 38), gewählt mit der Menge vom letzten Mal (Regel 47).
     */
    @Test
    fun angelegtesProduktBeimNaechstenMalInDerSuche() = runTest {
        vm.packungUebernehmen(haferflocken(name = "Corny Classic", basis = NutrientBasis.PER_100_ML))
        vm.pMenge("25")
        vm.produktAnlegen().join()
        assertNotNull(vm.speichern())
        val produkt = db.zutatDao().alle().single { it.barcode == "4000000000000" }

        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.suche("corn")
        val z = withTimeout(5_000) { vm.zustand.first { it.eingaben.suche == "corn" && it.zuletzt.isNotEmpty() } }
        assertEquals(listOf(produkt.id), z.zuletzt.map { it.zutatId })
        assertEquals(emptyList(), z.zutaten, "nicht doppelt")

        wiederholenBis("25", { e.menge }) { vm.zutatWaehlen(produkt.id) }
        assertEquals(EintragenSchritt.BESTAETIGEN, e.schritt)
        assertEquals(EintragenWeg.ZUTAT, e.weg)
        assertEquals(produkt.id, e.zutatId)
        assertEquals(MeasureUnit.MILLILITER, e.einheit)
    }

    /**
     * Regel 47 über den echten Scan: Erst kommt die leere Packung (je 100 g), dann Open Food Facts je 100 ml; die Menge
     * vom letzten Mal in ml kommt trotzdem.
     */
    @Test
    fun scanInMlMitMengeVomLetztenMal() = runTest {
        val saft = haferflocken(name = "Saft", basis = NutrientBasis.PER_100_ML)
        vm.packungUebernehmen(saft)
        vm.pMenge("330")
        assertNotNull(vm.speichern())
        val scanVm = halter.behalten(EintragenViewModel(SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(packung = saft), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L })).sichtbar()
        var n = 0
        wiederholenBis("330" to MeasureUnit.MILLILITER, { scanVm.zustand.value.eingaben.let { it.pMenge to packungsEinheit(it.pBasis) } }) {
            scanVm.oeffnen(heute, Mahlzeit.SNACK, auftrag = "scan-${n++}")
            scanVm.scanLauf.strichcode()
        }
    }

    /** V8 (Regel 48): Ohne Namen in der Packung schlägt der zuletzt gesuchte Text den Namen vor; einen getippten behält sie. */
    @Test
    fun nameAusDerSuche() {
        vm.suche("  Bergkäse   würzig ")
        vm.packungUebernehmen(haferflocken(name = null))
        assertEquals("Bergkäse würzig", e.pName)
        assertEquals(STANDARD_MENGE, e.pMenge)
        assertTrue(vm.speichernMoeglich.value, "ohne weitere Eingabe eintragbar")
        vm.pName("Emmentaler")
        vm.packungUebernehmen(haferflocken(name = null))
        assertEquals("Emmentaler", e.pName)
    }

    /** Regel 47: Eine Packung mit bekanntem Strichcode startet mit der Menge vom letzten Mal. */
    @Test
    fun packungMitMengeVomLetztenMal() = runTest {
        vm.packungUebernehmen(haferflocken())
        vm.pMenge("45")
        assertNotNull(vm.speichern())
        var n = 0
        wiederholenBis("45", { e.pMenge }) {
            vm.oeffnen(heute, Mahlzeit.SNACK, auftrag = "auftrag-${n++}")
            vm.packungUebernehmen(haferflocken())
        }
    }
}
