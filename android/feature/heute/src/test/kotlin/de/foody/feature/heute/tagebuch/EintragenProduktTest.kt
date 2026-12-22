package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.EIGENE_ANGABE
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.data.zutaten.zahlText
import de.foody.core.erkennung.ErkennungStatus
import de.foody.core.erkennung.MahlzeitErkenner
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.nachProzessende
import de.foody.domain.FotoVorschlag
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NutrientBasis
import de.foody.domain.TagebuchArt
import de.foody.domain.ZutatArt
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

/** „Als Produkt anlegen“ nach Frei eintragen und nach einem Foto (Regel 37). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EintragenProduktTest {
    private val halter = ViewModelHalter()
    private val heute = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private val zuseher = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val erkannt = MahlzeitErkenner {
        ErkennungStatus.Erkannt(FotoVorschlag("Müsli mit Joghurt", 420, BigDecimal("14"), BigDecimal("58"), BigDecimal("13"), gramm = 250), 20_000)
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = testDatenbank()
    }

    @After
    fun tearDown() {
        zuseher.cancel()
        halter.schliessen()
        db.close()
        Dispatchers.resetMain()
    }

    private fun vm(h: SavedStateHandle = SavedStateHandle()) = halter.behalten(
        EintragenViewModel(h, HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), erkannt, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L }),
    ).also { vm ->
        zuseher.launch { vm.zustand.collect {} }
        zuseher.launch { vm.speichernMoeglich.collect {} }
    }

    private val EintragenViewModel.e get() = zustand.value.eingaben
    private val EintragenViewModel.knopf get() = assertNotNull(zustand.value.produkt)

    private fun EintragenViewModel.riegel() {
        freiName("MY-Müsli Riegel")
        freiMenge("40")
        freiKcal("180")
        freiEiweiss("4")
        freiKh("24")
        freiFett("7")
        freiZucker("9")
    }

    @Test
    fun freiAnlegenUndEintragen() = runTest {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.FRUEHSTUECK)
        vm.freiEintragen()
        assertEquals(ProduktKnopf("Als Produkt anlegen", aktiv = false, angelegt = false), vm.knopf)
        vm.riegel()
        vm.freiStueckG("40")
        assertTrue(vm.knopf.aktiv)

        vm.produktAnlegen().join()
        val z = db.zutatDao().alle().single()
        assertEquals("MY-Müsli Riegel", z.canonicalName)
        assertEquals(NutrientBasis.PER_100_G, z.nutrientBasis)
        assertEquals(0, BigDecimal("1882.8").compareTo(z.energyKj), "180 kcal in 40 g → 450 kcal je 100 g")
        assertEquals(listOf("10", "60", "17.5", "22.5", "40"), listOf(z.protein, z.carbs, z.fat, z.sugar, z.pieceWeightG).map { it?.stripTrailingZeros()?.toPlainString() })
        assertEquals(EIGENE_ANGABE, z.nutrientSource)
        assertEquals(ZutatArt.PRODUKT, z.art, "auch ohne Strichcode")
        assertEquals(ProduktKnopf("✓ Angelegt", aktiv = false, angelegt = true), vm.knopf)

        val eintrag = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(TagebuchArt.ZUTAT, eintrag.art)
        assertEquals(z.id, eintrag.zutatId)
        assertEquals(MeasureUnit.GRAM, eintrag.einheit)
        assertEquals(0, BigDecimal("40").compareTo(eintrag.menge))
        assertEquals(0, BigDecimal("753.12").compareTo(eintrag.energieKj), "wieder genau 180 kcal")
        assertEquals(0, BigDecimal("9").compareTo(eintrag.zucker))
    }

    /**
     * Das nächste Mal: Die Suche zeigt den Riegel oben unter „Zuletzt & oft“ (Regel 38); gewählt startet er mit der Menge
     * vom letzten Mal (Regel 47), hier 180 kcal.
     */
    @Test
    fun beimNaechstenMalEinStueck() = runTest {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.FRUEHSTUECK)
        vm.freiEintragen()
        vm.riegel()
        vm.freiStueckG("40")
        vm.produktAnlegen().join()
        assertNotNull(vm.speichern())

        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.suche("my-mü")
        val z = kotlinx.coroutines.withTimeout(5_000) { vm.zustand.first { it.zuletzt.isNotEmpty() } }
        val eintrag = z.zuletzt.single()
        assertEquals("MY-Müsli Riegel", eintrag.name)
        val riegel = assertNotNull(eintrag.zutatId)
        val vorher = listOf(eintrag.einheit, eintrag.menge?.let(::zahlText))
        wiederholenBis(vorher, { vm.zustand.value.eingaben.let { listOf(it.einheit, it.menge) } }) { vm.zutatWaehlen(riegel) }
        val gewaehlt = vm.zustand.first()
        assertEquals("40", gewaehlt.eingaben.stueckG)
        assertEquals(180, gewaehlt.kcalDazu)
    }

    @Test
    fun anlegenBrauchtMengeUndAlleWerte() {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.riegel()
        for (feld in listOf(vm::freiMenge, vm::freiEiweiss, vm::freiKh, vm::freiFett, vm::freiZucker)) {
            feld("")
            assertFalse(vm.knopf.aktiv)
            assertTrue(vm.speichernMoeglich.value, "Eintragen geht ohne")
            feld("1")
        }
        assertTrue(vm.knopf.aktiv)
        vm.freiMenge("0")
        assertFalse(vm.knopf.aktiv)
        assertFalse(vm.speichernMoeglich.value, "Menge 0 ist ungültig")
        vm.freiMenge("40")
        vm.freiStueckG("x")
        assertFalse(vm.knopf.aktiv)
        assertFalse(vm.speichernMoeglich.value)
    }

    @Test
    fun ohneAnlegenBleibtEsFrei() = runTest {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.riegel()
        val eintrag = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(TagebuchArt.FREI, eintrag.art)
        assertTrue(db.zutatDao().alle().isEmpty())
    }

    @Test
    fun nachFotoMitGeschaetzterMenge() = runTest {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.FRUEHSTUECK)
        vm.fotoGemacht("content://foto", null)
        assertEquals("250", vm.e.freiMenge)
        assertFalse(vm.knopf.aktiv, "Zucker fehlt noch")
        vm.freiZucker("22")
        vm.freiMenge("300")
        assertEquals("504", vm.e.freiKcal)
        vm.produktAnlegen().join()
        val z = db.zutatDao().alle().single()
        assertEquals("Müsli mit Joghurt", z.canonicalName)
        assertEquals(0, BigDecimal("168").compareTo(z.energyKj!!.divide(BigDecimal("4.184"))), "504 kcal in 300 g")
        assertEquals(0, BigDecimal("7.33").compareTo(z.sugar), "22 g in 300 g")
        assertNotNull(vm.speichern())
    }

    @Test
    fun aendernNachAnlegenSetztZurueck() = runTest {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.riegel()
        vm.produktAnlegen().join()
        assertNotNull(vm.e.produktId)
        vm.freiKcal("190")
        assertNull(vm.e.produktId)
        assertEquals("Produkt aktualisieren", vm.knopf.text)
    }

    @Test
    fun ueberstehtProzessende() {
        val h = SavedStateHandle()
        val vor = vm(h)
        vor.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        vor.freiEintragen()
        vor.riegel()
        vor.freiStueckG("40")
        runBlocking { vor.produktAnlegen().join() }
        val id = assertNotNull(vor.e.produktId)

        val nach = vm(h.nachProzessende())
        nach.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        assertEquals(listOf("40", "40", id), listOf(nach.e.freiMenge, nach.e.freiStueckG, nach.e.produktId))
    }
}
