package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.MahlzeitVorlageEntity
import de.foody.core.data.db.VorlagePosition
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.tagebuch.naehrwerte
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.testing.ViewModelHalter
import de.foody.core.testing.nachProzessende
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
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

    /** Regel 52: Ohne Suchtext stehen die Vorlagen der Mahlzeit oben; ein Tipp trägt alles ein und schließt die Seite. */
    @Test
    fun vorlageDerMahlzeitMitEinemTipp() = runTest {
        VorlagenRepository(db) { ++uhr }.ausMahlzeit(gestern, Mahlzeit.ABENDESSEN, "Wie immer")
        val vm = vm()
        val zu = mutableListOf<Unit>()
        zuseher.launch { vm.vorlagen.collect {} }
        zuseher.launch { vm.schliessen.collect { zu += it } }
        vm.oeffnen(heute, Mahlzeit.SNACK)
        assertEquals(emptyList(), vm.vorlagen.value, "nur die der gewählten Mahlzeit")
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN, auftrag = "b")
        assertEquals(listOf("Wie immer"), vm.vorlagen.value.map { it.name })
        vm.suche("Rei")
        assertEquals(emptyList(), vm.vorlagen.value, "beim Tippen nicht")
        vm.suche("")

        vm.vorlageEintragen(vm.vorlagen.value.single())
        vm.vorlageEintragen(vm.vorlagen.value.single())

        val neu = db.tagebuchDao().amTagEinmal(heute)
        assertEquals(listOf("Reispfanne"), neu.map { it.name }, "ein Doppeltipp trägt nichts doppelt ein")
        assertEquals(Mahlzeit.ABENDESSEN.name, neu.single().mahlzeit)
        assertEquals(1, zu.size)
    }

    /**
     * Regel 52: Trägt eine Vorlage nichts ein (ihre Zutat gibt es nicht mehr) oder gibt es sie nicht mehr, bleibt die
     * Seite offen, sagt warum und gibt den Tipp wieder frei.
     */
    @Test
    fun vorlageOhneEintragBleibtOffen() = runTest {
        db.mahlzeitVorlageDao().upsert(
            MahlzeitVorlageEntity(
                id = "v-weg", name = "Weg", mahlzeit = Mahlzeit.ABENDESSEN.name,
                positionen = listOf(VorlagePosition(art = "ZUTAT", name = "Gelöscht", zutatId = "z-weg", menge = "50", einheit = "GRAM")),
                createdAt = 1, updatedAt = 1,
            ),
        )
        val vm = vm()
        val zu = mutableListOf<Unit>()
        zuseher.launch { vm.vorlagen.collect {} }
        zuseher.launch { vm.schliessen.collect { zu += it } }
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN, auftrag = "a")
        val vorlage = vm.vorlagen.first { it.isNotEmpty() }.single()

        vm.vorlageEintragen(vorlage)
        assertEquals("„Weg“: nichts eingetragen, Lebensmittel fehlen oder lassen sich nicht rechnen", vm.vorlageMeldung.first { it != null })
        assertEquals(emptyList(), db.tagebuchDao().amTagEinmal(heute))

        // Wieder frei: Der nächste Tipp läuft, die Vorlage ist inzwischen gelöscht
        db.mahlzeitVorlageDao().loeschen("v-weg")
        vm.vorlageEintragen(vorlage)
        vm.vorlageMeldung.first { it == "Die Vorlage gibt es nicht mehr" }
        assertEquals(0, zu.size, "die Seite bleibt offen")
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN, auftrag = "b")
        assertEquals(null, vm.vorlageMeldung.value, "eine neue Seite vergisst die Meldung")
    }

    @Test
    fun ohneSuchtextDieJuengstenMitMenge() {
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        val z = vm.zustand.value.zuletzt
        assertEquals(listOf("Kaffee", "Reis", "Reispfanne"), z.map { it.name })
        assertEquals(listOf(null to 5, "250 g" to 896, "2 Portionen" to 1434), z.map { mengeText(it) to it.naehrwerte().kcal })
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
        assertEquals("120 g" to 300, mengeText(kuchen) to kuchen.naehrwerte().kcal)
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

    /**
     * Regel 38: Eine Packung unter „Zuletzt“ kommt als Packung zurück – mit Herkunft, Strichcode und allen festgehaltenen
     * Werten; eine andere Menge rechnet sie mit, ml bleiben ml.
     */
    @Test
    fun packungBleibtPackung() = runTest {
        val skyr = Packungswerte(
            "Skyr", NutrientBasis.PER_100_G,
            mapOf(Nutrient.ENERGY_KJ to BigDecimal("270"), Nutrient.PROTEIN_G to BigDecimal("11"), Nutrient.SALT_G to BigDecimal("0.1"), Nutrient.CALCIUM_MG to BigDecimal("150")),
            "4001234567890", Packungswerte.QUELLE_OFF,
        )
        tagebuch.ausPackung(gestern, Mahlzeit.SNACK, "Skyr", BigDecimal("150"), MeasureUnit.GRAM, skyr)
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.SNACK)
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.first { it.name == "Skyr" }.id)
        assertEquals(listOf(EintragenWeg.FREI, "150", "4001234567890"), listOf(vm.e.weg, vm.e.pMenge, vm.e.packung?.strichcode))
        assertEquals("65", vm.e.pKcal)
        vm.pMenge("300")
        val neu = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(NaehrwertHerkunft.OPEN_FOOD_FACTS, neu.herkunft)
        assertEquals("4001234567890", neu.herkunftCode)
        assertEquals(0, BigDecimal("0.3").compareTo(neu.salz))
        assertEquals(0, BigDecimal("450").compareTo(neu.zusatz.calcium))
        assertEquals(0, BigDecimal("300").compareTo(neu.menge))

        val saft = skyr.copy(name = "Saft", basis = NutrientBasis.PER_100_ML, strichcode = "4009999999999", quelle = NaehrwertHerkunft.FOTO_TEXT)
        tagebuch.ausPackung(gestern, Mahlzeit.SNACK, "Saft", BigDecimal("250"), MeasureUnit.MILLILITER, saft)
        val zweite = vm()
        zweite.oeffnen(heute, Mahlzeit.SNACK)
        zweite.zuletztWaehlen(zweite.zustand.value.zuletzt.first { it.name == "Saft" }.id)
        assertEquals(listOf(NutrientBasis.PER_100_ML, "250"), listOf(zweite.e.pBasis, zweite.e.pMenge))
        val saftNeu = assertNotNull(db.tagebuchDao().nachId(assertNotNull(zweite.speichern())))
        assertEquals(listOf(NaehrwertHerkunft.NAEHRWERTTABELLE, MeasureUnit.MILLILITER), listOf(saftNeu.herkunft, saftNeu.einheit))
    }

    /** Eine KI-Schätzung unter „Zuletzt“ bleibt beim erneuten Eintragen geschätzt. */
    @Test
    fun schaetzungBleibtGeschaetzt() = runTest {
        tagebuch.frei(gestern, Mahlzeit.ABENDESSEN, "Nudeln mit Soße", 650, BigDecimal("20"), BigDecimal("90"), BigDecimal("18"), geschaetzt = true)
        val vm = vm()
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN)
        vm.zuletztWaehlen(vm.zustand.value.zuletzt.first { it.name == "Nudeln mit Soße" }.id)
        val neu = assertNotNull(db.tagebuchDao().nachId(assertNotNull(vm.speichern())))
        assertEquals(listOf(true, NaehrwertHerkunft.KI_SCHAETZUNG), listOf(neu.geschaetzt, neu.herkunft))
    }
}
