package de.foody.core.data.startdaten

import android.content.Context
import androidx.room.Room
import de.foody.core.data.bls.BlsNachschlag
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.SyncZustandEntity
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.NutrientBasis
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class StartdatenLaderTest {
    private lateinit var db: FoodyDatenbank
    private val kontext: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = kontext.getSharedPreferences("foody", Context.MODE_PRIVATE)
    private val lader get() = StartdatenLader(db, kontext, bls)

    /** Der eingecheckte BLS-Auszug (Arbeitsverzeichnis der Tests ist der Modulordner). */
    private val bls = BlsNachschlag({ File("src/main/assets/${BlsNachschlag.ASSET}").readLines(Charsets.UTF_8).asSequence() }, EmptyCoroutineContext)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(kontext, FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK)
            .allowMainThreadQueries()
            .build()
        prefs.edit().clear().commit()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun leereDatenbankBekommtStartzutaten() = runTest {
        val n = lader.ladenWennNoetig()
        assertEquals(Startdaten.zutaten(0).size, n)
        assertEquals(Startdaten.zutaten(0).size, db.zutatDao().alle().size)
        assertEquals(Startdaten.VERSION, prefs.getInt("seedVersion", 0))
    }

    @Test
    fun zweiterAufrufTutNichts() = runTest {
        lader.ladenWennNoetig()
        assertEquals(0, lader.ladenWennNoetig())
    }

    @Test
    fun aktuelleVersionTutNichts() = runTest {
        prefs.edit().putInt("seedVersion", Startdaten.VERSION).commit()
        assertEquals(0, lader.ladenWennNoetig())
        assertTrue(db.zutatDao().alle().isEmpty())
    }

    @Test
    fun vonVersionAchtKommenGebaeckUndDichtenDazu() = runTest {
        // Stand v8 (auch Umsteiger von der v1): Startzutaten ohne die Zeilen von v9, Tomatenmark ohne Dichte, eine
        // eigene „Brezel“ ohne Nährwerte aus einem importierten Rezept
        val neuInNeun = setOf("seed-weissbrot", "seed-toastbrot", "seed-brezel", "seed-banane")
        Startdaten.zutaten(1).filterNot { it.id in neuInNeun }
            .map { if (it.id == "seed-tomatenmark") it.copy(densityGPerMl = null, pieceWeightG = null) else it }
            .forEach { db.zutatDao().upsert(it) }
        db.zutatDao().upsert(ZutatEntity(id = "eigen-brezel", canonicalName = "Brezel", createdAt = 1, updatedAt = 1))
        prefs.edit().putInt("seedVersion", 8).commit()
        lader.ladenWennNoetig()
        assertNotNull(db.zutatDao().nachId("seed-weissbrot"))
        assertEquals(BigDecimal("25"), db.zutatDao().nachId("seed-toastbrot")?.pieceWeightG, "Stück = Scheibe")
        val tomatenmark = assertNotNull(db.zutatDao().nachId("seed-tomatenmark"))
        assertEquals(BigDecimal("1.1"), tomatenmark.densityGPerMl, "EL Tomatenmark rechnet jetzt")
        assertEquals(BigDecimal("200"), tomatenmark.pieceWeightG, "Stück = Tube")
        // Die eigene Brezel bekommt die Werte, eine zweite Brezel entsteht nicht
        assertNotNull(db.zutatDao().nachId("eigen-brezel")?.energyKj)
        assertEquals(null, db.zutatDao().nachId("seed-brezel"))
    }

    @Test
    fun vonVersionNeunKommenDieLueckenDerRezepteDazu() = runTest {
        // Stand v9: ohne die Zeilen von v10
        val neuInZehn = setOf("seed-schwarzkuemmel", "seed-nori", "seed-lammhack", "seed-backaroma")
        Startdaten.zutaten(1).filterNot { it.id in neuInZehn }.forEach { db.zutatDao().upsert(it) }
        prefs.edit().putInt("seedVersion", 9).commit()
        lader.ladenWennNoetig()
        neuInZehn.forEach { assertNotNull(db.zutatDao().nachId(it), it) }
        assertEquals(BigDecimal("3"), db.zutatDao().nachId("seed-nori")?.pieceWeightG, "Stück = Blatt")
        assertEquals(Startdaten.VERSION, prefs.getInt("seedVersion", 0))
    }

    /** V14: Stand v10 mit Ei mit Schale, Banane und Haferflocken als Näherung und alten BLS-Quellnamen. */
    @Test
    fun vonVersionZehnKommenDieDatenkorrekturen() = runTest {
        val alt = mapOf(
            "seed-ei" to { z: ZutatEntity -> z.copy(pieceWeightG = BigDecimal("60")) },
            "seed-banane" to { z: ZutatEntity -> z.copy(energyKj = BigDecimal("384"), carbs = BigDecimal("20"), nutrientSource = Startdaten.QUELLE) },
            "seed-haferflocken" to { z: ZutatEntity -> z.copy(energyKj = BigDecimal("1566"), nutrientSource = Startdaten.QUELLE) },
            "seed-wasabi" to { z: ZutatEntity -> z.copy(nutrientSource = "BLS 4.0 (MRI): Wasabi-Paste") },
        )
        Startdaten.zutaten(1).forEach { z -> db.zutatDao().upsert(alt[z.id]?.invoke(z) ?: z) }
        prefs.edit().putInt("seedVersion", 10).commit()
        lader.ladenWennNoetig()
        assertEquals(BigDecimal("52"), db.zutatDao().nachId("seed-ei")?.pieceWeightG, "Ei ohne Schale")
        val banane = assertNotNull(db.zutatDao().nachId("seed-banane"))
        assertEquals(BigDecimal("335"), banane.energyKj)
        assertEquals("BLS 4.0 (MRI): Banane roh", banane.nutrientSource)
        assertEquals(NaehrwertHerkunft.BLS, banane.naehrwertHerkunft)
        assertEquals(BigDecimal("1465"), db.zutatDao().nachId("seed-haferflocken")?.energyKj)
        assertEquals("BLS 4.0 (MRI): Wasabi-Paste Konserve", db.zutatDao().nachId("seed-wasabi")?.nutrientSource)
    }

    /** Ein selbst gesetztes Stückgewicht bleibt; das frühere wird auch bei eigenen Nährwerten korrigiert. */
    @Test
    fun stueckgewichtDesEisNurWennUnveraendert() = runTest {
        val ei = Startdaten.zutaten(1).first { it.id == "seed-ei" }
        db.zutatDao().upsert(ei.copy(pieceWeightG = BigDecimal("55")))
        prefs.edit().putInt("seedVersion", 10).commit()
        lader.ladenWennNoetig()
        assertEquals(BigDecimal("55"), db.zutatDao().nachId("seed-ei")?.pieceWeightG)

        db.zutatDao().upsert(ei.copy(pieceWeightG = BigDecimal("60"), energyKj = BigDecimal("600"), nutrientSource = "eigene"))
        prefs.edit().putInt("seedVersion", 10).commit()
        lader.ladenWennNoetig()
        val eigen = assertNotNull(db.zutatDao().nachId("seed-ei"))
        assertEquals(BigDecimal("52"), eigen.pieceWeightG)
        assertEquals(BigDecimal("600"), eigen.energyKj, "eigene Nährwerte bleiben")
    }

    /** V14: Jede Quelle „BLS 4.0 (MRI): …“ der Startdaten steht so im BLS-Auszug, mit denselben Werten. */
    @Test
    fun blsQuellenStehenImBls() {
        val bls = java.io.File("src/main/assets/${de.foody.core.data.bls.BlsNachschlag.ASSET}").readLines()
            .filterNot { it.startsWith("#") }.drop(1).map { it.split('\t') }.associateBy { it[1] }
        val mitQuelle = Startdaten.zutaten(1).filter { it.nutrientSource?.startsWith("BLS 4.0 (MRI): ") == true }
        assertTrue(mitQuelle.size >= 40, "${mitQuelle.size}")
        for (z in mitQuelle) {
            val name = z.nutrientSource!!.removePrefix("BLS 4.0 (MRI): ")
            val zeile = assertNotNull(bls[name], "$name (${z.id}) fehlt im BLS")
            assertEquals(0, BigDecimal(zeile[2]).compareTo(z.energyKj), "kJ von ${z.id}")
        }
    }

    @Test
    fun eigeneGleichnamigeZutatWirdNurErgaenzt() = runTest {
        db.zutatDao().upsert(ZutatEntity(id = "eigen-butter", canonicalName = "Butter", createdAt = 1, updatedAt = 1))
        lader.ladenWennNoetig()
        val butter = assertNotNull(db.zutatDao().nachId("eigen-butter"))
        assertEquals(Startdaten.zutaten(0).first { it.id == "seed-butter" }.energyKj, butter.energyKj)
        assertEquals(null, db.zutatDao().nachId("seed-butter"))
    }

    @Test
    fun umbenannteStartzutatBleibt() = runTest {
        // Umbenannt (in v1 oder per Sync): Der Name passt nicht mehr, die ID schon – nichts überschreiben
        val zwiebel = Startdaten.zutaten(1).first { it.id == "seed-zwiebel" }
        db.zutatDao().upsert(zwiebel.copy(canonicalName = "Rote Zwiebel", energyKj = BigDecimal("111"), nutrientSource = "eigen"))
        prefs.edit().putInt("seedVersion", 7).commit()
        lader.ladenWennNoetig()
        val e = db.zutatDao().nachId("seed-zwiebel")
        assertEquals("Rote Zwiebel", e?.canonicalName)
        assertEquals(BigDecimal("111"), e?.energyKj)
    }

    @Test
    fun geaenderteStartzutatBleibt() = runTest {
        val reis = Startdaten.zutaten(1).first { it.id == "seed-reis" }
        db.zutatDao().upsert(reis.copy(energyKj = BigDecimal("1234"), nutrientSource = "eigene"))
        lader.ladenWennNoetig()
        assertEquals(BigDecimal("1234"), db.zutatDao().nachId("seed-reis")?.energyKj)
    }

    @Test
    fun bearbeiteteUmrechnungBleibt() = runTest {
        // Im Editor geändert, Nährwerte unangetastet (Quelle noch die Startquelle): Kategorie, Dichte und Strichcode
        // dürfen neue Startdaten nicht überschreiben
        val reis = Startdaten.zutaten(1).first { it.id == "seed-reis" }
        db.zutatDao().upsert(reis.copy(category = "Eigene Abteilung", densityGPerMl = BigDecimal("0.85"), barcode = "4001234567890"))
        prefs.edit().putInt("seedVersion", 7).commit()
        lader.ladenWennNoetig()
        val e = assertNotNull(db.zutatDao().nachId("seed-reis"))
        assertEquals("Eigene Abteilung", e.category)
        assertEquals(BigDecimal("0.85"), e.densityGPerMl)
        assertEquals("4001234567890", e.barcode)
    }

    @Test
    fun leereFelderWerdenGefuellt() = runTest {
        val reis = Startdaten.zutaten(1).first { it.id == "seed-reis" }
        assertNotNull(reis.category)
        db.zutatDao().upsert(reis.copy(category = null))
        prefs.edit().putInt("seedVersion", 7).commit()
        lader.ladenWennNoetig()
        assertEquals(reis.category, db.zutatDao().nachId("seed-reis")?.category)
    }

    @Test
    fun beiAktivemSyncLandenStartdatenInDerOutbox() = runTest {
        db.syncDao().upsertZustand(SyncZustandEntity(active = true, serverUrl = "https://foody.example"))
        lader.ladenWennNoetig()
        val vorgemerkt = db.syncDao().outbox().map { it.recordId }.toSet()
        assertTrue("seed-reis" in vorgemerkt && "seed-butter" in vorgemerkt)
    }

    @Test
    fun vonVersionElfKommenAlleBlsWerte() = runTest {
        // Stand v11: Milch als Näherungswert je 100 ml, Lammkeule als Näherungswert, Currypaste ohne BLS
        val v12 = Startdaten.zutaten(1).associateBy { it.id }
        Startdaten.zutaten(1).forEach { db.zutatDao().upsert(it) }
        db.zutatDao().upsert(
            v12.getValue("seed-milch").copy(
                nutrientBasis = NutrientBasis.PER_100_ML, energyKj = BigDecimal("270"), protein = BigDecimal("3.4"),
                nutrientSource = Startdaten.QUELLE, zusatz = ZusatzNaehrwerte(), herkunftCode = null,
            ),
        )
        db.zutatDao().upsert(
            v12.getValue("seed-lammkeule").copy(energyKj = BigDecimal("785"), nutrientSource = Startdaten.QUELLE, zusatz = ZusatzNaehrwerte()),
        )
        prefs.edit().putInt("seedVersion", 11).commit()

        lader.ladenWennNoetig()

        val milch = assertNotNull(db.zutatDao().nachId("seed-milch"))
        assertEquals(NutrientBasis.PER_100_G, milch.nutrientBasis, "der BLS gilt je 100 g")
        assertEquals(BigDecimal("1.03"), milch.densityGPerMl, "ml rechnen weiter über die Dichte")
        assertEquals(NaehrwertHerkunft.BLS, milch.naehrwertHerkunft)
        assertEquals("M111300", milch.herkunftCode)
        assertNotNull(milch.zusatz.calcium, "Mikros aus dem BLS")
        assertTrue(milch.wieStart(v12.getValue("seed-milch")))
        val lamm = assertNotNull(db.zutatDao().nachId("seed-lammkeule"))
        assertEquals(NaehrwertHerkunft.STARTDATEN, lamm.naehrwertHerkunft, "Schweizer Nährwertdatenbank")
        assertEquals(0, BigDecimal("0.79").compareTo(lamm.zusatz.jod))
        val curry = assertNotNull(db.zutatDao().nachId("seed-currypaste"))
        assertTrue(curry.wieStart(v12.getValue("seed-currypaste")), "ohne BLS bleibt alles")
    }

    @Test
    fun ausDemBlsUebernommeneZutatenBekommenDieMikros() = runTest {
        // Vor Datenbank 12 übernommen: Makros wie im BLS, ohne übrige Werte und Code
        val erbse = Startdaten.zutaten(1).first { it.id == "seed-erbsen" }
        val uebernommen = erbse.copy(
            id = "eigen-erbse", canonicalName = "Erbse grün, roh", zusatz = ZusatzNaehrwerte(), herkunftCode = null, createdAt = 1, updatedAt = 1,
        )
        val geaendert = uebernommen.copy(id = "eigen-erbse-2", canonicalName = "Erbsen frisch", energyKj = BigDecimal("300"))
        db.zutatDao().upsert(uebernommen)
        db.zutatDao().upsert(geaendert)

        lader.ladenWennNoetig()

        val e = assertNotNull(db.zutatDao().nachId("eigen-erbse"))
        assertEquals("G760100", e.herkunftCode)
        assertEquals(erbse.zusatz, e.zusatz)
        assertTrue(e.updatedAt > 1, "damit es synchronisiert")
        assertEquals(geaendert.copy(naehrwertHerkunft = NaehrwertHerkunft.BLS), db.zutatDao().nachId("eigen-erbse-2"), "geänderte Werte bleiben")
    }

    @Test
    fun nachziehenAendertNurVorhandeneUnveraenderte() = runTest {
        // Wie nach dem Wiederherstellen einer älteren Sicherung: Version 12 gilt schon, die Milch ist noch v11
        val milch = Startdaten.zutaten(1).first { it.id == "seed-milch" }
        db.zutatDao().upsert(milch.copy(nutrientBasis = NutrientBasis.PER_100_ML, energyKj = BigDecimal("270"), nutrientSource = Startdaten.QUELLE, zusatz = ZusatzNaehrwerte()))
        db.zutatDao().upsert(ZutatEntity(id = "eigen-butter", canonicalName = "Butter", createdAt = 1, updatedAt = 1))
        prefs.edit().putInt("seedVersion", Startdaten.VERSION).commit()

        assertEquals(1, lader.nachziehen())

        assertTrue(assertNotNull(db.zutatDao().nachId("seed-milch")).wieStart(milch))
        assertEquals(null, db.zutatDao().nachId("eigen-butter")?.energyKj, "eigene Zutaten ergänzt es nicht")
        assertEquals(2, db.zutatDao().alle().size, "Fehlendes legt es nicht an")
    }
}
