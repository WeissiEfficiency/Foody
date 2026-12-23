package de.foody.feature.einstellungen

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.testing.nachProzessende
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tagebuch als CSV-Tabelle (Regel 59): Zeitraum, Dateiname, Inhalt und Meldungen. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class TabelleTest {
    private lateinit var u: EinstellungenTestUmgebung
    private val dritter = LocalDate.of(2026, 10, 3)
    private val zehnter = LocalDate.of(2026, 10, 10)
    private val zwanzigster = LocalDate.of(2026, 10, 20)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        u = EinstellungenTestUmgebung()
    }

    @After
    fun tearDown() {
        u.schliessen()
        Dispatchers.resetMain()
    }

    private fun eintrag(id: String, tag: LocalDate, name: String = id) = TagebuchEintragEntity(
        id = id, datum = tag, mahlzeit = "FRUEHSTUECK", art = TagebuchArt.FREI, name = name, menge = BigDecimal("200"), einheit = MeasureUnit.GRAM,
        energieKj = BigDecimal("545"), eiweiss = BigDecimal("22.5"), herkunft = NaehrwertHerkunft.OPEN_FOOD_FACTS, createdAt = 1, updatedAt = 1,
    )

    private fun speichern(vararg e: TagebuchEintragEntity) = runBlocking { e.forEach { u.db.tagebuchDao().upsert(it) } }

    private fun warte(bedingung: () -> Boolean) = runBlocking {
        withContext(Dispatchers.Default) { withTimeout(10_000) { while (!bedingung()) delay(10) } }
    }

    private fun datei(name: String) = File(u.kontext.cacheDir, name).also { it.delete() }

    /** Schreibt die Tabelle nach [ziel] und gibt die Meldung zurück. */
    private fun EinstellungenViewModel.schreiben(ziel: File): String = runBlocking {
        tabelleErstellen(Uri.fromFile(ziel))
        withContext(Dispatchers.Default) { withTimeout(10_000) { meldungen.first() } }
    }

    private fun zeilen(f: File) = f.readText().removePrefix("\uFEFF").removeSuffix("\r\n").split("\r\n")

    @Test
    fun ohneWahlDasGanzeTagebuch() {
        speichern(eintrag("Brot", dritter), eintrag("Apfel", zehnter), eintrag("Skyr", zwanzigster))
        val vm = u.vm()
        warte { vm.zustand.value.tabelle == TabelleZustand(dritter, zwanzigster, 3, gewaehlt = false) }
        assertEquals("foody-tagebuch-2026-10-03-bis-2026-10-20.csv", vm.tabelleDateiname())
        val ziel = datei("alles.csv")
        assertEquals("Tabelle gespeichert: 3 Einträge", vm.schreiben(ziel))
        assertEquals(listOf("Brot", "Apfel", "Skyr"), zeilen(ziel).drop(1).map { it.split(";")[2] })
    }

    @Test
    fun gewaehlterZeitraumUeberstehtProzessende() {
        speichern(eintrag("Brot", dritter), eintrag("Apfel", zehnter), eintrag("Skyr", zwanzigster))
        val saved = SavedStateHandle()
        val vm = u.vm(saved = saved)
        warte { vm.zustand.value.tabelle.eintraege == 3 }
        vm.tabelleVonSetzen(zehnter)
        vm.tabelleBisSetzen(zehnter)
        // Der Dateidialog ist eine fremde App: Foody kann dabei beendet werden
        val danach = u.vm(saved = saved.nachProzessende())
        val ziel = datei("teil.csv")
        assertEquals("Tabelle gespeichert: 1 Eintrag", danach.schreiben(ziel))
        assertEquals("Apfel", zeilen(ziel)[1].split(";")[2])
        warte { danach.zustand.value.tabelle == TabelleZustand(zehnter, zehnter, 1, gewaehlt = true) }
        danach.tabelleAlles()
        warte { danach.zustand.value.tabelle == TabelleZustand(dritter, zwanzigster, 3, gewaehlt = false) }
    }

    @Test
    fun vertauschterZeitraumRuecktMit() {
        speichern(eintrag("Brot", dritter), eintrag("Skyr", zwanzigster))
        val vm = u.vm()
        warte { vm.zustand.value.tabelle.eintraege == 2 }
        vm.tabelleBisSetzen(dritter)
        warte { vm.zustand.value.tabelle.bis == dritter }
        vm.tabelleVonSetzen(zehnter)
        warte { vm.zustand.value.tabelle == TabelleZustand(zehnter, zehnter, 0, gewaehlt = true) }
        vm.tabelleBisSetzen(dritter)
        warte { vm.zustand.value.tabelle == TabelleZustand(dritter, dritter, 1, gewaehlt = true) }
    }

    @Test
    fun leeresTagebuch() {
        val vm = u.vm()
        warte { vm.zustand.value.zutaten != null }
        assertEquals(TabelleZustand(), vm.zustand.value.tabelle)
    }

    @Test
    fun kuerzereTabelleUeberschreibtDieAlteGanz() {
        speichern(eintrag("Brot", dritter))
        val vm = u.vm()
        val ziel = datei("alt.csv").apply { writeText("alt;".repeat(5_000)) }
        vm.schreiben(ziel)
        assertFalse(ziel.readText().contains("alt;"))
        assertEquals(2, zeilen(ziel).size)
    }

    @Test
    fun fehlerHinterlaesstKeineDatei() {
        val vm = u.vm()
        val ziel = File(u.kontext.cacheDir, "gibt-es-nicht/tabelle.csv")
        assertTrue(vm.schreiben(ziel).startsWith("Tabelle nicht gespeichert"))
        assertFalse(ziel.exists())
    }

    @Test
    fun woerterUndEinheiten() {
        val rezept = eintrag("a", dritter, "Suppe").copy(art = TagebuchArt.REZEPT, portionen = BigDecimal("1.50"), menge = null, einheit = null, herkunft = null)
        val ei = eintrag("b", dritter, "Ei").copy(mahlzeit = "Mitternacht", menge = BigDecimal("2"), einheit = MeasureUnit.PIECE, geschaetzt = true)
        val (kopf, suppe, eier) = tabelleText(listOf(rezept, ei)).removePrefix("\uFEFF").split("\r\n").map { it.split(";") }
        assertEquals(listOf("Energie (kcal)", "Energie (kJ)", "Eiweiß (g)"), kopf.subList(5, 8))
        assertTrue("Vitamin B12 (µg)" in kopf && "Eisen (mg)" in kopf, kopf.toString())
        assertEquals(6 + Nutrient.entries.size + 3, kopf.size)
        assertEquals(listOf("03.10.2026", "Frühstück", "Suppe", "1,5", "Portionen", "130", "545", "22,5"), suppe.take(8))
        assertEquals(listOf("", "nein"), suppe.takeLast(2))
        // Unbekannte Mahlzeit (neuere App) gilt als Snack, wie im Tagebuch
        assertEquals(listOf("Snack", "Ei", "2", "Stück"), eier.subList(1, 5))
        assertEquals(listOf("Open Food Facts", "ja"), eier.takeLast(2))
    }
}
