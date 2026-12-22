package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.GESAETTIGTE_UEBER_FETT
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.UEBER_HUNDERT
import de.foody.core.data.zutaten.ZUCKER_UEBER_KH
import de.foody.core.data.zutaten.ZutatErgebnis
import de.foody.core.data.zutaten.ZutatFeld
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.data.zutaten.kcalHinweisText
import de.foody.core.data.zutaten.salzHinweisText
import de.foody.core.data.zutaten.ueberMengeText
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Werte prüfen (Regel 40, V9), „Gibt es schon“ und was „Als Produkt anlegen“ fehlt. */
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
        assertEquals(listOf(kcalHinweisText(6)), werteHinweise(e))
        vm.pEiweiss("74")
        assertEquals(emptyList(), werteHinweise(e), "74 g Eiweiß ergeben 300 kcal")
    }

    @Test
    fun packungMitMehrAlsHundertGramm() {
        shake("74")
        vm.pKcal("600")
        vm.pKh("40")
        // 74 + 40 + 0,2 g; 296 + 160 + 1,8 = 458 kcal statt 600
        assertEquals(listOf(UEBER_HUNDERT, kcalHinweisText(458)), werteHinweise(e))
    }

    /** V9: schon 15 % daneben zählen (vorher 35 % und mehr als 30 kcal). */
    @Test
    fun fuenfzehnProzentDaneben() {
        shake("10")
        vm.pKcal("400")
        vm.pKh("60")
        vm.pFett("5")
        assertEquals(listOf(kcalHinweisText(325)), werteHinweise(e))
    }

    /** V9: Was die Packung über die Felder hinaus mitbringt, zählt mit – Ballaststoffe, Alkohol, Teil im Ganzen, Natrium. */
    @Test
    fun packungMitIhrenWeiterenWerten() {
        fun bier(vararg mehr: Pair<Nutrient, String>) = vm.packungUebernehmen(
            Packungswerte(
                "Bier", NutrientBasis.PER_100_ML,
                mapOf(
                    Nutrient.ENERGY_KJ to BigDecimal("180"), Nutrient.PROTEIN_G to BigDecimal("0.5"), Nutrient.CARBS_G to BigDecimal("3.6"),
                    Nutrient.FAT_G to BigDecimal("0"), Nutrient.SUGAR_G to BigDecimal("0.1"),
                ) + mehr.associate { (n, w) -> n to BigDecimal(w) },
                "4000000000001", Packungswerte.QUELLE_OFF,
            ),
        )
        bier()
        assertEquals(listOf(kcalHinweisText(16)), werteHinweise(e), "ohne Alkohol passen 43 kcal nicht")
        bier(Nutrient.ALCOHOL_G to "3.9")
        assertEquals(emptyList(), werteHinweise(e))
        bier(Nutrient.ALCOHOL_G to "3.9", Nutrient.SATURATED_FAT_G to "0.1", Nutrient.SALT_G to "0.01", Nutrient.SODIUM_MG to "200")
        assertEquals(listOf(GESAETTIGTE_UEBER_FETT, salzHinweisText(BigDecimal("0.5"))), werteHinweise(e))
        vm.pZucker("4")
        assertEquals(ZUCKER_UEBER_KH, werteHinweise(e)[0])
    }

    @Test
    fun freiePrueftDieMenge() {
        vm.freiEintragen()
        vm.freiName("Kuchen")
        vm.freiKcal("400")
        vm.freiEiweiss("1")
        vm.freiKh("1")
        vm.freiFett("1")
        assertEquals(listOf(kcalHinweisText(17)), werteHinweise(e))
        vm.freiFett("")
        assertEquals(emptyList(), werteHinweise(e), "ohne alle Makros kein kcal-Hinweis")
        // Frei gelten die Werte für die Menge: 3 g Nährstoffe in 2 g
        vm.freiKcal("20")
        vm.freiFett("1")
        vm.freiMenge("2")
        assertEquals(listOf(ueberMengeText(BigDecimal(2))), werteHinweise(e))
    }

    @Test
    fun katalogWirdNichtGeprueft() {
        vm.zutatWaehlen("gibt-es-nicht")
        assertNull(pruefwerte(e))
        assertEquals(emptyList(), werteHinweise(e))
    }

    private suspend fun imKatalog(id: String, name: String, code: String? = null, stueck: String? = null) = db.zutatDao().upsert(
        ZutatEntity(
            id = id, canonicalName = name, nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("300"), protein = BigDecimal("11"),
            carbs = BigDecimal("4"), fat = BigDecimal("0.2"), barcode = code, pieceWeightG = stueck?.let(::BigDecimal), createdAt = 1, updatedAt = 1,
        ),
    )

    /** V9 „Keine Dubletten“: sehr ähnlicher Name bzw. gleicher Strichcode schlägt die vorhandene Zutat vor. */
    @Test
    fun gibtEsSchon() = runTest {
        imKatalog("skyr", "Skyr natur")
        imKatalog("quark", "Magerquark", code = "4001234567890")
        shake("10")
        wiederholenBis("skyr", { vm.zustand.value.dublette?.id }) { vm.pName("Skyr Natur 0,2 %") }
        vm.pName("Packung vom 6.12.")
        assertNull(vm.zustand.value.dublette, "ein Name aus dem Datum sagt nichts")
        wiederholenBis(ZutatKurz("quark", "Magerquark"), { vm.zustand.value.dublette }) {
            vm.packungUebernehmen(Packungswerte(null, NutrientBasis.PER_100_G, emptyMap(), "4001234567890", "Packung (Foto)"))
        }
    }

    /** Eine nur vorbelegte Menge der Packung zählt nicht: Die Zutat startet wie gewählt (Regel 47, hier 1 Stück). */
    @Test
    fun dubletteNehmenOhneGetippteMenge() = runTest {
        imKatalog("eier", "Bio Eier Freiland", stueck = "52")
        vm.packungUebernehmen(Packungswerte("Bio Eier Freiland 10er", NutrientBasis.PER_100_G, emptyMap(), null, Packungswerte.QUELLE_OFF))
        assertEquals("100", e.pMenge)
        wiederholenBis("eier", { vm.zustand.value.dublette?.id }) {}
        vm.dubletteNehmen("eier")
        assertEquals(MeasureUnit.PIECE, e.einheit)
        assertEquals("1", e.menge)
    }

    /** Je 100 ml wiegt Sirup mehr als 100 g: kein Gewichtsvergleich. */
    @Test
    fun je100mlOhneGewicht() {
        shake("30")
        vm.pKcal("440")
        vm.pKh("80")
        vm.pFett("0")
        assertEquals(listOf(UEBER_HUNDERT), werteHinweise(e))
        vm.pBasis(NutrientBasis.PER_100_ML)
        assertEquals(emptyList(), werteHinweise(e))
    }

    /** „Nehmen“ wechselt zur vorhandenen Zutat; die getippte Menge bleibt, wenn sie sich in deren Einheit rechnet. */
    @Test
    fun dubletteNehmenBehaeltDieMenge() = runTest {
        imKatalog("skyr", "Skyr natur")
        shake("10")
        vm.pName("Skyr Natur")
        vm.pMenge("150")
        wiederholenBis("skyr", { vm.zustand.value.dublette?.id }) {}
        vm.dubletteNehmen("skyr")
        assertEquals(EintragenWeg.ZUTAT, e.weg)
        assertEquals("skyr", e.zutatId)
        assertEquals("150", e.menge)
        assertEquals(MeasureUnit.GRAM, e.einheit)
        assertNull(e.packung)
        assertNull(vm.zustand.value.dublette)
    }

    /** Regel 57: Eine angetippte Packungsgröße bleibt vorbelegt; aus 450 g werden beim Wechsel auf Stück nicht 450 Stück. */
    @Test
    fun dubletteNehmenMitAngetippterPackung() = runTest {
        imKatalog("skyr", "Skyr natur")
        vm.packungUebernehmen(
            Packungswerte("Skyr Natur", NutrientBasis.PER_100_G, emptyMap(), "4001234567899", Packungswerte.QUELLE_OFF, packungsgroesse = "450 g"),
        )
        vm.packungsMenge(vm.zustand.value.packungsMengen.last())
        wiederholenBis("skyr", { vm.zustand.value.dublette?.id }) {}
        vm.dubletteNehmen("skyr")
        assertEquals("450", e.menge)
        vm.einheit(MeasureUnit.PIECE)
        assertEquals("1", e.menge)
    }

    /** „Nehmen“ hängt den Strichcode der Packung an die Zutat: Der nächste Scan findet sie im Katalog. */
    @Test
    fun dubletteNehmenHaengtStrichcodeAn() = runTest {
        imKatalog("skyr", "Skyr natur")
        vm.packungUebernehmen(Packungswerte("Skyr Natur", NutrientBasis.PER_100_G, emptyMap(), "4001234567899", Packungswerte.QUELLE_OFF))
        vm.pMenge("150")
        wiederholenBis("skyr", { vm.zustand.value.dublette?.id }) {}
        vm.dubletteNehmen("skyr")
        assertNotNull(vm.speichern())
        assertEquals("4001234567899", db.zutatDao().nachId("skyr")?.barcode)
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
