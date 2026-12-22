package de.foody.core.data.tagebuch

import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.RezeptZutatEntity
import de.foody.core.data.db.SyncZustandEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.bestand
import de.foody.core.data.heute.plan
import de.foody.core.data.zutaten.Packungswerte
import de.foody.domain.IngredientCatalog
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Naehrwerte
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.NutritionResult
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class TagebuchRepositoryTest {
    private lateinit var db: FoodyDatenbank
    private lateinit var repo: TagebuchRepository
    private val heute = LocalDate.of(2026, 10, 24)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
        repo = TagebuchRepository(db) { 1_000L }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun kj(id: String) = db.tagebuchDao().nachId(id)?.energieKj

    @Test
    fun ausRezeptHaeltWerteFest() = runTest {
        db.bestand()
        val id = assertNotNull(repo.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE))
        val vorher = kj(id)
        assertEquals(0, BigDecimal("3000").compareTo(vorher))
        db.rezeptZutatDao().upsert(RezeptZutatEntity("l1", "r1", "z-reis", BigDecimal("800"), MeasureUnit.GRAM, 0, null, false))
        assertEquals(vorher, kj(id))
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(TagebuchArt.REZEPT, e.art)
        assertEquals("Reispfanne", e.name)
        assertEquals(1_000L, e.createdAt)
    }

    @Test
    fun ausZutatOhneNaehrwerteUnvollstaendig() = runTest {
        db.zutatDao().upsert(ZutatEntity(id = "z-x", canonicalName = "Unbekannt", createdAt = 1, updatedAt = 1))
        val id = assertNotNull(repo.ausZutat(heute, Mahlzeit.SNACK, "z-x", BigDecimal("50"), MeasureUnit.GRAM))
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(TagebuchArt.ZUTAT, e.art)
        assertNull(e.energieKj)
        assertFalse(e.vollstaendig)
    }

    @Test
    fun ausPlanEinePortionUndNurEinmal() = runTest {
        db.bestand()
        db.planEintragDao().upsert(plan("p1", heute, "Abendessen", "r1", portionen = 4))
        val id = assertNotNull(repo.ausPlan("p1"))
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals("p1", e.planEintragId)
        assertEquals("r1", e.rezeptId)
        assertEquals(0, BigDecimal.ONE.compareTo(e.portionen))
        assertEquals(Mahlzeit.ABENDESSEN.name, e.mahlzeit)
        assertEquals(heute, e.datum)
        assertNull(repo.ausPlan("p1"), "zweites Übernehmen legt nichts an")
        assertEquals(1, db.tagebuchDao().alle().size)
    }

    @Test
    fun ausPlanOhnePlanEintragGibtNull() = runTest {
        assertNull(repo.ausPlan("fehlt"))
    }

    @Test
    fun freiMitKcal() = runTest {
        val id = repo.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(TagebuchArt.FREI, e.art)
        assertEquals(52, de.foody.domain.Naehrwerte(e.energieKj, null, null, null, true).kcal)
        assertTrue(e.vollstaendig)
    }

    @Test
    fun aendernSkaliert() = runTest {
        db.bestand()
        val id = assertNotNull(repo.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE))
        repo.aendern(id, BigDecimal(2), Mahlzeit.MITTAGESSEN, heute.plusDays(1), null)
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(0, BigDecimal("6000").compareTo(e.energieKj))
        assertEquals(0, BigDecimal(2).compareTo(e.portionen))
        assertEquals(Mahlzeit.MITTAGESSEN.name, e.mahlzeit)
        assertEquals(heute.plusDays(1), e.datum)
    }

    @Test
    fun zuckerWirdFestgehaltenUndSkaliert() = runTest {
        db.bestand() // eine Portion Reispfanne = 200 g Reis mit 0,5 g Zucker je 100 g
        val id = assertNotNull(repo.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE))
        val vorher = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(0, BigDecimal.ONE.compareTo(vorher.zucker))
        assertTrue(vorher.zuckerVollstaendig)
        repo.aendern(id, BigDecimal(3), Mahlzeit.ABENDESSEN, heute, null)
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(0, BigDecimal(3).compareTo(e.zucker))
        assertTrue(e.zuckerVollstaendig)
    }

    @Test
    fun zuckerUnbekanntBleibtUnbekannt() = runTest {
        db.zutatDao().upsert(ZutatEntity(id = "z-x", canonicalName = "Unbekannt", createdAt = 1, updatedAt = 1))
        val id = assertNotNull(repo.ausZutat(heute, Mahlzeit.SNACK, "z-x", BigDecimal("50"), MeasureUnit.GRAM))
        repo.aendern(id, BigDecimal("100"), Mahlzeit.SNACK, heute, null)
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertNull(e.zucker)
        assertFalse(e.zuckerVollstaendig)
    }

    @Test
    fun freiMitUndOhneZucker() = runTest {
        val mit = assertNotNull(db.tagebuchDao().nachId(repo.frei(heute, Mahlzeit.SNACK, "Kakao", 180, null, null, null, BigDecimal("18.5"))))
        assertEquals(0, BigDecimal("18.5").compareTo(mit.zucker))
        assertTrue(mit.zuckerVollstaendig)
        val ohne = assertNotNull(db.tagebuchDao().nachId(repo.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null)))
        assertNull(ohne.zucker)
        assertFalse(ohne.zuckerVollstaendig)
        // Ändern eines freien Eintrags übernimmt die neuen Werte samt Zucker.
        repo.aendern(ohne.id, null, Mahlzeit.SNACK, heute, Tagebuch.freiWerte(52, null, null, null, BigDecimal("10")))
        assertEquals(0, BigDecimal("10").compareTo(db.tagebuchDao().nachId(ohne.id)?.zucker))
    }

    @Test
    fun loeschenUndWiederherstellen() = runTest {
        val id = repo.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        val weg = assertNotNull(repo.loeschen(id))
        assertNull(db.tagebuchDao().nachId(id))
        repo.wiederherstellen(weg)
        assertEquals(weg, db.tagebuchDao().nachId(id))
        assertEquals(listOf(id), repo.amTag(heute).first().map { it.id })
    }

    /** Regel 55: Montag bis Sonntag einschließlich, auch über den Jahreswechsel, nach Tagen geordnet. */
    @Test
    fun zwischenMontagUndSonntag() = runTest {
        val montag = LocalDate.of(2026, 12, 28)
        val sonntag = montag.plusDays(6)
        for (d in listOf(sonntag.plusDays(1), sonntag, montag, montag.minusDays(1))) repo.frei(d, Mahlzeit.SNACK, "$d", 100, null, null, null)
        assertEquals(listOf("2026-12-28", "2027-01-03"), repo.zwischen(montag, sonntag).first().map { it.name })
    }

    @Test
    fun beiAktivemSyncOutbox() = runTest {
        db.syncDao().upsertZustand(SyncZustandEntity(active = true, serverUrl = "https://foody.example"))
        val id = repo.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        assertTrue(db.syncDao().outbox().any { it.type == "tagebuch_eintrag" && it.recordId == id })
    }

    @Test
    fun geloeschtesRezeptBehaeltEintrag() = runTest {
        db.bestand()
        val id = assertNotNull(repo.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE))
        db.rezeptDao().loeschen("r1")
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals("Reispfanne", e.name)
        assertEquals(0, BigDecimal("3000").compareTo(e.energieKj))
    }

    // --- „Wie gestern“ (Regel 51) ---

    /** Repository mit laufender Uhr, damit die Reihenfolge der Einträge feststeht. */
    private fun mitUhr(): TagebuchRepository {
        var t = 1_000L
        return TagebuchRepository(db) { t++ }
    }

    @Test
    fun wieGesternUebernimmtDieMahlzeitInIhrerReihenfolge() = runTest {
        db.bestand()
        val r = mitUhr()
        val gestern = heute.minusDays(1)
        r.ausZutat(gestern, Mahlzeit.FRUEHSTUECK, "z-reis", BigDecimal("100"), MeasureUnit.GRAM)
        r.frei(gestern, Mahlzeit.FRUEHSTUECK, "Kaffee", 5, null, null, null, mengeG = BigDecimal("200"))
        r.ausRezept(gestern, Mahlzeit.FRUEHSTUECK, "r1", BigDecimal("0.5"))
        r.frei(gestern, Mahlzeit.MITTAGESSEN, "Suppe", 300, null, null, null)
        // Heute kennt der Katalog andere Werte: Zutat und Rezept rechnen neu, der freie Eintrag bleibt
        db.zutatDao().upsert(assertNotNull(db.zutatDao().nachId("z-reis")).copy(energyKj = BigDecimal("1000"), updatedAt = 2))

        val ids = r.wieAm(gestern, heute, Mahlzeit.FRUEHSTUECK)

        val neu = r.amTag(heute).first()
        assertEquals(ids, neu.map { it.id })
        assertEquals(listOf("Reis", "Kaffee", "Reispfanne"), neu.map { it.name })
        assertTrue(neu.all { it.datum == heute && it.mahlzeit == Mahlzeit.FRUEHSTUECK.name })
        assertEquals(0, BigDecimal("1000").compareTo(neu[0].energieKj))
        assertEquals(0, BigDecimal("100").compareTo(neu[0].menge))
        assertEquals(TagebuchArt.FREI, neu[1].art)
        assertEquals(5, kcal(neu[1]))
        assertEquals(0, BigDecimal("200").compareTo(neu[1].menge))
        assertEquals(0, BigDecimal("1000").compareTo(neu[2].energieKj))
        assertEquals(0, BigDecimal("0.5").compareTo(neu[2].portionen))
        assertEquals(4, r.amTag(gestern).first().size)
    }

    @Test
    fun wieGesternNurInEineLeereMahlzeit() = runTest {
        val gestern = heute.minusDays(1)
        repo.frei(gestern, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        assertEquals(1, repo.wieAm(gestern, heute, Mahlzeit.SNACK).size)
        assertEquals(emptyList(), repo.wieAm(gestern, heute, Mahlzeit.SNACK))
        assertEquals(1, repo.amTag(heute).first().size)
    }

    @Test
    fun wieGesternOhneZutatOderRezeptBleibenDieFestgehaltenenWerte() = runTest {
        db.bestand()
        val gestern = heute.minusDays(1)
        db.planEintragDao().upsert(plan("p1", gestern, "ABENDESSEN", "r1"))
        repo.ausZutat(gestern, Mahlzeit.ABENDESSEN, "z-reis", BigDecimal("100"), MeasureUnit.GRAM)
        assertNotNull(repo.ausPlan("p1"))
        db.rezeptDao().loeschen("r1")
        db.rezeptZutatDao().loeschenFuerRezept("r1")
        db.zutatDao().loeschen("z-reis")

        repo.wieAm(gestern, heute, Mahlzeit.ABENDESSEN)

        val neu = repo.amTag(heute).first().sortedBy { it.name }
        assertEquals(listOf("Reis", "Reispfanne"), neu.map { it.name })
        assertEquals(0, BigDecimal("1500").compareTo(neu[0].energieKj))
        assertEquals("z-reis", neu[0].zutatId)
        assertEquals(0, BigDecimal("3000").compareTo(neu[1].energieKj))
        assertNull(neu[1].planEintragId)
        assertTrue(neu.none { it.id in repo.amTag(gestern).first().map { e -> e.id } })
    }

    @Test
    fun wieGesternNichtUmrechenbarBehaeltDieWerte() = runTest {
        db.bestand()
        val gestern = heute.minusDays(1)
        db.zutatDao().upsert(assertNotNull(db.zutatDao().nachId("z-reis")).copy(pieceWeightG = BigDecimal("50"), updatedAt = 2))
        repo.ausZutat(gestern, Mahlzeit.SNACK, "z-reis", BigDecimal("2"), MeasureUnit.PIECE)
        // Das Stückgewicht ist inzwischen weg (z. B. vom anderen Gerät): rechnen ginge nicht mehr
        db.zutatDao().upsert(assertNotNull(db.zutatDao().nachId("z-reis")).copy(pieceWeightG = null, updatedAt = 3))

        repo.wieAm(gestern, heute, Mahlzeit.SNACK)

        val e = repo.amTag(heute).first().single()
        assertEquals(0, BigDecimal("1500").compareTo(e.energieKj))
        assertTrue(e.vollstaendig)
        assertEquals(0, BigDecimal("2").compareTo(e.menge))
    }

    @Test
    fun wieGesternBehaeltHerkunftFreierEintraegeUndKenntRezepteOhnePortionen() = runTest {
        db.bestand()
        val gestern = heute.minusDays(1)
        repo.frei(gestern, Mahlzeit.ABENDESSEN, "Teller", 600, null, null, null, geschaetzt = true)
        val r = assertNotNull(repo.ausRezept(gestern, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE))
        db.tagebuchDao().upsert(assertNotNull(db.tagebuchDao().nachId(r)).copy(portionen = null))

        repo.wieAm(gestern, heute, Mahlzeit.ABENDESSEN)

        val neu = repo.amTag(heute).first().associateBy { it.name }
        val teller = assertNotNull(neu["Teller"])
        assertEquals(NaehrwertHerkunft.KI_SCHAETZUNG, teller.herkunft)
        assertTrue(teller.geschaetzt)
        assertEquals(0, BigDecimal.ONE.compareTo(assertNotNull(neu["Reispfanne"]).portionen))
    }

    @Test
    fun wieGesternInDieLeereMahlzeitAuchWennAndereGefuelltSind() = runTest {
        val gestern = heute.minusDays(1)
        repo.frei(gestern, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        repo.frei(heute, Mahlzeit.FRUEHSTUECK, "Brot", 300, null, null, null)
        assertEquals(1, repo.wieAm(gestern, heute, Mahlzeit.SNACK).size)
    }

    @Test
    fun wieGesternRueckgaengigLaesstGeaenderteStehen() = runTest {
        val gestern = heute.minusDays(1)
        repo.frei(gestern, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        repo.frei(gestern, Mahlzeit.SNACK, "Nüsse", 200, null, null, null)
        var t = 1_000L
        val r = TagebuchRepository(db) { t++ }
        val ids = r.wieAm(gestern, heute, Mahlzeit.SNACK)
        r.aendern(ids.first(), null, Mahlzeit.SNACK, heute, null)
        r.entfernen(ids)
        assertEquals(listOf(ids.first()), r.amTag(heute).first().map { it.id })
    }

    @Test
    fun wieAmQuellenJeMahlzeitHoechstensEineWocheZurueck() = runTest {
        repo.frei(heute.minusDays(3), Mahlzeit.FRUEHSTUECK, "Müsli", 400, null, null, null)
        repo.frei(heute.minusDays(1), Mahlzeit.FRUEHSTUECK, "Brot", 300, null, null, null)
        repo.frei(heute.minusDays(8), Mahlzeit.MITTAGESSEN, "Suppe", 300, null, null, null)
        repo.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        assertEquals(mapOf(Mahlzeit.FRUEHSTUECK to heute.minusDays(1)), repo.wieAmQuellen(heute).first())
    }

    @Test
    fun wieGesternRueckgaengig() = runTest {
        val gestern = heute.minusDays(1)
        repo.frei(gestern, Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        repo.frei(gestern, Mahlzeit.SNACK, "Nüsse", 200, null, null, null)
        val ids = repo.wieAm(gestern, heute, Mahlzeit.SNACK)
        repo.entfernen(ids)
        assertEquals(emptyList(), repo.amTag(heute).first())
        assertEquals(2, repo.amTag(gestern).first().size)
    }

    // --- aus Packung (Phase 6e3) ---

    private fun packung(
        werte: Map<Nutrient, BigDecimal>,
        basis: NutrientBasis? = NutrientBasis.PER_100_G,
        strichcode: String? = null,
    ) = Packungswerte(name = null, basis = basis, werte = werte, strichcode = strichcode, quelle = "Open Food Facts")

    private fun kjAus(kcal: Int) = NutritionResult.kcalToKj(BigDecimal(kcal))

    private fun kcal(e: TagebuchEintragEntity) = Naehrwerte(e.energieKj, null, null, null, true).kcal

    @Test
    fun packungFrei() = runTest {
        val zutaten = db.zutatDao().alle().size
        val p = packung(mapOf(Nutrient.ENERGY_KJ to kjAus(400), Nutrient.PROTEIN_G to BigDecimal("10")))
        val id = assertNotNull(repo.ausPackung(heute, Mahlzeit.SNACK, " Müsliriegel ", BigDecimal("150"), MeasureUnit.GRAM, p))
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(TagebuchArt.FREI, e.art)
        assertEquals("Müsliriegel", e.name)
        assertEquals(600, kcal(e))
        assertEquals(0, BigDecimal("15").compareTo(e.eiweiss))
        assertNull(e.zutatId)
        assertEquals(zutaten, db.zutatDao().alle().size)
    }

    @Test
    fun packungOhneBerechenbareWerteNull() = runTest {
        val p = packung(mapOf(Nutrient.ENERGY_KJ to kjAus(400)))
        assertNull(repo.ausPackung(heute, Mahlzeit.SNACK, "Saft", BigDecimal("200"), MeasureUnit.MILLILITER, p))
        assertTrue(db.tagebuchDao().alle().isEmpty())
        assertNull(db.zutatDao().alle().firstOrNull { it.canonicalName == "Saft" })
    }

    @Test
    fun packungBasisMl() = runTest {
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("200")), basis = NutrientBasis.PER_100_ML)
        val frei = assertNotNull(repo.ausPackung(heute, Mahlzeit.SNACK, "Saft", BigDecimal("250"), MeasureUnit.MILLILITER, p))
        assertEquals(0, BigDecimal("500").compareTo(db.tagebuchDao().nachId(frei)?.energieKj))
    }

    /** Regel 39: Ein freier Eintrag aus einer Packung behält Menge und Einheit nach der Basis. */
    @Test
    fun packungBehaeltMengeUndEinheit() = runTest {
        val g = packung(mapOf(Nutrient.ENERGY_KJ to kjAus(300), Nutrient.PROTEIN_G to BigDecimal("88")))
        val shake = assertNotNull(db.tagebuchDao().nachId(assertNotNull(repo.ausPackung(heute, Mahlzeit.SNACK, "Protein Shake", BigDecimal("50"), MeasureUnit.GRAM, g))))
        assertEquals(0, BigDecimal("50").compareTo(shake.menge))
        assertEquals(MeasureUnit.GRAM, shake.einheit)
        val ml = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("200")), basis = NutrientBasis.PER_100_ML)
        val saft = assertNotNull(db.tagebuchDao().nachId(assertNotNull(repo.ausPackung(heute, Mahlzeit.SNACK, "Saft", BigDecimal("250"), MeasureUnit.MILLILITER, ml))))
        assertEquals(0, BigDecimal("250").compareTo(saft.menge))
        assertEquals(MeasureUnit.MILLILITER, saft.einheit)
    }

    /** Regel 39: Frei mit Menge über 0 hält sie in g; ohne Menge bleibt sie leer. */
    @Test
    fun freiMitMengeInGramm() = runTest {
        val mit = assertNotNull(db.tagebuchDao().nachId(repo.frei(heute, Mahlzeit.SNACK, "Kuchen", 300, null, null, null, mengeG = BigDecimal("120"))))
        assertEquals(0, BigDecimal("120").compareTo(mit.menge))
        assertEquals(MeasureUnit.GRAM, mit.einheit)
        val ohne = assertNotNull(db.tagebuchDao().nachId(repo.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null, mengeG = BigDecimal.ZERO)))
        assertNull(ohne.menge)
        assertNull(ohne.einheit)
    }

    /** Regel 39: Ändern eines freien Eintrags setzt die neue Menge mit den Werten, die dastanden; ohne Menge bleibt sie. */
    @Test
    fun aendernFreiMitMenge() = runTest {
        val id = repo.frei(heute, Mahlzeit.SNACK, "Kuchen", 300, BigDecimal("6"), null, null, mengeG = BigDecimal("100"))
        repo.aendern(id, BigDecimal("50"), Mahlzeit.SNACK, heute, Tagebuch.freiWerte(150, BigDecimal("3"), null, null, null))
        val halb = assertNotNull(db.tagebuchDao().nachId(id))
        assertEquals(0, BigDecimal("50").compareTo(halb.menge))
        assertEquals(MeasureUnit.GRAM, halb.einheit)
        assertEquals(150, kcal(halb))
        assertEquals(0, BigDecimal("3").compareTo(halb.eiweiss))
        repo.aendern(id, null, Mahlzeit.ABENDESSEN, heute, null)
        assertEquals(0, BigDecimal("50").compareTo(db.tagebuchDao().nachId(id)?.menge))
    }

    /** „Zuletzt“ liest nach dem Anlegen, nicht nach dem Tag: Nachgetragenes ist das Jüngste (Regel 38). */
    @Test
    fun juengsteNachAnlegen() = runTest {
        var t = 0L
        val r = TagebuchRepository(db) { ++t }
        val a = r.frei(heute, Mahlzeit.SNACK, "A", 100, null, null, null)
        val b = r.frei(heute.minusDays(3), Mahlzeit.SNACK, "B", 100, null, null, null)
        assertEquals(listOf(b, a), r.juengste().first().map { it.id })
    }

    /** Regel 47: je Zutat und je Strichcode Menge und Einheit des jüngsten Eintrags. */
    @Test
    fun letzteMengen() = runTest {
        hafer()
        var t = 0L
        val r = TagebuchRepository(db) { ++t }
        r.ausZutat(heute, Mahlzeit.FRUEHSTUECK, "z-hafer", BigDecimal("50"), MeasureUnit.GRAM)
        r.ausZutat(heute.minusDays(5), Mahlzeit.FRUEHSTUECK, "z-hafer", BigDecimal("80"), MeasureUnit.GRAM)
        val p = packung(mapOf(Nutrient.ENERGY_KJ to kjAus(400))).copy(strichcode = "4000000000017")
        r.ausPackung(heute, Mahlzeit.SNACK, "Riegel", BigDecimal("30"), MeasureUnit.GRAM, p)
        r.ausPackung(heute, Mahlzeit.SNACK, "Riegel", BigDecimal("45"), MeasureUnit.GRAM, p)
        r.ausPackung(heute, Mahlzeit.SNACK, "Ohne Code", BigDecimal("70"), MeasureUnit.GRAM, p.copy(strichcode = null))
        val l = r.letzteMengen().first()
        // Das jüngst angelegte zählt, nicht der jüngste Tag
        assertEquals("80" to MeasureUnit.GRAM, l.zutat.getValue("z-hafer").let { it.menge.toPlainString() to it.einheit })
        assertEquals(setOf("4000000000017"), l.strichcode.keys)
        assertEquals(0, BigDecimal("45").compareTo(l.strichcode.getValue("4000000000017").menge))
    }

    // --- Regel 43: alle Nährwerte, Herkunft und „geschätzt“ (V2) ---

    private suspend fun hafer(stueckG: BigDecimal? = null) = db.zutatDao().upsert(
        ZutatEntity(
            id = "z-hafer", canonicalName = "Haferflocken", nutrientBasis = NutrientBasis.PER_100_G, pieceWeightG = stueckG,
            energyKj = BigDecimal("1500"), protein = BigDecimal("13"), carbs = BigDecimal("59"), fat = BigDecimal("7"),
            fiber = BigDecimal("10"), salt = BigDecimal("0.02"), nutrientSource = "BLS 4.0 (MRI): Haferflocken",
            zusatz = ZusatzNaehrwerte(eisen = BigDecimal("4"), magnesium = BigDecimal("130")), herkunftCode = "C133000",
            createdAt = 1, updatedAt = 1,
        ),
    )

    private fun BigDecimal?.ist(erwartet: String) = assertEquals(0, BigDecimal(erwartet).compareTo(assertNotNull(this)), "$this ≠ $erwartet")

    @Test
    fun ausZutatHaeltAlleWerteUndDieHerkunft() = runTest {
        hafer()
        val e = assertNotNull(db.tagebuchDao().nachId(assertNotNull(repo.ausZutat(heute, Mahlzeit.FRUEHSTUECK, "z-hafer", BigDecimal("50"), MeasureUnit.GRAM))))
        e.ballaststoffe.ist("5")
        e.salz.ist("0.01")
        e.zusatz.eisen.ist("2")
        e.zusatz.magnesium.ist("65")
        assertNull(e.zusatz.vitaminC, "unbekannt bleibt unbekannt")
        assertEquals(NaehrwertHerkunft.BLS, e.herkunft)
        assertEquals("C133000", e.herkunftCode)
        assertFalse(e.geschaetzt)
        assertNull(e.unvollstaendig)
        assertEquals(e.naehrwerte().weitere[Nutrient.IRON_MG], e.zusatz.eisen)
    }

    @Test
    fun aendernSkaliertAuchDieUebrigenWerte() = runTest {
        hafer()
        val id = assertNotNull(repo.ausZutat(heute, Mahlzeit.FRUEHSTUECK, "z-hafer", BigDecimal("50"), MeasureUnit.GRAM))
        repo.aendern(id, BigDecimal("100"), Mahlzeit.FRUEHSTUECK, heute, null)
        val e = assertNotNull(db.tagebuchDao().nachId(id))
        e.ballaststoffe.ist("10")
        e.salz.ist("0.02")
        e.zusatz.eisen.ist("4")
        assertEquals(NaehrwertHerkunft.BLS, e.herkunft)
    }

    @Test
    fun stueckMitNeuemGewichtIstGeschaetzt() = runTest {
        hafer()
        val erst = repo.ausZutat(heute, Mahlzeit.SNACK, "z-hafer", BigDecimal.ONE, MeasureUnit.PIECE, stueckG = BigDecimal("40"))
        assertTrue(assertNotNull(db.tagebuchDao().nachId(assertNotNull(erst))).geschaetzt, "Gewicht je Stück war der Zutat neu")
        val dann = repo.ausZutat(heute, Mahlzeit.SNACK, "z-hafer", BigDecimal.ONE, MeasureUnit.PIECE, stueckG = BigDecimal("40"))
        assertFalse(assertNotNull(db.tagebuchDao().nachId(assertNotNull(dann))).geschaetzt, "die Zutat kennt das Gewicht jetzt")
    }

    @Test
    fun herkunftJeWeg() = runTest {
        db.bestand()
        suspend fun herkunft(id: String?) = assertNotNull(db.tagebuchDao().nachId(assertNotNull(id)))
        assertEquals(NaehrwertHerkunft.REZEPT, herkunft(repo.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE)).herkunft)
        db.planEintragDao().upsert(plan("p1", heute, "Abendessen", "r1"))
        assertEquals(NaehrwertHerkunft.REZEPT, herkunft(repo.ausPlan("p1")).herkunft)
        val frei = herkunft(repo.frei(heute, Mahlzeit.SNACK, "Kuchen", 300, null, null, null))
        assertEquals(NaehrwertHerkunft.EIGENE_ANGABE, frei.herkunft)
        assertFalse(frei.geschaetzt)
        val foto = herkunft(repo.frei(heute, Mahlzeit.SNACK, "Nudeln", 600, null, null, null, geschaetzt = true))
        assertEquals(NaehrwertHerkunft.KI_SCHAETZUNG, foto.herkunft)
        assertTrue(foto.geschaetzt)
        val p = packung(mapOf(Nutrient.ENERGY_KJ to kjAus(400), Nutrient.FIBER_G to BigDecimal("6")), strichcode = "4000000000001")
        val packung = herkunft(repo.ausPackung(heute, Mahlzeit.SNACK, "Müsli", BigDecimal("50"), MeasureUnit.GRAM, p))
        assertEquals(NaehrwertHerkunft.OPEN_FOOD_FACTS, packung.herkunft)
        assertEquals("4000000000001", packung.herkunftCode)
        packung.ballaststoffe.ist("3")
    }

    @Test
    fun freiAendernBehaeltUebrigeWerteBisJemandTippt() = runTest {
        val p = packung(mapOf(Nutrient.ENERGY_KJ to kjAus(400), Nutrient.FIBER_G to BigDecimal("6")), strichcode = "4000000000001")
        val id = assertNotNull(repo.ausPackung(heute, Mahlzeit.SNACK, "Müsli", BigDecimal("50"), MeasureUnit.GRAM, p))
        // Neue Menge, Felder nur umgerechnet: übrige Werte im Verhältnis, Herkunft bleibt
        repo.aendern(id, BigDecimal("100"), Mahlzeit.SNACK, heute, Tagebuch.freiWerte(400, null, null, null), freiGetippt = false)
        val doppelt = assertNotNull(db.tagebuchDao().nachId(id))
        doppelt.ballaststoffe.ist("6")
        assertEquals(NaehrwertHerkunft.OPEN_FOOD_FACTS, doppelt.herkunft)
        // Getippte Werte gelten allein
        repo.aendern(id, null, Mahlzeit.SNACK, heute, Tagebuch.freiWerte(350, null, null, null), freiGetippt = true)
        val getippt = assertNotNull(db.tagebuchDao().nachId(id))
        assertNull(getippt.ballaststoffe)
        assertEquals(NaehrwertHerkunft.EIGENE_ANGABE, getippt.herkunft)
        assertNull(getippt.herkunftCode)
        assertEquals(350, kcal(getippt))
    }

    /**
     * Regel 43: Ein Rezepteintrag von vor Datenbank 12 kennt nur „Energie unvollständig“. Seine Makros gelten dann auch als
     * lückenhaft, auch nachdem der Nachtrag Lücken bei anderen Nährstoffen eingetragen hat.
     */
    @Test
    fun alterRezepteintragOhneLueckenHatMakrosNurTeilweise() {
        val makros = setOf(Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G)
        val alt = TagebuchEintragEntity(
            id = "alt", datum = heute, mahlzeit = "ABENDESSEN", art = TagebuchArt.REZEPT, name = "Eintopf", energieKj = kjAus(600),
            eiweiss = BigDecimal("30"), kohlenhydrate = BigDecimal("60"), fett = BigDecimal("20"), vollstaendig = false, createdAt = 1, updatedAt = 1,
        )
        assertEquals(makros, alt.naehrwerte().luecken)
        assertTrue(makros.none { alt.naehrwerte().kennt(it) })
        assertEquals(makros + Nutrient.IRON_MG, alt.copy(unvollstaendig = Nutrient.IRON_MG.schluessel).naehrwerte().luecken, "nach dem Nachtrag")
        assertEquals(makros - Nutrient.FAT_G, alt.copy(fett = null).naehrwerte().luecken, "ganz unbekannt ist keine Lücke")
        // Alles andere bleibt, wie es festgehalten ist
        assertEquals(emptySet(), alt.copy(vollstaendig = true).naehrwerte().luecken)
        assertEquals(emptySet(), alt.copy(herkunft = NaehrwertHerkunft.REZEPT).naehrwerte().luecken)
        assertEquals(setOf(Nutrient.ENERGY_KJ), alt.copy(unvollstaendig = Nutrient.ENERGY_KJ.schluessel).naehrwerte().luecken, "seit Version 12")
        assertEquals(setOf(Nutrient.FAT_G), alt.copy(unvollstaendig = Nutrient.FAT_G.schluessel).naehrwerte().luecken)
    }

    /** Seit Version 12 steht eine unvollständige Energie immer in den Lücken; daran hängt die Erkennung alter Einträge. */
    @Test
    fun neuerRezepteintragMitUnvollstaendigerEnergieMerktSie() = runTest {
        db.bestand()
        db.zutatDao().upsert(ZutatEntity(id = "z-x", canonicalName = "Unbekannt", createdAt = 1, updatedAt = 1))
        db.rezeptZutatDao().upsert(RezeptZutatEntity("l2", "r1", "z-x", BigDecimal("10"), MeasureUnit.GRAM, 1, null, false))
        val e = assertNotNull(db.tagebuchDao().nachId(assertNotNull(repo.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE))))
        assertFalse(e.vollstaendig)
        assertTrue(Nutrient.ENERGY_KJ in lueckenAus(e.unvollstaendig))
    }

    @Test
    fun rezeptMitTeilweiseBekanntenWertenMerktLuecken() = runTest {
        db.bestand()
        hafer()
        db.zutatDao().upsert(ZutatEntity(id = "z-x", canonicalName = "Gewürz", nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("100"), createdAt = 1, updatedAt = 1))
        db.rezeptZutatDao().upsert(RezeptZutatEntity("l2", "r1", "z-hafer", BigDecimal("100"), MeasureUnit.GRAM, 1, null, false))
        db.rezeptZutatDao().upsert(RezeptZutatEntity("l3", "r1", "z-x", BigDecimal("10"), MeasureUnit.GRAM, 2, null, false))
        val e = assertNotNull(db.tagebuchDao().nachId(assertNotNull(repo.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE))))
        val luecken = e.naehrwerte().luecken
        assertTrue(Nutrient.PROTEIN_G in luecken && Nutrient.IRON_MG in luecken && Nutrient.FIBER_G in luecken, "$luecken")
        assertFalse(Nutrient.ENERGY_KJ in luecken)
        assertTrue(e.vollstaendig)
        e.zusatz.eisen.ist("2") // 100 g Hafer ÷ 2 Portionen
    }
}
