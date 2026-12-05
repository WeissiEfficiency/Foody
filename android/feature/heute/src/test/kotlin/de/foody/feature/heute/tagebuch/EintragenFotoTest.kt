package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.erkennung.ErkennungStatus
import de.foody.core.erkennung.FotoGedaechtnis
import de.foody.core.erkennung.MahlzeitErkenner
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.nachProzessende
import de.foody.domain.FotoVorschlag
import de.foody.domain.Mahlzeit
import de.foody.domain.TagebuchArt
import de.foody.feature.heute.testBls
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.testErkennung
import de.foody.feature.heute.testGedaechtnis
import de.foody.feature.heute.testScan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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

/** Bestätigen nach einem Foto: Vorschlag füllt die freien Felder, Markierung, Prozessende, Abbrechen (Fake-Erkenner). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EintragenFotoTest {
    private val halter = ViewModelHalter()

    private val heute = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank

    private val vorschlag = FotoVorschlag("Leberkässemmel", 480, BigDecimal("18.5"), BigDecimal("40"), null, gramm = 200)
    private val erkannt = MahlzeitErkenner { ErkennungStatus.Erkannt(vorschlag, 20_000) }

    /** Wie die offene Seite: Im Test ist die App zu, der Zustand rechnet nur mit Zuseher. */
    private val zuseher = CoroutineScope(SupervisorJob() + Dispatchers.Main)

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

    private fun vm(
        h: SavedStateHandle = SavedStateHandle(),
        erkenner: MahlzeitErkenner = erkannt,
        modell: Boolean = true,
        gedaechtnis: FotoGedaechtnis = testGedaechtnis(),
    ) =
        halter.behalten(
            EintragenViewModel(h, HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), erkenner, testErkennung(modell), gedaechtnis, testBls(), ZutatenRepository(db) { 1L }),
        ).also { vm ->
            zuseher.launch { vm.zustand.collect {} }
            zuseher.launch { vm.speichernMoeglich.collect {} }
            zuseher.launch { vm.fotoKnopf.collect {} }
        }

    private val EintragenViewModel.e get() = zustand.value.eingaben

    @Test
    fun knopfNurMitModell() {
        assertEquals(false, vm(modell = false).fotoKnopf.value, "ohne Modell (Tablet) kein Knopf")
        assertEquals(true, vm().fotoKnopf.value)
    }

    @Test
    fun vorschlagErsetztDieFreienFelderUndLaesstSichEintragen() = runTest {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.MITTAGESSEN)
        vm.freiEintragen()
        vm.freiName("Brot")
        vm.freiFett("3")

        vm.fotoLauf.erkennen("content://foto")

        assertEquals("Leberkässemmel", vm.e.freiName)
        assertEquals("480", vm.e.freiKcal)
        assertEquals("18,5", vm.e.freiEiweiss)
        assertEquals("40", vm.e.freiKh)
        assertEquals("", vm.e.freiFett, "ohne Fett im Vorschlag bleibt das Feld leer")
        assertTrue(fotoHinweis(vm.e))
        assertTrue(vm.speichernMoeglich.value)

        val eintrag = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(TagebuchArt.FREI, eintrag.art)
        assertEquals("Leberkässemmel", eintrag.name)
        assertEquals(Mahlzeit.MITTAGESSEN.name, eintrag.mahlzeit)
    }

    @Test
    fun markiertBisZurAenderung() {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.fotoLauf.erkennen("content://foto")
        val foto = assertNotNull(vm.e.foto).angezeigt
        assertTrue(wieImFoto(vm.e.freiKcal, foto.kcal))
        assertFalse(wieImFoto(vm.e.freiFett, foto.fett), "leerer Wert wird nicht markiert")

        vm.freiKcal("520")
        assertFalse(wieImFoto(vm.e.freiKcal, foto.kcal))
        assertTrue(fotoHinweis(vm.e), "Name und Makros gleichen noch dem Foto")

        vm.freiName("Semmel")
        vm.freiEiweiss("")
        vm.freiKh("41")
        assertTrue(fotoHinweis(vm.e), "die geschätzte Menge ist noch zu prüfen")
        vm.freiMenge("210")
        assertFalse(fotoHinweis(vm.e), "alles geändert: kein Hinweis mehr")
    }

    @Test
    fun ohneVorschlagBleibenDieFelder() {
        val vm = vm(erkenner = { ErkennungStatus.Unlesbar })
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.freiName("Apfel")
        vm.fotoLauf.erkennen("content://foto")
        assertEquals("Apfel", vm.e.freiName)
        assertNull(vm.e.foto)
        assertNotNull(vm.fotoLauf.zustand.value.meldung)
    }

    @Test
    fun vorschlagUndMarkierungUeberstehenProzessende() {
        val h = SavedStateHandle()
        val vor = vm(h)
        vor.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        vor.freiEintragen()
        vor.fotoLauf.erkennen("content://foto")

        val nach = vm(h.nachProzessende(), erkenner = { error("nicht neu gestartet") })
        nach.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        assertEquals(vor.e.foto, nach.e.foto)
        assertEquals("Leberkässemmel", nach.e.freiName)
        assertTrue(fotoHinweis(nach.e))
    }

    @Test
    fun neueSeiteBrichtDieErkennungAb() {
        val vm = vm(erkenner = { awaitCancellation() })
        vm.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        vm.freiEintragen()
        vm.fotoLauf.erkennen("content://foto")
        assertTrue(vm.fotoLauf.zustand.value.laeuft)

        // Neuaufbau mit demselben Auftrag (Drehen) lässt sie laufen, eine neue Seite nicht
        vm.oeffnen(heute, Mahlzeit.SNACK, auftrag = "seite-1")
        assertTrue(vm.fotoLauf.zustand.value.laeuft)
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN, auftrag = "seite-2")
        assertFalse(vm.fotoLauf.zustand.value.laeuft)
        assertNull(vm.e.foto)
    }

    @Test
    fun mengeAusDemFotoRechnetNurUnveraenderteFelderUm() {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.fotoLauf.erkennen("content://foto")
        assertEquals("200", vm.e.freiMenge, "geschätzte Menge aus dem Foto")
        assertTrue(wieImFoto(vm.e.freiMenge, assertNotNull(vm.e.foto).angezeigt.menge))
        vm.freiKh("50")

        vm.freiMenge("280")
        assertEquals("672", vm.e.freiKcal, "480 × 280 / 200")
        assertEquals("25,9", vm.e.freiEiweiss, "18,5 × 1,4")
        assertEquals("50", vm.e.freiKh, "selbst getippt bleibt")
        assertEquals("Leberkässemmel", vm.e.freiName, "Name ändert die Menge nicht")
        assertTrue(wieImFoto(vm.e.freiKcal, assertNotNull(vm.e.foto).angezeigt.kcal), "neuer Wert bleibt markiert")
        assertFalse(wieImFoto(vm.e.freiMenge, assertNotNull(vm.e.foto).angezeigt.menge), "getippte Menge ist keine Schätzung")

        vm.freiMenge("")
        assertEquals("672", vm.e.freiKcal, "leere Menge rechnet nichts um")
        vm.freiMenge("140")
        assertEquals("336", vm.e.freiKcal)
        vm.freiMenge("200")
        assertEquals("480", vm.e.freiKcal)
    }

    @Test
    fun ohneGeschaetzteMengeRechnetNichtsUm() {
        val vm = vm(erkenner = { ErkennungStatus.Erkannt(vorschlag.copy(gramm = null), 20_000) })
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.fotoLauf.erkennen("content://foto")
        assertEquals("", vm.e.freiMenge)
        vm.freiMenge("400")
        assertEquals("480", vm.e.freiKcal)
        assertEquals("400", vm.e.freiMenge)
    }

    @Test
    fun gespeicherteKorrekturKommtBeimNaechstenMal() = runTest {
        val gedaechtnis = testGedaechtnis()
        val erstes = vm(gedaechtnis = gedaechtnis)
        erstes.oeffnen(heute, Mahlzeit.MITTAGESSEN)
        erstes.freiEintragen()
        erstes.fotoLauf.erkennen("content://foto")
        assertEquals(false, erstes.e.foto?.ausGedaechtnis)
        erstes.freiName("Leberkässemmel mit Senf")
        erstes.freiMenge("280")
        erstes.freiFett("30")
        assertNotNull(erstes.speichern())

        val zweites = vm(gedaechtnis = gedaechtnis)
        zweites.oeffnen(heute.plusDays(1), Mahlzeit.MITTAGESSEN)
        zweites.freiEintragen()
        zweites.fotoLauf.erkennen("content://foto")
        val stand = assertNotNull(zweites.e.foto)
        assertTrue(stand.ausGedaechtnis)
        assertEquals("Leberkässemmel mit Senf", zweites.e.freiName)
        assertEquals("672", zweites.e.freiKcal, "die gespeicherte Menge")
        assertEquals("280", zweites.e.freiMenge)
        assertEquals("30", zweites.e.freiFett)
        assertEquals("Leberkässemmel", stand.modell.name, "Schlüssel bleibt der Name des Modells")
    }

    @Test
    fun ohneFotoWirdNichtsGemerkt() = runTest {
        val gedaechtnis = testGedaechtnis()
        val vm = vm(gedaechtnis = gedaechtnis)
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.freiEintragen()
        vm.freiName("Leberkässemmel")
        vm.freiKcal("999")
        assertNotNull(vm.speichern())
        assertNull(gedaechtnis.nachschlagen("Leberkässemmel"))
    }
}
