package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatErgebnis
import de.foody.core.data.zutaten.ZutatFeld
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.Mahlzeit
import de.foody.domain.NutrientBasis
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Werte prüfen (Regel 40) und was „Als Produkt anlegen“ fehlt. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EintragenPruefenTest {
    private val halter = ViewModelHalter()
    private val zuseher = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var db: FoodyDatenbank
    private lateinit var vm: EintragenViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = testDatenbank()
        vm = halter.behalten(
            EintragenViewModel(SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L }),
        )
        zuseher.launch { vm.zustand.collect {} }
        vm.oeffnen(LocalDate.of(2026, 12, 6), Mahlzeit.SNACK)
    }

    @After
    fun tearDown() {
        zuseher.cancel()
        halter.schliessen()
        db.close()
        Dispatchers.resetMain()
    }

    private val e get() = vm.zustand.value.eingaben

    /** Wie am 2026-12-06: Nährwerttabelle ohne Werte, getippt 300 kcal und 0,88 g Eiweiß je 100 g. */
    private fun shake(eiweiss: String) {
        vm.packungUebernehmen(Packungswerte(null, NutrientBasis.PER_100_G, emptyMap(), null, "Packung (Foto)"))
        vm.pName("Protein Shake")
        vm.pMenge("50")
        vm.pKcal("300")
        vm.pEiweiss(eiweiss)
        vm.pKh("0,2")
        vm.pFett("0,2")
    }

    @Test
    fun packungMitUnpassendenKcal() {
        shake("0,88")
        assertEquals(kcalHinweisText(6), werteHinweis(e))
        vm.pEiweiss("74")
        assertNull(werteHinweis(e), "74 g Eiweiß ergeben 300 kcal")
    }

    @Test
    fun packungMitMehrAlsHundertGramm() {
        shake("74")
        vm.pKcal("600")
        vm.pKh("40")
        assertEquals(UEBER_HUNDERT, werteHinweis(e))
    }

    @Test
    fun freiePrueftDieMenge() {
        vm.freiEintragen()
        vm.freiName("Kuchen")
        vm.freiKcal("400")
        vm.freiEiweiss("1")
        vm.freiKh("1")
        vm.freiFett("1")
        assertEquals(kcalHinweisText(17), werteHinweis(e))
        vm.freiFett("")
        assertNull(werteHinweis(e), "ohne alle Makros kein Hinweis")
    }

    @Test
    fun anlegenSagtWasFehlt() {
        shake("0,88")
        assertEquals("Zum Anlegen fehlt: Zucker", produktFehlt(e))
        vm.pZucker("0,1")
        assertNull(produktFehlt(e))
        assertTrue(vm.zustand.value.produkt?.aktiv == true)
        vm.pFett("")
        vm.pKh("")
        assertEquals("Zum Anlegen fehlt: Kohlenhydrate, Fett", produktFehlt(e))
    }

    @Test
    fun freiFehltDieMenge() {
        vm.freiEintragen()
        vm.freiName("Kuchen")
        vm.freiKcal("400")
        vm.freiEiweiss("5")
        vm.freiKh("50")
        vm.freiFett("20")
        vm.freiZucker("30")
        assertEquals("Zum Anlegen fehlt: Menge", produktFehlt(e))
    }

    @Test
    fun fehlerBeimAnlegenWirdGesagt() {
        assertNull(anlegenMeldung(ZutatErgebnis.Gespeichert("z1")))
        assertEquals("Nicht angelegt: Name fehlt", anlegenMeldung(ZutatErgebnis.Ungueltig(mapOf(ZutatFeld.NAME to "Name fehlt"))))
        assertEquals("Nicht angelegt", anlegenMeldung(ZutatErgebnis.NichtGefunden))
    }
}
