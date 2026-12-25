package de.foody.feature.heute.tagebuch

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.profil.ProfilRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.nachProzessende
import de.foody.domain.Altersgruppe
import de.foody.domain.Geschlecht
import de.foody.domain.Mahlzeit
import de.foody.domain.Nutrient
import de.foody.domain.TagArt
import de.foody.feature.heute.Zeitgeber
import de.foody.feature.heute.testDatenbank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Wochenüberblick (Regel 55): Blättern, Prozessende, und Einträge, Ziel und Profil wirken sofort. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class WochenueberblickViewModelTest {
    private val halter = ViewModelHalter()
    private lateinit var db: FoodyDatenbank
    private lateinit var tagebuch: TagebuchRepository
    private lateinit var profil: ProfilRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = testDatenbank()
        tagebuch = TagebuchRepository(db) { 1L }
        profil = ProfilRepository(db) { 1L }
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
        Dispatchers.resetMain()
    }

    private val zeit = MutableStateFlow(BEISPIEL_FREITAG.atTime(12, 0))

    private fun vm(h: SavedStateHandle = SavedStateHandle()): WochenueberblickViewModel =
        halter.behalten(WochenueberblickViewModel(h, tagebuch, TageszielSpeicher(RuntimeEnvironment.getApplication()), profil, Zeitgeber { zeit }))
            .also { halter.zusehen(it.zustand) }

    private suspend fun essen(tag: LocalDate, kcal: Int) =
        tagebuch.frei(tag, Mahlzeit.SNACK, "Brot", kcal, BigDecimal("10"), null, null)

    @Test
    fun oeffnetMitDerWocheDesTags() = runTest {
        essen(BEISPIEL_MONTAG, 500)
        essen(BEISPIEL_MONTAG.minusDays(1), 900)
        val vm = vm()
        assertNull(vm.zustand.value)
        vm.oeffnen(BEISPIEL_MONTAG.plusDays(2))
        val z = vm.zustand.value!!
        assertEquals(BEISPIEL_MONTAG, z.ueberblick.montag)
        assertEquals(500, z.ueberblick.kcalProTag)
        assertFalse(z.weiter, "die laufende Woche ist die letzte")
    }

    @Test
    fun blaetternNieInDieZukunft() = runTest {
        essen(BEISPIEL_MONTAG.minusDays(1), 900)
        val vm = vm()
        vm.oeffnen(BEISPIEL_FREITAG)
        vm.blaettern(-1)
        assertEquals(BEISPIEL_MONTAG.minusWeeks(1), vm.zustand.value!!.ueberblick.montag)
        assertEquals(900, vm.zustand.value!!.ueberblick.kcalProTag)
        assertTrue(vm.zustand.value!!.weiter)
        vm.blaettern(1)
        vm.blaettern(1)
        assertEquals(BEISPIEL_MONTAG, vm.zustand.value!!.ueberblick.montag)
        // Auch ein Tag in der nächsten Woche (im Tagebuch erlaubt) öffnet die laufende
        val spaeter = vm()
        spaeter.oeffnen(BEISPIEL_FREITAG.plusDays(5))
        assertEquals(BEISPIEL_MONTAG, spaeter.zustand.value!!.ueberblick.montag)
    }

    /** Zwei schnelle Tipps zählen beide, auch wenn die Woche dazwischen noch nicht geladen ist. */
    @Test
    fun zweimalBlaettern() = runTest {
        val vm = vm()
        vm.oeffnen(BEISPIEL_FREITAG)
        vm.blaettern(-1)
        vm.blaettern(-1)
        assertEquals(BEISPIEL_MONTAG.minusWeeks(2), vm.zustand.value!!.ueberblick.montag)
    }

    /** Um Mitternacht wird aus „kommt noch“ der heutige Tag, auch ohne dass sich Einträge ändern. */
    @Test
    fun heuteWechseltUmMitternacht() = runTest {
        zeit.value = BEISPIEL_FREITAG.atTime(23, 59)
        essen(BEISPIEL_FREITAG, 500)
        essen(BEISPIEL_FREITAG.plusDays(1), 700)
        val vm = vm()
        vm.oeffnen(BEISPIEL_FREITAG)
        assertEquals(1, vm.zustand.value!!.ueberblick.tageMitEintraegen)
        zeit.value = BEISPIEL_FREITAG.plusDays(1).atTime(0, 0)
        val z = vm.zustand.value!!
        assertEquals(BEISPIEL_FREITAG.plusDays(1), z.heute)
        assertEquals(TagArt.EINTRAEGE, z.ueberblick.tage[5].art)
        assertEquals(600, z.ueberblick.kcalProTag)
    }

    /** Von Sonntag auf Montag bleibt die gezeigte Woche stehen, ist aber nicht mehr die laufende: Vorblättern geht. */
    @Test
    fun sonntagAufMontag() = runTest {
        val sonntag = BEISPIEL_MONTAG.plusDays(6)
        zeit.value = sonntag.atTime(23, 59)
        val vm = vm()
        vm.oeffnen(sonntag)
        assertFalse(vm.zustand.value!!.weiter)
        zeit.value = sonntag.plusDays(1).atTime(0, 0)
        assertEquals(BEISPIEL_MONTAG, vm.zustand.value!!.ueberblick.montag)
        assertTrue(vm.zustand.value!!.weiter)
        vm.blaettern(1)
        assertEquals(BEISPIEL_MONTAG.plusWeeks(1), vm.zustand.value!!.ueberblick.montag)
        assertFalse(vm.zustand.value!!.weiter)
    }

    /** Nach Drehen oder Prozessende öffnet die Seite erneut mit der Woche der Route; die geblätterte bleibt. */
    @Test
    fun geblaetterteWocheUeberstehtProzessende() = runTest {
        val h = SavedStateHandle(mapOf("montag" to "$BEISPIEL_MONTAG"))
        vm(h).apply {
            oeffnen(BEISPIEL_MONTAG)
            blaettern(-2)
        }
        val neu = vm(h.nachProzessende())
        neu.oeffnen(BEISPIEL_MONTAG)
        assertEquals(BEISPIEL_MONTAG.minusWeeks(2), neu.zustand.value!!.ueberblick.montag)
    }

    /** Jeder Tag behält das Ziel, das damals galt (Regel 61): vor dem ersten aus Sanitas das eigene. */
    @Test
    fun zieleJeTagAusSanitas() = runTest {
        RuntimeEnvironment.getApplication().getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE).edit()
            .putInt(Einstellungsschluessel.TAGESZIEL, 1800).putBoolean(Einstellungsschluessel.TAGESZIEL_AUS_SANITAS, true)
            .putString(Einstellungsschluessel.SANITAS_ZIELE, "${BEISPIEL_MONTAG.plusDays(2)}=2100").commit()
        val vm = vm()
        vm.oeffnen(BEISPIEL_MONTAG)
        val z = vm.zustand.value!!
        assertEquals(listOf(1800, 1800, 2100, 2100, 2100, 2100, 2100), z.ueberblick.tage.map { z.ziele.am(it.datum) })
    }

    @Test
    fun profilUndEintraegeWirkenSofort() = runTest {
        val vm = vm()
        vm.oeffnen(BEISPIEL_MONTAG)
        assertTrue(vm.zustand.value!!.ueberblick.werte.isEmpty())
        essen(BEISPIEL_MONTAG, 500)
        assertEquals(500, vm.zustand.value!!.ueberblick.kcalProTag)
        assertFalse(vm.zustand.value!!.ueberblick.verglichen)
        profil.geschlechtSetzen(Geschlecht.FRAU)
        assertFalse(vm.zustand.value!!.ueberblick.verglichen, "das Alter fehlt noch")
        profil.altersgruppeSetzen(Altersgruppe.AB_65)
        val w = vm.zustand.value!!.ueberblick
        assertTrue(w.verglichen)
        assertEquals(0, BigDecimal(14).compareTo(w.werte.getValue(Nutrient.IRON_MG).referenz!!.menge))
    }
}
