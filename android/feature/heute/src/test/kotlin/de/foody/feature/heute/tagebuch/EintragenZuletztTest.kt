package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.nachProzessende
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.TagebuchArt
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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** „Zuletzt“ beim Erfassen (Regel 38). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EintragenZuletztTest {
    private val halter = ViewModelHalter()
    private val gestern = LocalDate.of(2026, 12, 4)
    private val heute = LocalDate.of(2026, 12, 5)
    private lateinit var db: FoodyDatenbank
    private lateinit var tagebuch: TagebuchRepository
    private val zuseher = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var uhr = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = testDatenbank()
        tagebuch = TagebuchRepository(db) { ++uhr }
        runBlocking {
            db.bestand()
            tagebuch.ausRezept(gestern, Mahlzeit.ABENDESSEN, "r1", BigDecimal("2"))
            tagebuch.ausZutat(gestern, Mahlzeit.MITTAGESSEN, "z-reis", BigDecimal("250"), MeasureUnit.GRAM)
            tagebuch.frei(gestern, Mahlzeit.FRUEHSTUECK, "Kaffee", 5, BigDecimal("0.25"), null, BigDecimal("0.04"), BigDecimal("1"))
        }
    }

    @After
    fun tearDown() {
        zuseher.cancel()
        halter.schliessen()
        db.close()
        Dispatchers.resetMain()
    }

    private fun vm(h: SavedStateHandle = SavedStateHandle()) = halter.behalten(
        EintragenViewModel(h, HeuteRepository(db, EmptyCoroutineContext), tagebuch, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L }),
    ).also { vm ->
        zuseher.launch { vm.zustand.collect {} }
        zuseher.launch { vm.speichernMoeglich.collect {} }
    }

    private val EintragenViewModel.e get() = zustand.value.eingaben

    @Test
    fun ohneSuchtextDieJuengstenMitMenge() {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        val z = vm.zustand.value.zuletzt
        assertEquals(listOf("Kaffee", "Reis", "Reispfanne"), z.map { it.name })
        assertEquals(listOf("5 kcal", "250 g · 896 kcal", "2 Portionen · 1434 kcal"), z.map(::zuletztInfo))
        vm.suche("Rei")
        assertEquals(listOf("Reis", "Reispfanne"), vm.zustand.value.zuletzt.map { it.name }, "beim Tippen nur Passendes")
        vm.suche("")
        assertEquals(3, vm.zustand.value.zuletzt.size)
    }

    @Test
    fun rezeptMitDenPortionenVomLetztenMal() = runTest {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single { it.art == TagebuchArt.REZEPT }.id)
        assertEquals(EintragenSchritt.BESTAETIGEN, vm.e.schritt)
        assertEquals(listOf(EintragenWeg.REZEPT, "r1", "2"), listOf(vm.e.weg, vm.e.rezeptId, vm.e.portionen))
        val neu = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(listOf(heute, Mahlzeit.SNACK.name), listOf(neu.datum, neu.mahlzeit), "Tag und Mahlzeit der Seite")
        assertEquals(0, BigDecimal("2").compareTo(neu.portionen))
    }

    @Test
    fun zutatMitMengeUndEinheit() {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single { it.art == TagebuchArt.ZUTAT }.id)
        assertEquals(listOf(EintragenWeg.ZUTAT, "z-reis", "250", MeasureUnit.GRAM), listOf(vm.e.weg, vm.e.zutatId, vm.e.menge, vm.e.einheit))
        assertEquals(896, vm.zustand.value.kcalDazu)
    }

    @Test
    fun freiMitNameUndWertenAufsZehntel() {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single { it.art == TagebuchArt.FREI }.id)
        assertEquals(EintragenWeg.FREI, vm.e.weg)
        assertEquals(listOf("Kaffee", "5", "0,3", "", "0", "1"), listOf(vm.e.freiName, vm.e.freiKcal, vm.e.freiEiweiss, vm.e.freiKh, vm.e.freiFett, vm.e.freiZucker))
        assertTrue(vm.speichernMoeglich.value)
    }

    /** Regel 39: Frei mit Menge zeigt sie, übernimmt sie und speichert sie wieder mit. */
    @Test
    fun freiMitMenge() = runTest {
        tagebuch.frei(gestern, Mahlzeit.SNACK, "Kuchen", 300, BigDecimal("6"), BigDecimal("40"), BigDecimal("12"), BigDecimal("20"), mengeG = BigDecimal("120"))
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        val kuchen = vm.zustand.value.zuletzt.first()
        assertEquals("120 g · 300 kcal", zuletztInfo(kuchen))
        vm.zuletztWaehlen(kuchen.id)
        assertEquals(listOf("Kuchen", "120", "300"), listOf(vm.e.freiName, vm.e.freiMenge, vm.e.freiKcal))
        val neu = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(0, BigDecimal("120").compareTo(neu.menge))
        assertEquals(MeasureUnit.GRAM, neu.einheit)
    }

    @Test
    fun wahlUeberstehtProzessende() {
        val h = SavedStateHandle()
        val vm = vm(h)
        vm.oeffnen(heute, Mahlzeit.SNACK, auftrag = "a")
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.single { it.art == TagebuchArt.ZUTAT }.id)
        val neu = vm(h.nachProzessende())
        neu.oeffnen(heute, Mahlzeit.SNACK, auftrag = "a")
        assertEquals(listOf(EintragenSchritt.BESTAETIGEN, "z-reis", "250"), listOf(neu.e.schritt, neu.e.zutatId, neu.e.menge))
    }
}
