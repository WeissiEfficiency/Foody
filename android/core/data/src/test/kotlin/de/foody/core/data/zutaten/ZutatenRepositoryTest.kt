package de.foody.core.data.zutaten

import android.content.Context
import androidx.room.Room
import de.foody.api.protocol.RecordType
import de.foody.api.protocol.ZahlGrenzen
import de.foody.core.data.db.EinkaufsartikelEntity
import de.foody.core.data.db.EinkaufslisteEntity
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.RezeptEntity
import de.foody.core.data.db.RezeptZutatEntity
import de.foody.core.data.db.SyncZustandEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.domain.IngredientCatalog
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.NutritionResult
import de.foody.domain.TagebuchArt
import de.foody.domain.ZutatArt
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
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Schreiben im Zutatenkatalog: anlegen, speichern (nur geänderte Felder), löschen, zusammenführen, vereinheitlichen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ZutatenRepositoryTest {
    private val kontext: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var db: FoodyDatenbank
    private lateinit var repo: ZutatenRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(kontext, FoodyDatenbank::class.java).addCallback(FoodyDatenbank.CALLBACK)
            .allowMainThreadQueries().build()
        repo = ZutatenRepository(db) { 10L }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun zutat(id: String, name: String, aendern: (ZutatEntity) -> ZutatEntity = { it }): ZutatEntity {
        val z = aendern(ZutatEntity(id = id, canonicalName = name, createdAt = 1, updatedAt = 1))
        db.zutatDao().upsert(z)
        return z
    }

    private suspend fun rezept(id: String, zutatId: String) {
        db.rezeptDao().upsert(
            RezeptEntity(
                id = id, name = "Rezept $id", defaultServings = 2, prepMinutes = null, cookMinutes = null, imageUri = null,
                notes = null, tags = "", archivedAt = null, createdAt = 1, updatedAt = 1,
            ),
        )
        db.rezeptZutatDao().upsert(RezeptZutatEntity("$id-l", id, zutatId, BigDecimal.ONE, MeasureUnit.GRAM, 0, null, false))
    }

    private suspend fun gespeichert(id: String) = assertNotNull(db.zutatDao().nachId(id))

    private suspend fun syncAn() = db.syncDao().upsertZustand(SyncZustandEntity(active = true, serverUrl = "https://foody.example"))

    // --- anlegen ---

    @Test
    fun anlegenRaetKategorie() = runTest {
        val e = assertIs<ZutatErgebnis.Gespeichert>(repo.anlegen("  Paprika "))
        val z = gespeichert(e.id)
        assertEquals("Paprika", z.canonicalName)
        assertEquals(IngredientCatalog.guessCategory("Paprika"), z.category)
        assertFalse(z.id.startsWith("seed-"))
    }

    @Test
    fun anlegenNameVergeben() = runTest {
        zutat("seed-reis", "Reis")
        assertEquals(ZutatErgebnis.NameVergeben("seed-reis", "Reis"), repo.anlegen("reis"))
        assertEquals(1, db.zutatDao().alle().size)
    }

    // --- speichern ---

    @Test
    fun speichernNurGeaenderteFelder() = runTest {
        val z = zutat("seed-reis", "Reis") { it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1502")) }
        val vorher = ZutatEntwurf.aus(z)
        assertEquals(ZutatErgebnis.Gespeichert("seed-reis"), repo.speichern("seed-reis", vorher, vorher.copy(dichte = "0,85")))
        val neu = gespeichert("seed-reis")
        assertEquals(BigDecimal("0.85"), neu.densityGPerMl)
        assertEquals(BigDecimal("1502"), neu.energyKj)
        assertEquals(10L, neu.updatedAt)
    }

    @Test
    fun syncStandBleibt() = runTest {
        val z = zutat("z", "Reis")
        val vorher = ZutatEntwurf.aus(z)
        db.zutatDao().upsert(z.copy(pieceWeightG = BigDecimal("50"))) // kam per Sync, während der Editor offen war
        repo.speichern("z", vorher, vorher.copy(dichte = "1"))
        assertEquals(BigDecimal("50"), gespeichert("z").pieceWeightG)
    }

    @Test
    fun kcalGeaendertWirdKj() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "Würze"))
        repo.speichern("z", vorher, vorher.copy(kcal = "100"))
        val z = gespeichert("z")
        assertEquals(0, z.energyKj?.compareTo(BigDecimal("418.4")))
        assertEquals(NutrientBasis.PER_100_G, z.nutrientBasis)
        assertEquals("Eigene Angabe", z.nutrientSource)
    }

    @Test
    fun quelleVomNutzerBleibt() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "Würze"))
        repo.speichern("z", vorher, vorher.copy(kcal = "100", quelle = "Packung"))
        assertEquals("Packung", gespeichert("z").nutrientSource)
    }

    @Test
    fun alleNaehrwerteLeer() = runTest {
        val z = zutat("z", "Würze") {
            it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("100"), protein = BigDecimal("1"), nutrientSource = "BLS")
        }
        val vorher = ZutatEntwurf.aus(z)
        repo.speichern("z", vorher, vorher.copy(kcal = "", eiweiss = ""))
        val neu = gespeichert("z")
        assertNull(neu.energyKj)
        assertNull(neu.protein)
        assertNull(neu.nutrientBasis)
        assertNull(neu.nutrientSource)
    }

    @Test
    fun eigenenNamenUmschreiben() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "reis"))
        assertEquals(ZutatErgebnis.Gespeichert("z"), repo.speichern("z", vorher, vorher.copy(name = "Reis")))
        assertEquals("Reis", gespeichert("z").canonicalName)
    }

    @Test
    fun nameVergebenAuchUmlaute() = runTest {
        zutat("a", "Äpfel")
        val vorher = ZutatEntwurf.aus(zutat("b", "Birne"))
        assertEquals(ZutatErgebnis.NameVergeben("a", "Äpfel"), repo.speichern("b", vorher, vorher.copy(name = "äpfel")))
        assertEquals("Birne", gespeichert("b").canonicalName)
    }

    @Test
    fun strichcodeVergeben() = runTest {
        zutat("a", "Saft") { it.copy(barcode = "4001234567890") }
        val vorher = ZutatEntwurf.aus(zutat("b", "Milch"))
        assertEquals(ZutatErgebnis.StrichcodeVergeben("a", "Saft"), repo.speichern("b", vorher, vorher.copy(strichcode = "4001234567890")))
        assertNull(gespeichert("b").barcode)
    }

    @Test
    fun ungueltigSpeichertNichts() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "Würze"))
        val e = assertIs<ZutatErgebnis.Ungueltig>(repo.speichern("z", vorher, vorher.copy(kcal = "5000", dichte = "1")))
        assertEquals(setOf(ZutatFeld.KCAL), e.fehler.keys)
        assertNull(gespeichert("z").densityGPerMl)
    }

    @Test
    fun zeileWegNichtGefunden() = runTest {
        val vorher = ZutatEntwurf.aus(ZutatEntity(id = "weg", canonicalName = "Weg", createdAt = 1, updatedAt = 1))
        assertEquals(ZutatErgebnis.NichtGefunden, repo.speichern("weg", vorher, vorher.copy(dichte = "1")))
    }

    // --- löschen ---

    @Test
    fun loeschenUnbenutzt() = runTest {
        zutat("z", "Würze")
        assertEquals(ZutatErgebnis.Geloescht, repo.loeschen("z"))
        assertNull(db.zutatDao().nachId("z"))
    }

    @Test
    fun loeschenLoestEinkaufsartikel() = runTest {
        syncAn()
        zutat("z", "Würze")
        db.einkaufslisteDao().upsert(EinkaufslisteEntity("l1", "Woche", createdAt = 1, updatedAt = 1))
        db.einkaufsartikelDao().upsert(EinkaufsartikelEntity(id = "a1", listId = "l1", ingredientId = "z", name = "Würze", sortOrder = 0))
        db.syncDao().outbox().forEach { db.syncDao().loeschenOutbox(it.type, it.recordId) }

        assertEquals(ZutatErgebnis.Geloescht, repo.loeschen("z"))

        val a1 = db.einkaufsartikelDao().nachId("a1")
        assertNull(a1?.ingredientId)
        assertEquals("Würze", a1?.name)
        assertEquals(
            setOf("ingredient" to "z", "shopping_item" to "a1"),
            db.syncDao().outbox().map { it.type to it.recordId }.toSet(),
        )
    }

    @Test
    fun loeschenBenutzt() = runTest {
        zutat("z", "Würze")
        rezept("r1", "z")
        rezept("r2", "z")
        assertEquals(ZutatErgebnis.InVerwendung(2), repo.loeschen("z"))
        gespeichert("z")
    }

    // --- zusammenführen ---

    @Test
    fun zusammenfuehrenHaengtAllesUm() = runTest {
        syncAn()
        zutat("alt", "Zwiebeln") { it.copy(densityGPerMl = BigDecimal("0.9")) }
        zutat("neu", "Zwiebel")
        rezept("r1", "alt")
        db.einkaufslisteDao().upsert(EinkaufslisteEntity("l1", "Woche", createdAt = 1, updatedAt = 1))
        db.einkaufsartikelDao().upsert(EinkaufsartikelEntity(id = "a1", listId = "l1", ingredientId = "alt", name = "Zwiebeln", sortOrder = 0))
        db.tagebuchDao().upsert(
            TagebuchEintragEntity(
                "t1", LocalDate.of(2026, 10, 26), "ABENDESSEN", TagebuchArt.ZUTAT, "Zwiebeln", zutatId = "alt",
                createdAt = 1, updatedAt = 1,
            ),
        )
        db.syncDao().outbox().forEach { db.syncDao().loeschenOutbox(it.type, it.recordId) }

        assertEquals(ZutatErgebnis.Zusammengefuehrt("neu", "Zwiebel"), repo.zusammenfuehren("alt", "neu"))

        assertEquals("neu", db.rezeptZutatDao().nachRezept("r1").single().ingredientId)
        assertEquals("neu", db.einkaufsartikelDao().nachId("a1")?.ingredientId)
        assertEquals("neu", db.tagebuchDao().nachId("t1")?.zutatId)
        assertEquals(BigDecimal("0.9"), gespeichert("neu").densityGPerMl)
        assertNull(db.zutatDao().nachId("alt"))
        val outbox = db.syncDao().outbox().associate { (it.type to it.recordId) to it.deleted }
        assertEquals(false, outbox[RecordType.RECIPE.wire to "r1"])
        assertEquals(true, outbox[RecordType.INGREDIENT.wire to "alt"])
    }

    @Test
    fun zusammenfuehrenMitEntwurf() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("alt", "Zwiebeln"))
        zutat("neu", "Zwiebel")
        repo.zusammenfuehren("alt", "neu", vorher to vorher.copy(kcal = "200", name = "Zwiebel"))
        assertEquals(0, gespeichert("neu").energyKj?.compareTo(NutritionResult.kcalToKj(BigDecimal(200))))
        assertNull(db.zutatDao().nachId("alt"))
    }

    // --- vereinheitlichen ---

    @Test
    fun vereinheitlichenWieVorschau() = runTest {
        val c = IngredientCatalog.canonicalName("Zwiebeln")
        zutat("a", "Zwiebeln") { it.copy(category = "Obst & Gemüse") }
        zutat("b", "zwiebeln") { it.copy(category = "Obst & Gemüse") }
        rezept("r1", "b")
        val vorschau = repo.vereinheitlichenVorschau()
        assertEquals(2, vorschau.size)
        assertEquals(vorschau.angepassteZutaten(), repo.vereinheitlichen())
        assertEquals(listOf("a" to c), db.zutatDao().alle().map { it.id to it.canonicalName })
        assertEquals("a", db.rezeptZutatDao().nachRezept("r1").single().ingredientId)
        assertTrue(repo.vereinheitlichenVorschau().isEmpty())
    }

    @Test
    fun zusammenfuehrenGleicheOderFehlendeIds() = runTest {
        zutat("a", "Zwiebel")
        assertEquals(ZutatErgebnis.NichtGefunden, repo.zusammenfuehren("a", "a"))
        assertEquals(ZutatErgebnis.NichtGefunden, repo.zusammenfuehren("a", "fehlt"))
        assertEquals(ZutatErgebnis.NichtGefunden, repo.zusammenfuehren("fehlt", "a"))
        assertTrue(db.zutatDao().nachId("a") != null)
    }

    // --- aus dem Gesamtreview ---

    @Test
    fun alteUmlautDubletteBlockiertSpeichernNicht() = runTest {
        // Der Namensindex ist binär, der Sync vergleicht mit NOCASE: „Äpfel“ und „äpfel“ können nebeneinander stehen
        zutat("a", "Äpfel")
        val vorher = ZutatEntwurf.aus(zutat("b", "äpfel"))
        assertEquals(ZutatErgebnis.Gespeichert("b"), repo.speichern("b", vorher, vorher.copy(dichte = "0,6")))
        assertEquals(BigDecimal("0.6"), gespeichert("b").densityGPerMl)
    }

    @Test
    fun kcalMitVielenStellenBleibtInDenSyncGrenzen() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "Würze"))
        assertEquals(ZutatErgebnis.Gespeichert("z"), repo.speichern("z", vorher, vorher.copy(kcal = "1,123456789012345678")))
        val kj = assertNotNull(gespeichert("z").energyKj)
        assertTrue(ZahlGrenzen.imRahmen(kj), "kJ $kj")
    }

    @Test
    fun loeschenFehltNichtGefunden() = runTest {
        assertEquals(ZutatErgebnis.NichtGefunden, repo.loeschen("fehlt"))
    }

    @Test
    fun zusammenfuehrenMitUngueltigemEntwurf() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("alt", "Zwiebeln"))
        zutat("neu", "Zwiebel")
        val e = assertIs<ZutatErgebnis.Ungueltig>(repo.zusammenfuehren("alt", "neu", vorher to vorher.copy(kcal = "5000")))
        assertEquals(setOf(ZutatFeld.KCAL), e.fehler.keys)
        gespeichert("alt")
    }

    @Test
    fun zusammenfuehrenMitVergebenemStrichcode() = runTest {
        zutat("c", "Saft") { it.copy(barcode = "4001234567890") }
        val vorher = ZutatEntwurf.aus(zutat("alt", "Zwiebeln"))
        zutat("neu", "Zwiebel")
        assertEquals(
            ZutatErgebnis.StrichcodeVergeben("c", "Saft"),
            repo.zusammenfuehren("alt", "neu", vorher to vorher.copy(strichcode = "4001234567890")),
        )
        gespeichert("alt")
        assertNull(gespeichert("neu").barcode)
    }

    @Test
    fun vereinheitlichenUeberschreibtMitgebrachteKategorieNicht() = runTest {
        zutat("a", "Gemüsezwiebel") { it.copy(category = "Eigene Abteilung") }
        zutat("b", "Zwiebel")
        assertEquals(1, repo.vereinheitlichen())
        assertEquals("Eigene Abteilung", gespeichert("b").category)
        assertNull(db.zutatDao().nachId("a"))
    }

    // --- Packung scannen (Phase 6e3) ---

    private fun packung(
        werte: Map<Nutrient, BigDecimal>,
        basis: NutrientBasis? = NutrientBasis.PER_100_G,
        strichcode: String? = null,
        quelle: String = "Open Food Facts",
    ) = Packungswerte(name = "Haferflocken", basis = basis, werte = werte, strichcode = strichcode, quelle = quelle)

    @Test
    fun scanKcalUnveraendertGenaueKj() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "Hafer"))
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500"), Nutrient.PROTEIN_G to BigDecimal("13.5")))
        val (nachher, _) = vorher.mitPackung(p)
        assertEquals("359", nachher.kcal)
        assertEquals(ZutatErgebnis.Gespeichert("z"), repo.speichern("z", vorher, nachher, scan = p))
        val z = gespeichert("z")
        assertEquals(BigDecimal("1500"), z.energyKj)
        assertEquals(BigDecimal("13.5"), z.protein)
        assertEquals(NutrientBasis.PER_100_G, z.nutrientBasis)
        assertEquals("Open Food Facts", z.nutrientSource)
    }

    @Test
    fun scanMitGleichemKcalTextUebernimmtGenaueKj() = runTest {
        // 1502 kJ und 1500 kJ ergeben beide „359 kcal“ – der Text ändert sich nicht, der Packungswert gilt trotzdem
        val vorher = ZutatEntwurf.aus(zutat("z", "Hafer") { it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1502")) })
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")))
        val (nachher, _) = vorher.mitPackung(p)
        assertEquals(vorher.kcal, nachher.kcal)
        assertEquals(ZutatErgebnis.Gespeichert("z"), repo.speichern("z", vorher, nachher, scan = p))
        assertEquals(BigDecimal("1500"), gespeichert("z").energyKj)
        assertEquals("Open Food Facts", gespeichert("z").nutrientSource)
    }

    /**
     * Regel 42 im Editor: Eine gescannte Packung anderer Herkunft ersetzt die übrigen Nährwerte – ihre gesättigten
     * Fettsäuren und ihr Natrium kommen dazu, die BLS-Mikros des alten Lebensmittels fallen weg; Code und Marke folgen.
     */
    @Test
    fun scanImEditorErsetztUebrigeWerte() = runTest {
        val vorher = ZutatEntwurf.aus(
            zutat("z", "Joghurt") {
                it.copy(
                    nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("270"), nutrientSource = "BLS 4.0 (MRI): Joghurt",
                    herkunftCode = "M141000", zusatz = ZusatzNaehrwerte(calcium = BigDecimal("120"), gesaettigteFettsaeuren = BigDecimal("2.1")),
                )
            },
        )
        val p = packung(
            mapOf(Nutrient.ENERGY_KJ to BigDecimal("250"), Nutrient.SATURATED_FAT_G to BigDecimal("1.9"), Nutrient.SODIUM_MG to BigDecimal("40")),
            strichcode = "4001234567890",
        ).copy(marke = "Weihenstephan")
        val (nachher, _) = vorher.mitPackung(p)
        repo.speichern("z", vorher, nachher, scan = p)
        val z = gespeichert("z")
        assertEquals(ZusatzNaehrwerte(gesaettigteFettsaeuren = BigDecimal("1.9"), natrium = BigDecimal("40")), z.zusatz)
        assertEquals("4001234567890", z.herkunftCode)
        assertEquals("Weihenstephan", z.marke)
    }

    /** Basis im Editor gewechselt (je 100 g → je 100 ml): Übrige Nährwerte und Code galten für die alte Basis. */
    @Test
    fun basiswechselImEditorLeertUebrigeWerte() = runTest {
        val vorher = ZutatEntwurf.aus(
            zutat("z", "Joghurt") {
                it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("270"), herkunftCode = "M141000", zusatz = ZusatzNaehrwerte(calcium = BigDecimal("120")))
            },
        )
        repo.speichern("z", vorher, vorher.copy(basis = NutrientBasis.PER_100_ML))
        assertEquals(ZusatzNaehrwerte(), gespeichert("z").zusatz)
        assertNull(gespeichert("z").herkunftCode)
    }

    /**
     * Regel 42: Was der Editor vor dem Speichern als Art, Marke und Herkunft nennt ([angabenNach]), steht danach so in der
     * Datenbank – für jede Art, Werte und Quelle zu ändern.
     */
    @Test
    fun angabenVorDemSpeichernStimmen() = runTest {
        val scan = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")), strichcode = "4001234567890").copy(marke = "Kölln")
        data class Fall(val was: String, val herkunft: NaehrwertHerkunft?, val art: ZutatArt, val scan: Packungswerte?, val aendern: (ZutatEntwurf) -> ZutatEntwurf)
        val eigen = NaehrwertHerkunft.EIGENE_ANGABE
        val faelle = listOf(
            Fall("unverändert", NaehrwertHerkunft.BLS, ZutatArt.ZUTAT, null) { it },
            Fall("nur Name", NaehrwertHerkunft.BLS, ZutatArt.ZUTAT, null) { it.copy(name = "Hafer fein") },
            Fall("Wert von Hand", eigen, ZutatArt.ZUTAT, null) { it.copy(kcal = "300") },
            Fall("Basis von Hand", eigen, ZutatArt.ZUTAT, null) { it.copy(basis = NutrientBasis.PER_100_ML) },
            Fall("Quelle von Hand", eigen, ZutatArt.ZUTAT, null) { it.copy(quelle = "Kochbuch") },
            Fall("Quelle geleert", null, ZutatArt.ZUTAT, null) { it.copy(quelle = "") },
            Fall("Werte geleert", null, ZutatArt.ZUTAT, null) { it.copy(kcal = "") },
            Fall("Strichcode dazu", NaehrwertHerkunft.BLS, ZutatArt.PRODUKT, null) { it.copy(strichcode = "4001234567891") },
            Fall("Packung", NaehrwertHerkunft.OPEN_FOOD_FACTS, ZutatArt.PRODUKT, scan) { it.mitPackung(scan).first },
            Fall("Packung, dann Quelle von Hand", eigen, ZutatArt.PRODUKT, scan) { it.mitPackung(scan).first.copy(quelle = "Etikett") },
        )
        faelle.forEachIndexed { i, f ->
            val z = zutat("z$i", "Hafer $i") {
                it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1400"), nutrientSource = "BLS 4.0 (MRI): Hafer")
            }
            val geladen = gespeichert(z.id)
            val vorher = ZutatEntwurf.aus(geladen)
            val nachher = f.aendern(vorher)
            val angaben = geladen.angabenNach(vorher, nachher, f.scan)
            assertEquals(ZutatErgebnis.Gespeichert(z.id), repo.speichern(z.id, vorher, nachher, f.scan), f.was)
            val neu = gespeichert(z.id)
            assertEquals(f.herkunft to f.art, angaben.herkunft to angaben.art, f.was)
            assertEquals(Triple(neu.naehrwertHerkunft, neu.art, neu.marke), Triple(angaben.herkunft, angaben.art, angaben.marke), f.was)
            assertEquals(neu.energyKj != null, angaben.mitWerten, f.was)
            assertEquals(NaehrwertHerkunft.BLS, angaben.bisher, f.was)
            repo.loeschen(z.id)
        }
    }

    @Test
    fun scanKcalGeaendertRechnet() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "Hafer"))
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")))
        val (nachher, _) = vorher.mitPackung(p)
        repo.speichern("z", vorher, nachher.copy(kcal = "360"), scan = p)
        assertEquals(0, kjAusKcal(BigDecimal(360)).compareTo(gespeichert("z").energyKj))
    }

    @Test
    fun scanKcalMitLeerzeichenGenaueKj() = runTest {
        val vorher = ZutatEntwurf.aus(zutat("z", "Hafer"))
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")))
        val (nachher, _) = vorher.mitPackung(p)
        repo.speichern("z", vorher, nachher.copy(kcal = "359 "), scan = p)
        assertEquals(BigDecimal("1500"), gespeichert("z").energyKj)
    }

    @Test
    fun zusammenfuehrenNachScanWieSpeichern() = runTest {
        // Erneuter Scan einer OFF-Zutat, dann zusammenführen: genaue kJ und Quelle wie beim Speichern
        val z = zutat("alt", "Haferflocken") {
            it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1400"), nutrientSource = "Open Food Facts")
        }
        zutat("neu", "Hafer")
        val vorher = ZutatEntwurf.aus(z)
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1502")))
        val (nachher, _) = vorher.mitPackung(p)
        assertEquals(ZutatErgebnis.Zusammengefuehrt("neu", "Hafer"), repo.zusammenfuehren("alt", "neu", vorher to nachher, scan = p))
        val ziel = gespeichert("neu")
        assertEquals(BigDecimal("1502"), ziel.energyKj)
        assertEquals("Open Food Facts", ziel.nutrientSource)
    }

    @Test
    fun erneuterScanBehaeltQuelle() = runTest {
        val z = zutat("z", "Hafer") {
            it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1400"), fat = BigDecimal("6"), nutrientSource = "Open Food Facts")
        }
        val vorher = ZutatEntwurf.aus(z)
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500"), Nutrient.FAT_G to BigDecimal("7")))
        val (nachher, _) = vorher.mitPackung(p)
        assertEquals(vorher.quelle, nachher.quelle)
        repo.speichern("z", vorher, nachher.copy(fett = "7,5"), scan = p)
        val neu = gespeichert("z")
        assertEquals("Open Food Facts", neu.nutrientSource)
        assertEquals(BigDecimal("1500"), neu.energyKj)
        assertEquals(BigDecimal("7.5"), neu.fat)
    }

    @Test
    fun fotoScanUeberOffSetztFotoQuelle() = runTest {
        val z = zutat("z", "Hafer") { it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1400"), nutrientSource = "Open Food Facts") }
        val vorher = ZutatEntwurf.aus(z)
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")), basis = null, quelle = "Packung (Foto)")
        repo.speichern("z", vorher, vorher.mitPackung(p).first, scan = p)
        assertEquals("Packung (Foto)", gespeichert("z").nutrientSource)
    }

    @Test
    fun ohneScanWeiterEigeneAngabe() = runTest {
        val z = zutat("z", "Hafer") { it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1400"), nutrientSource = "Open Food Facts") }
        val vorher = ZutatEntwurf.aus(z)
        repo.speichern("z", vorher, vorher.copy(eiweiss = "12"))
        assertEquals(EIGENE_ANGABE, gespeichert("z").nutrientSource)
    }

    @Test
    fun scanOhneUebernommeneQuelleEigeneAngabe() = runTest {
        val z = zutat("z", "Hafer") { it.copy(nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1400"), nutrientSource = "BLS") }
        val vorher = ZutatEntwurf.aus(z)
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")))
        repo.speichern("z", vorher, vorher.copy(fett = "2"), scan = p)
        assertEquals(EIGENE_ANGABE, gespeichert("z").nutrientSource)
    }

    @Test
    fun anlegenMitPackung() = runTest {
        val p = packung(
            mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500"), Nutrient.CARBS_G to BigDecimal("58.7"), Nutrient.SALT_G to BigDecimal("0.02")),
            basis = NutrientBasis.PER_100_ML, strichcode = "4001234567890",
        )
        val e = assertIs<ZutatErgebnis.Gespeichert>(repo.anlegen(" Hafer ", p))
        val z = gespeichert(e.id)
        assertEquals("Hafer", z.canonicalName)
        assertEquals(NutrientBasis.PER_100_ML, z.nutrientBasis)
        assertEquals(BigDecimal("1500"), z.energyKj)
        assertEquals(BigDecimal("58.7"), z.carbs)
        assertEquals(BigDecimal("0.02"), z.salt)
        assertNull(z.fat)
        assertEquals("Open Food Facts", z.nutrientSource)
        assertEquals("4001234567890", z.barcode)
        assertEquals(IngredientCatalog.guessCategory("Hafer"), z.category)
    }

    @Test
    fun anlegenMitPackungOhneBasis() = runTest {
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")), basis = null, quelle = "Packung (Foto)")
        val z = gespeichert(assertIs<ZutatErgebnis.Gespeichert>(repo.anlegen("Hafer", p)).id)
        assertEquals(NutrientBasis.PER_100_G, z.nutrientBasis)
        assertEquals("Packung (Foto)", z.nutrientSource)
        assertNull(z.barcode)
    }

    @Test
    fun anlegenStrichcodeVergeben() = runTest {
        zutat("a", "Saft") { it.copy(barcode = "4001234567890") }
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")), strichcode = "4001234567890")
        val z = gespeichert(assertIs<ZutatErgebnis.Gespeichert>(repo.anlegen("Hafer", p)).id)
        assertNull(z.barcode)
        assertEquals(BigDecimal("1500"), z.energyKj)
        assertEquals("4001234567890", gespeichert("a").barcode)
    }

    @Test
    fun anlegenMitPackungNameVergeben() = runTest {
        zutat("seed-hafer", "Hafer")
        val p = packung(mapOf(Nutrient.ENERGY_KJ to BigDecimal("1500")), strichcode = "4001234567890")
        assertEquals(ZutatErgebnis.NameVergeben("seed-hafer", "Hafer"), repo.anlegen("hafer", p))
        assertEquals(1, db.zutatDao().alle().size)
        assertNull(gespeichert("seed-hafer").energyKj)
    }
}
