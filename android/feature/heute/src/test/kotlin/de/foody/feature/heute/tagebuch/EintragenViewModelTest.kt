package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.TagebuchArt
import de.foody.feature.heute.bestand
import de.foody.feature.heute.keinErkenner
import de.foody.feature.heute.planen
import de.foody.feature.heute.testBls
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.testErkennung
import de.foody.feature.heute.testGedaechtnis
import de.foody.feature.heute.testScan
import de.foody.feature.heute.wiederholenBis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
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
import java.time.LocalTime
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EintragenViewModelTest {
    private val halter = ViewModelHalter()

    private val heute = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private lateinit var vm: EintragenViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = testDatenbank()
        vm = halter.behalten(EintragenViewModel(SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L }))
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN)
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun gespeichert(id: String?) = assertNotNull(db.tagebuchDao().nachId(assertNotNull(id)))

    @Test
    fun rezeptMitPortionen() = runTest {
        db.bestand()
        vm.rezeptWaehlen("r1")
        vm.portionen("1,5")
        assertTrue(vm.speichernMoeglich.first())
        val e = gespeichert(vm.speichern())
        assertEquals(TagebuchArt.REZEPT, e.art)
        // 3000 kJ je Portion × 1,5
        assertEquals(0, BigDecimal("4500").compareTo(e.energieKj))
        assertEquals(Mahlzeit.ABENDESSEN.name, e.mahlzeit)
        assertEquals(heute, e.datum)
    }

    @Test
    fun zutatMitMengeUndEinheit() = runTest {
        db.bestand()
        vm.suche("rei")
        assertEquals(listOf("Reis"), vm.zustand.first().zutaten.map { it.name })
        vm.zutatWaehlen("z-reis")
        vm.menge("200")
        vm.einheit(MeasureUnit.GRAM)
        val e = gespeichert(vm.speichern())
        assertEquals(TagebuchArt.ZUTAT, e.art)
        assertEquals(0, BigDecimal("3000").compareTo(e.energieKj))
    }

    @Test
    fun ausPlan() = runTest {
        db.bestand()
        db.planen("p1", heute, "MITTAGESSEN", portionen = 4)
        assertEquals(listOf("p1"), vm.zustand.first().plan.map { it.planEintragId })
        vm.planWaehlen("p1")
        val e = gespeichert(vm.speichern())
        assertEquals("p1", e.planEintragId)
        assertTrue(vm.zustand.first().plan.isEmpty(), "schon eingetragen")
    }

    @Test
    fun freiOhneKcalGesperrt() = runTest {
        vm.freiEintragen()
        vm.freiName("Apfel")
        assertFalse(vm.speichernMoeglich.first())
        assertNull(vm.speichern())
        vm.freiKcal("-5")
        assertFalse(vm.speichernMoeglich.first())
        vm.freiKcal("52")
        assertTrue(vm.speichernMoeglich.first())
        vm.freiName("  ")
        assertFalse(vm.speichernMoeglich.first())
    }

    @Test
    fun freiMitZucker() = runTest {
        vm.freiEintragen()
        vm.freiName("Kakao")
        vm.freiKcal("180")
        vm.freiZucker("-1")
        assertFalse(vm.speichernMoeglich.first(), "negativer Zucker")
        vm.freiZucker("18,5")
        assertTrue(vm.speichernMoeglich.first())
        val e = gespeichert(vm.speichern())
        assertEquals(0, BigDecimal("18.5").compareTo(e.zucker))
        assertTrue(e.zuckerVollstaendig)
    }

    @Test
    fun freiOhneZuckerUnbekannt() = runTest {
        vm.freiEintragen()
        vm.freiName("Apfel")
        vm.freiKcal("52")
        val e = gespeichert(vm.speichern())
        assertNull(e.zucker)
        assertFalse(e.zuckerVollstaendig)
    }

    @Test
    fun mengeNullGesperrt() = runTest {
        db.bestand()
        vm.zutatWaehlen("z-reis")
        vm.menge("0")
        assertFalse(vm.speichernMoeglich.first())
        vm.menge("abc")
        assertFalse(vm.speichernMoeglich.first())
        vm.menge("0,5")
        assertTrue(vm.speichernMoeglich.first())
    }

    @Test
    fun portionenNullGesperrt() = runTest {
        db.bestand()
        vm.rezeptWaehlen("r1")
        vm.portionen("0")
        assertFalse(vm.speichernMoeglich.first())
        assertEquals(0, db.tagebuchDao().alle().size)
    }

    @Test
    fun mahlzeitVorbelegt() = runTest {
        vm.oeffnen(heute, Mahlzeit.SNACK)
        assertEquals(Mahlzeit.SNACK, vm.zustand.first().mahlzeit)
        vm.oeffnen(heute, null, uhrzeit = LocalTime.of(8, 0))
        assertEquals(Mahlzeit.FRUEHSTUECK, vm.zustand.first().mahlzeit)
    }

    @Test
    fun sucheHoechstensDreissig() = runTest {
        repeat(40) { db.zutatDao().upsert(ZutatEntity(id = "z$it", canonicalName = "Mehl $it", createdAt = 1, updatedAt = 1)) }
        vm.suche("MEHL")
        assertEquals(30, vm.zustand.first().zutaten.size)
    }

    @Test
    fun zahlenAusserhalbDerGrenzenGesperrt() {
        fun r(p: String) = gueltig(Eingaben(weg = EintragenWeg.REZEPT, rezeptId = "r1", portionen = p))
        assertFalse(r("1e999999999"), "Exponent")
        assertFalse(r("0,0000000000000000000001"), "mehr als 20 Nachkommastellen")
        assertFalse(r("1234567890123456789012345678901"), "mehr als 30 Stellen")
        assertTrue(r("1,5"))
        fun f(name: String) = gueltig(Eingaben(weg = EintragenWeg.FREI, freiName = name, freiKcal = "50"))
        assertFalse(f("x".repeat(201)), "Name länger als 200 Zeichen")
        assertTrue(f("Apfel"))
    }

    private fun mitBls(vararg zeilen: String) = halter.behalten(
        EintragenViewModel(SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner, testErkennung(), testGedaechtnis(), testBls(*zeilen), ZutatenRepository(db) { 1L }),
    ).also { it.oeffnen(heute, Mahlzeit.ABENDESSEN) }

    @Test
    fun blsTrefferWirdZutatUndStueckZaehlt() = runTest {
        val vm = mitBls("B723000	Laugengebäck mit Hagelsalz	1191	9.132	50	1.4	4.113	3.746	2.81")
        vm.suche("Brezn")
        val treffer = vm.zustand.first().bls.single()
        assertEquals("Breze", treffer.vorschlagName)
        vm.blsWaehlen(treffer).join()
        val z = vm.zustand.first()
        val zutat = assertNotNull(db.zutatDao().nachId(assertNotNull(z.eingaben.zutatId)))
        assertEquals("Breze", zutat.canonicalName)
        assertEquals("BLS 4.0 (MRI): Laugengebäck mit Hagelsalz", zutat.nutrientSource)
        assertEquals(0, BigDecimal("80").compareTo(zutat.pieceWeightG))
        assertEquals(MeasureUnit.PIECE, z.eingaben.einheit)
        assertEquals("1", z.eingaben.menge, "startet mit 1 Stück")
        // Jetzt im Katalog: Er zeigt sie, der BLS-Abschnitt nicht mehr
        assertEquals(listOf("Breze"), z.zutaten.map { it.name })
        assertTrue(z.bls.isEmpty())
        vm.menge("1")
        val e = gespeichert(vm.speichern())
        // 1 Stück = 80 g, 1191 kJ je 100 g
        assertEquals(0, BigDecimal("952.8").compareTo(e.energieKj))
    }

    @Test
    fun blsGetraenkRechnetInMilliliter() = runTest {
        val vm = mitBls("P162000	Export hell	174	0.485	2.238	0.172		0	0.004")
        vm.suche("Export")
        vm.blsWaehlen(vm.zustand.first().bls.single()).join()
        val z = vm.zustand.first()
        val zutat = assertNotNull(db.zutatDao().nachId(assertNotNull(z.eingaben.zutatId)))
        // Dichte aus den Bestandteilen (BlsDichte), Einheit gleich ml
        assertEquals(0, BigDecimal("1.00").compareTo(zutat.densityGPerMl))
        assertEquals(MeasureUnit.MILLILITER, z.eingaben.einheit)
        vm.menge("500")
        val e = gespeichert(vm.speichern())
        // 500 ml = 500 g, 174 kJ je 100 g
        assertEquals(0, BigDecimal("870").compareTo(e.energieKj))
    }

    @Test
    fun blsTrefferMitVorhandenemNamenNimmtDieZutat() = runTest {
        db.zutatDao().upsert(ZutatEntity(id = "z-breze", canonicalName = "Breze", createdAt = 1, updatedAt = 1))
        val vm = mitBls("B723000	Laugengebäck mit Hagelsalz	1191						")
        vm.suche("Laugengebäck")
        // Der Katalog hat „Breze“ schon: kein BLS-Treffer, der doppelt anlegte
        assertTrue(vm.zustand.first().bls.isEmpty())
        vm.blsWaehlen(de.foody.domain.BlsSuche.treffer(de.foody.domain.BlsLebensmittel("B723000", "Laugengebäck mit Hagelsalz", emptyMap()))).join()
        assertEquals("z-breze", vm.zustand.first().eingaben.zutatId)
        assertEquals(1, db.zutatDao().alle().size)
    }

    /** Die eine Suche in Erfassen findet auch BLS-Treffer. */
    @Test
    fun blsInDerSuche() = runTest {
        val vm = mitBls("B723000	Laugengebäck mit Hagelsalz	1191						")
        vm.suche("Breze")
        assertTrue(vm.zustand.first { it.bls.isNotEmpty() }.bls.isNotEmpty())
    }

    /** Der BLS sucht nur im Schritt Erfassen; in Bestätigen nicht. */
    @Test
    fun blsNurBeimErfassen() = runTest {
        val vm = mitBls("B723000	Laugengebäck mit Hagelsalz	1191						")
        vm.suche("Breze")
        assertTrue(withTimeout(5_000) { vm.zustand.first { it.bls.isNotEmpty() } }.bls.isNotEmpty())
        vm.freiEintragen()
        val bestaetigen = withTimeout(5_000) { vm.zustand.first { it.eingaben.schritt == EintragenSchritt.BESTAETIGEN && it.bls.isEmpty() } }
        assertEquals("Breze", bestaetigen.eingaben.suche, "die Suche bleibt, der BLS schweigt")
    }

    @Test
    fun katalogsucheKenntSynonyme() = runTest {
        db.zutatDao().upsert(ZutatEntity(id = "z-b", canonicalName = "Brötchen", createdAt = 1, updatedAt = 1))
        vm.suche("Semmel")
        assertEquals(listOf("Brötchen"), vm.zustand.first().zutaten.map { it.name })
    }

    private suspend fun zutat(id: String, name: String, kj: String? = null) =
        db.zutatDao().upsert(ZutatEntity(id = id, canonicalName = name, energyKj = kj?.let(::BigDecimal), createdAt = 1, updatedAt = 1))

    /** Regel 44: Katalog und BLS in einer Liste nach Rang, nicht alphabetisch; jede Zeile mit Quelle und kcal. */
    @Test
    fun sucheOrdnetKatalogUndBlsGemeinsam() = runTest {
        zutat("z-p", "Preiselbeeren")
        zutat("z-r", "Reis", kj = "1460")
        val vm = mitBls("C134000	Reis, parboiled, roh	1471						")
        vm.suche("Reis")
        val z = withTimeout(5_000) { vm.zustand.first { it.bls.isNotEmpty() } }
        assertEquals(listOf("Reis", "Reis, parboiled, roh", "Preiselbeeren"), z.lebensmittel.map { it.name })
        assertEquals("Zutat · je 100 g" to 349, z.lebensmittel[0].info to z.lebensmittel[0].kcal)
        assertEquals("BLS · je 100 g" to 352, z.lebensmittel[1].info to z.lebensmittel[1].kcal)
        assertEquals("Zutat · ohne Nährwerte" to null, z.lebensmittel[2].info to z.lebensmittel[2].kcal)
    }

    /**
     * Regel 38, 44: Was oft gegessen wurde, steht beim Tippen oben unter „Zuletzt & oft“ (mit der Menge von zuletzt) und
     * nicht noch einmal unter „Lebensmittel“.
     */
    @Test
    fun oftGegessenesZuerst() = runTest {
        zutat("z-1", "Milch 1,5 %")
        zutat("z-3", "Milch 3,5 %")
        val tagebuch = TagebuchRepository(db) { 1L }
        repeat(2) { tagebuch.ausZutat(heute, Mahlzeit.FRUEHSTUECK, "z-3", BigDecimal("200"), MeasureUnit.MILLILITER) }
        vm.suche("Milch")
        val z = withTimeout(5_000) { vm.zustand.first { it.zuletzt.isNotEmpty() && it.zutaten.isNotEmpty() } }
        assertEquals(listOf("Milch 3,5 %"), z.zuletzt.map { it.name })
        assertEquals(listOf("Milch 1,5 %"), z.zutaten.map { it.name })
    }

    /** Regel 44: Tippfehler finden noch, mehrere Wörter ohne gemeinsamen Treffer zeigen die Treffer eines Worts. */
    @Test
    fun tippfehlerUndErsatzwort() = runTest {
        zutat("z-s", "Spaghetti")
        vm.suche("Spagetti")
        assertEquals(listOf("Spaghetti"), vm.zustand.first().zutaten.map { it.name })
        assertNull(vm.zustand.first().ersatzFuer)
        vm.suche("Barilla Spaghetti")
        val z = vm.zustand.first()
        assertEquals(listOf("Spaghetti"), z.zutaten.map { it.name })
        assertEquals("Spaghetti", z.ersatzFuer)
        // Nur Ähnliches zu einem Wort ist kein Ersatz
        zutat("z-m", "Mila")
        vm.suche("Milka Schokolade")
        assertEquals(emptyList(), vm.zustand.first().lebensmittel)
        assertNull(vm.zustand.first().ersatzFuer)
    }

    private val nutella = Packungswerte(
        "Nutella", NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(2252)), "3017620422003", Packungswerte.QUELLE_OFF,
        marke = "Ferrero",
    )

    /** Regel 46: Gemerkte Produkte stehen offline in der Suche, außer eine eigene Zutat trägt ihren Strichcode. */
    @Test
    fun gemerktesProduktOhneNetz() = runTest {
        OffProdukte(db) { 1L }.merken(nutella)
        vm.suche("Nutella")
        val t = vm.zustand.first { it.lebensmittel.isNotEmpty() }.lebensmittel.single()
        assertEquals("Open Food Facts · Ferrero · je 100 g" to 538, t.info to t.kcal)
        assertEquals(nutella, t.off)
        db.zutatDao().upsert(ZutatEntity(id = "z-n", canonicalName = "Nuss-Nougat-Creme", barcode = nutella.strichcode, createdAt = 1, updatedAt = 1))
        assertEquals(emptyList(), vm.zustand.first { it.lebensmittel.none { l -> l.off != null } }.lebensmittel)
    }

    /**
     * Regel 46: Die Markensuche fragt erst ab drei Zeichen und nach einer Tipp-Pause; der gewählte Treffer wird gemerkt
     * und wie ein Strichcode-Treffer eingetragen (Herkunft Open Food Facts, Strichcode), die Suche zählt nicht als
     * erfolglos.
     */
    @Test
    fun markensucheFindetMerktUndTraegtEin() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val gefragt = mutableListOf<String>()
        val marken = Markensuche(
            object : ProduktSuche {
                override suspend fun suche(code: String) = ProduktSuche.Antwort.Unbekannt
                override suspend fun namen(text: String): ProduktSuche.NamenAntwort {
                    gefragt += text
                    return ProduktSuche.NamenAntwort.Gefunden(listOf(nutella))
                }
            },
            { true },
            { 0L },
        )
        val m = halter.behalten(
            EintragenViewModel(
                SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner,
                testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L }, markensuche = marken,
            ),
        )
        m.suche("Nu")
        assertEquals(emptyList(), m.zustand.first().lebensmittel)
        // Weitertippen vor Ablauf der Pause: Nur der letzte Text geht hinaus
        m.suche("Nut")
        m.suche("Ferrero Nutella")
        val t = m.zustand.first { it.lebensmittel.isNotEmpty() }.lebensmittel.single()
        assertEquals(listOf("ferrero nutella"), gefragt)
        m.offWaehlen(t.off!!)
        assertEquals(EintragenWeg.FREI, m.zustand.first().eingaben.weg)
        m.pMenge("20")
        val id = assertNotNull(m.speichern())
        val e = db.tagebuchDao().nachId(id)!!
        assertEquals(NaehrwertHerkunft.OPEN_FOOD_FACTS, e.herkunft)
        assertEquals(nutella.strichcode, e.herkunftCode)
        assertNotNull(db.offProduktDao().nachId(nutella.strichcode!!))
        assertEquals(emptyMap(), luecken())
    }

    /**
     * Regel 46: Kommt Open Food Facts nicht durch, sagt ein Hinweis das (nur zum Text, für den gefragt wurde) und
     * frühere passende Treffer bleiben; gebremst fragt sie später von selbst noch einmal.
     */
    @Test
    fun markensucheHinweisUndNeuerVersuch() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val antworten = ArrayDeque(
            listOf(
                ProduktSuche.NamenAntwort.Gefunden(listOf(nutella)),
                ProduktSuche.NamenAntwort.Offline,
                ProduktSuche.NamenAntwort.Gebremst,
                ProduktSuche.NamenAntwort.Gefunden(listOf(nutella.copy(strichcode = "2", name = "Nutella B-ready"))),
            ),
        )
        val marken = Markensuche(
            object : ProduktSuche {
                override suspend fun suche(code: String) = ProduktSuche.Antwort.Unbekannt
                override suspend fun namen(text: String) = antworten.removeFirst()
            },
            { true },
            { 0L },
        )
        val m = halter.behalten(
            EintragenViewModel(
                SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner,
                testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L }, markensuche = marken,
            ),
        )
        m.suche("Nutella")
        m.zustand.first { it.lebensmittel.isNotEmpty() }
        m.suche("Nutella Glas")
        // Nichts passt zu „Glas“, aber der Hinweis gilt dieser Suche
        assertEquals(OFF_OFFLINE, m.zustand.first { it.offHinweis != null }.offHinweis)
        m.suche("Nutell")
        val z = m.zustand.first { it.eingaben.suche == "Nutell" && it.offHinweis != null }
        assertEquals(OFF_GEBREMST, z.offHinweis)
        assertEquals(listOf("Nutella"), z.lebensmittel.map { it.name })
        val danach = m.zustand.first { it.offHinweis == null && it.lebensmittel.any { l -> l.name == "Nutella B-ready" } }
        assertEquals(listOf("Nutella B-ready"), danach.lebensmittel.map { it.name })
        assertTrue(antworten.isEmpty())
    }

    /** Regel 47: Ohne Vorgeschichte 100 g bzw. 1 Stück, danach die Menge vom letzten Mal; Eintragen geht gleich. */
    @Test
    fun mengeVorbelegt() = runTest {
        // Wie die offene Seite: Die Mengen vom letzten Mal leben mit dem Zustand
        backgroundScope.launch { vm.zustand.collect {} }
        zutat("z-r", "Reis", kj = "1500")
        vm.zutatWaehlen("z-r")
        val e = vm.zustand.first().eingaben
        assertEquals("100" to MeasureUnit.GRAM, e.menge to e.einheit)
        assertTrue(vm.speichernMoeglich.first { it })
        vm.menge("80")
        assertNotNull(vm.speichern())
        vm.oeffnen(LocalDate.of(2026, 1, 2), Mahlzeit.ABENDESSEN, auftrag = "zweiter")
        wiederholenBis("80", { vm.zustand.value.eingaben.menge }) { vm.zutatWaehlen("z-r") }
        assertEquals(MeasureUnit.GRAM, vm.zustand.value.eingaben.einheit)
    }

    /** Regel 38: „Zuletzt & oft“ filtert beim Tippen mit; was dort steht, fehlt unter „Lebensmittel“. */
    @Test
    fun zuletztFiltertBeimTippen() = runTest {
        zutat("z-s", "Skyr", kj = "260")
        zutat("z-q", "Quark", kj = "300")
        vm.zutatWaehlen("z-s")
        assertNotNull(vm.speichern())
        vm.oeffnen(LocalDate.of(2026, 1, 2), Mahlzeit.ABENDESSEN, auftrag = "zweiter")
        vm.suche("Sky")
        val z = vm.zustand.first { it.zuletzt.isNotEmpty() }
        assertEquals(listOf("Skyr"), z.zuletzt.map { it.name })
        assertEquals(emptyList(), z.lebensmittel.filter { it.zutatId == "z-s" })
        vm.suche("Quark")
        assertEquals(emptyList(), vm.zustand.first { it.eingaben.suche == "Quark" }.zuletzt)
    }

    private suspend fun luecken() = db.sucheOhneTrefferDao().alle().first().associate { it.begriff to it.anzahl }

    /** Regel 45: Frei eingetragen nach einer Suche zählt sie als erfolglos; ein Treffer daraus nicht. */
    @Test
    fun erfolgloseSucheBeimFreienEintrag() = runTest {
        zutat("z-r", "Reis")
        vm.suche("Reis")
        vm.zutatWaehlen("z-r")
        vm.menge("100")
        assertNotNull(vm.speichern())
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN)
        vm.suche("Müsli Bircher")
        vm.freiEintragen()
        vm.freiName("Bircher-Müsli")
        vm.freiKcal("300")
        assertNotNull(vm.speichern())
        assertEquals(mapOf("müsli bircher" to 1), luecken())
    }

    /** Regel 45: Wer einen Treffer gewählt hat, hat nicht erfolglos gesucht – auch wenn er danach ohne Eintrag schließt. */
    @Test
    fun gewaehlterTrefferZaehltNicht() = runTest {
        val vm = mitBls("B723000	Laugengebäck mit Hagelsalz	1191						")
        vm.suche("Brezn")
        vm.blsWaehlen(vm.zustand.first().bls.single()).join()
        assertTrue(vm.zurueck())
        assertFalse(vm.zurueck())
        assertEquals(emptyMap(), luecken())
    }

    /** Regel 45: Die Seite ohne Eintrag zu schließen zählt die Suche; ohne Suche nichts. */
    @Test
    fun erfolgloseSucheBeimSchliessen() = runTest {
        vm.suche("Quinoa")
        assertFalse(vm.zurueck())
        vm.oeffnen(heute, Mahlzeit.ABENDESSEN)
        assertFalse(vm.zurueck())
        assertEquals(mapOf("quinoa" to 1), luecken())
    }

    /** Schreibzugriffe scheitern (wie bei einem Datenbankfehler), Lesen geht weiter. */
    private fun nurLesen(an: Boolean) = db.openHelper.writableDatabase.query("PRAGMA query_only = ${if (an) 1 else 0}").close()

    @Test
    fun fehlerBeimSpeichernGibtSpeichernFrei() = runTest {
        // Scheitert das Schreiben, bleibt „Speichern“ nicht gesperrt (N2)
        db.bestand()
        vm.rezeptWaehlen("r1")
        nurLesen(true)
        assertFails { vm.speichern() }
        nurLesen(false)
        assertTrue(vm.speichernMoeglich.first())
        gespeichert(vm.speichern())
    }

    @Test
    fun doppeltippLegtNurEinenEintragAn() = runTest {
        db.bestand()
        vm.rezeptWaehlen("r1")
        val ids = kotlinx.coroutines.coroutineScope {
            listOf(async { vm.speichern() }, async { vm.speichern() }).map { it.await() }
        }
        assertEquals(1, ids.filterNotNull().size)
        assertEquals(1, db.tagebuchDao().alle().size)
    }

    /** Döner aus dem BLS kennt kein Stückgewicht: „Stk.“ schätzt 350 g, rechnet damit und merkt es sich an der Zutat. */
    @Test
    fun stueckOhneGewichtWirdGeschaetzt() = runTest {
        val vm = mitBls("X999000	Döner Kebab, Fladenbrot gefüllt mit Grillfleisch (Geflügel), Rohkost und Sauce	837	12	20	8	2	3	1.5")
        vm.suche("Döner")
        vm.blsWaehlen(vm.zustand.first().bls.single()).join()
        val id = assertNotNull(vm.zustand.first().eingaben.zutatId)
        assertNull(db.zutatDao().nachId(id)?.pieceWeightG)
        vm.einheit(MeasureUnit.PIECE)
        vm.menge("1")
        val z = vm.zustand.first()
        assertEquals("350", z.eingaben.stueckG)
        assertTrue(z.stueckGeschaetzt)
        // 350 g × 837 kJ je 100 g = 2929,5 kJ ≈ 700 kcal
        assertEquals(700, z.kcalDazu)
        val e = gespeichert(vm.speichern())
        assertEquals(0, BigDecimal("2929.5").compareTo(e.energieKj))
        assertEquals(0, BigDecimal("350").compareTo(db.zutatDao().nachId(id)?.pieceWeightG))
    }

    /** Kennt die Zutat ihr Stückgewicht, startet sie mit „1 Stück“; ohne in g bzw. ml mit 100 (Regel 37, 47). */
    @Test
    fun zutatMitStueckgewichtStartetMitEinemStueck() = runTest {
        db.zutatDao().upsert(doener.copy(pieceWeightG = BigDecimal("300")))
        db.zutatDao().upsert(doener.copy(id = "z-ohne", canonicalName = "Döner ohne"))
        // Ohne Stückgewicht: 100 g (Regel 47)
        // Gewählt wird aus der Liste: Sie zeigt den Katalog, wie er jetzt ist
        vm.suche("Döner")
        kotlinx.coroutines.withTimeout(5_000) { vm.zustand.first { it.zutaten.size == 2 } }
        vm.zutatWaehlen("z-doener")
        var z = vm.zustand.first()
        assertEquals(listOf(MeasureUnit.PIECE, "1", "300"), listOf(z.eingaben.einheit, z.eingaben.menge, z.eingaben.stueckG))
        assertEquals(574, z.kcalDazu, "300 g × 800 kJ je 100 g")
        assertTrue(vm.speichernMoeglich.first())

        vm.zurueck()
        vm.zutatWaehlen("z-ohne")
        z = vm.zustand.first()
        assertEquals(listOf(MeasureUnit.GRAM, STANDARD_MENGE), listOf(z.eingaben.einheit, z.eingaben.menge))
    }

    /** Das geschätzte Gewicht lässt sich ändern; die Zutat übernimmt den geänderten Wert. */
    @Test
    fun stueckgewichtAenderbar() = runTest {
        db.zutatDao().upsert(doener)
        vm.zutatWaehlen("z-doener")
        vm.einheit(MeasureUnit.PIECE)
        vm.stueckG("300")
        vm.menge("2")
        val e = gespeichert(vm.speichern())
        // 600 g × 800 kJ je 100 g
        assertEquals(0, BigDecimal("4800").compareTo(e.energieKj))
        assertEquals(0, BigDecimal("300").compareTo(db.zutatDao().nachId("z-doener")?.pieceWeightG))
    }

    /** Ohne Gewicht je Stück lässt sich in Stück nicht eintragen (sonst stünden 0 kcal im Tagebuch). */
    @Test
    fun stueckOhneGewichtNichtSpeicherbar() = runTest {
        db.zutatDao().upsert(doener.copy(id = "z-x", canonicalName = "Unbekanntes Gericht"))
        vm.zutatWaehlen("z-x")
        vm.einheit(MeasureUnit.PIECE)
        vm.menge("1")
        val z = vm.zustand.first()
        assertEquals("", z.eingaben.stueckG)
        assertNull(z.kcalDazu)
        assertFalse(vm.speichernMoeglich.first())
        vm.stueckG("250")
        assertTrue(vm.speichernMoeglich.first())
    }

    /** Nur Einheiten, die sich umrechnen lassen: ohne Dichte kein ml, EL, TL; Stück immer (mit Gewicht je Stück). */
    @Test
    fun nurRechenbareEinheiten() = runTest {
        db.zutatDao().upsert(doener)
        vm.zutatWaehlen("z-doener")
        assertEquals(listOf(MeasureUnit.GRAM, MeasureUnit.KILOGRAM, MeasureUnit.PIECE), vm.zustand.first().einheiten)
        db.zutatDao().upsert(doener.copy(id = "z-milch", canonicalName = "Milch", densityGPerMl = BigDecimal("1.03")))
        vm.zurueck()
        vm.zutatWaehlen("z-milch")
        assertEquals(EINTRAGEN_EINHEITEN, vm.zustand.first().einheiten)
    }

    /** Regel 57: Die vorbelegte Menge passt sich der Einheit an, eine getippte bleibt stehen. */
    @Test
    fun einheitWechselnPasstNurVorbelegtesAn() = runTest {
        db.zutatDao().upsert(doener)
        vm.zutatWaehlen("z-doener")
        fun nach(u: MeasureUnit) = vm.einheit(u).let { vm.zustand.value.eingaben.menge }
        val zuseher = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.zustand.collect {} }
        assertEquals(listOf("0,1", "1", "100"), listOf(nach(MeasureUnit.KILOGRAM), nach(MeasureUnit.PIECE), nach(MeasureUnit.GRAM)))
        vm.menge("2")
        assertEquals("2", nach(MeasureUnit.PIECE))
        vm.menge("1,5")
        assertEquals("1,5", nach(MeasureUnit.KILOGRAM))
        assertEquals(2868, vm.zustand.first().kcalDazu, "1.500 g × 800 kJ je 100 g")
        val e = gespeichert(vm.speichern())
        assertEquals(MeasureUnit.KILOGRAM, e.einheit)
        zuseher.cancel()
    }

    /** Regel 57: Packungsgröße des gescannten Produkts, sonst die übliche aus dem Katalog; ein Tipp setzt die Menge in g. */
    @Test
    fun packungsgroesseAlsMenge() = runTest {
        OffProdukte(db) { 1L }.merken(
            Packungswerte("Döner TK", NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(800)), "4000000000017", Packungswerte.QUELLE_OFF, packungsgroesse = "450 g"),
        )
        db.zutatDao().upsert(doener.copy(barcode = "4000000000017"))
        vm.zutatWaehlen("z-doener")
        val mengen = vm.zustand.first { it.packungsMengen.isNotEmpty() }.packungsMengen
        assertEquals(listOf("½ Packung · 225 g", "Packung · 450 g"), mengen.map { it.text })
        vm.einheit(MeasureUnit.PIECE)
        vm.packungsMenge(mengen.last())
        val z = vm.zustand.first { it.eingaben.einheit == MeasureUnit.GRAM }
        assertEquals("450", z.eingaben.menge)
        assertEquals(860, z.kcalDazu)
        vm.einheit(MeasureUnit.KILOGRAM)
        assertEquals("0,45", vm.zustand.first { it.eingaben.einheit == MeasureUnit.KILOGRAM }.eingaben.menge)
        vm.einheit(MeasureUnit.PIECE)
        assertEquals("1", vm.zustand.first { it.eingaben.einheit == MeasureUnit.PIECE }.eingaben.menge)

        db.zutatDao().upsert(doener.copy(id = "z-mais", canonicalName = "Mais"))
        vm.zurueck()
        vm.zutatWaehlen("z-mais")
        assertEquals(listOf("Dose · 285 g"), vm.zustand.first { it.packungsMengen.isNotEmpty() }.packungsMengen.map { it.text })
    }

    private val doener = ZutatEntity(
        id = "z-doener", canonicalName = "Döner", nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("800"),
        createdAt = 1, updatedAt = 1,
    )
}
