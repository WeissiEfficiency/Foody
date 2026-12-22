package de.foody.core.data.zutaten

import android.content.Context
import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZutatEntity
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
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
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Produkt anlegen aus Eintragen (Regel 37): neu oder nach Namen aktualisieren, der Name bleibt, wie getippt. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ProduktAnlegenTest {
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

    private fun werte(kj: String = "1882.8", zucker: String = "30", code: String? = null) = Packungswerte(
        null, NutrientBasis.PER_100_G,
        mapOf(
            Nutrient.ENERGY_KJ to BigDecimal(kj), Nutrient.PROTEIN_G to BigDecimal("10"), Nutrient.CARBS_G to BigDecimal("60"),
            Nutrient.FAT_G to BigDecimal("17.5"), Nutrient.SUGAR_G to BigDecimal(zucker),
        ),
        code, EIGENE_ANGABE,
    )

    private suspend fun angelegt(e: ZutatErgebnis) = assertNotNull(db.zutatDao().nachId(assertIs<ZutatErgebnis.Gespeichert>(e).id))

    @Test
    fun neuMitAllenWertenUndStueck() = runTest {
        val z = angelegt(repo.produktAnlegen("  MY-Müsli   Riegel ", werte(), stueckG = BigDecimal("40")))
        assertEquals("MY-Müsli Riegel", z.canonicalName)
        assertEquals(NutrientBasis.PER_100_G, z.nutrientBasis)
        assertEquals(listOf("1882.8", "10", "60", "17.5", "30"), listOf(z.energyKj, z.protein, z.carbs, z.fat, z.sugar).map { it?.toPlainString() })
        assertEquals("40", z.pieceWeightG?.toPlainString())
        assertEquals(EIGENE_ANGABE, z.nutrientSource)
        assertEquals(10L, z.updatedAt)
    }

    /** Kein Katalogname: „Müsli“ (aus dem Katalog) bleibt, wie es ist, „MY-Müsli“ wird eine eigene Zutat. */
    @Test
    fun nameWirdNichtVereinheitlicht() = runTest {
        db.zutatDao().upsert(ZutatEntity(id = "m", canonicalName = "Müsli", createdAt = 1, updatedAt = 1))
        val z = angelegt(repo.produktAnlegen("MY-Müsli", werte()))
        assertEquals("MY-Müsli", z.canonicalName)
        assertEquals(2, db.zutatDao().alle().size)
        assertNull(db.zutatDao().nachId("m")!!.energyKj)
    }

    @Test
    fun gleicherNameAktualisiertStattDoppelt() = runTest {
        val alt = angelegt(repo.produktAnlegen("MY-Müsli Riegel", werte(), stueckG = BigDecimal("40")))
        val neu = angelegt(repo.produktAnlegen("my-müsli riegel", werte(kj = "1800", zucker = "25")))
        assertEquals(alt.id, neu.id)
        assertEquals(1, db.zutatDao().alle().size)
        assertEquals("MY-Müsli Riegel", neu.canonicalName, "der vorhandene Name bleibt")
        assertEquals(listOf("1800", "25"), listOf(neu.energyKj, neu.sugar).map { it?.toPlainString() })
        assertEquals("40", neu.pieceWeightG?.toPlainString(), "ohne Angabe bleibt das Stückgewicht")
        assertEquals("35", angelegt(repo.produktAnlegen("MY-Müsli Riegel", werte(), stueckG = BigDecimal("35"))).pieceWeightG?.toPlainString())
    }

    @Test
    fun strichcodeNurWennFrei() = runTest {
        db.zutatDao().upsert(ZutatEntity(id = "a", canonicalName = "Anderes", barcode = "400", createdAt = 1, updatedAt = 1))
        assertNull(angelegt(repo.produktAnlegen("Riegel", werte(code = "400"))).barcode, "trägt schon eine andere Zutat")
        assertEquals("401", angelegt(repo.produktAnlegen("Riegel", werte(code = "401"))).barcode)
        assertEquals("401", angelegt(repo.produktAnlegen("Riegel", werte(code = "402"))).barcode, "der eigene bleibt")
    }

    /**
     * Immer ein Produkt (Regel 37): ohne Strichcode, mit einem schon vergebenen (die Marke der Packung bleibt) und beim
     * Aktualisieren einer gleichnamigen Zutat; eine andere Zutat bleibt, wie sie ist.
     */
    @Test
    fun immerEinProdukt() = runTest {
        assertEquals(ZutatArt.PRODUKT, angelegt(repo.produktAnlegen("Riegel", werte())).art, "ohne Strichcode")
        db.zutatDao().upsert(ZutatEntity(id = "a", canonicalName = "Anderes", barcode = "400", createdAt = 1, updatedAt = 1))
        val vergeben = angelegt(repo.produktAnlegen("Creme", werte(code = "400").copy(marke = "Ferrero", quelle = "Open Food Facts")))
        assertEquals(Triple(ZutatArt.PRODUKT, "Ferrero", null), Triple(vergeben.art, vergeben.marke, vergeben.barcode))
        db.zutatDao().upsert(ZutatEntity(id = "k", canonicalName = "Kekse", createdAt = 1, updatedAt = 1))
        db.zutatDao().upsert(ZutatEntity(id = "m", canonicalName = "Mehl", createdAt = 1, updatedAt = 1))
        assertEquals("k" to ZutatArt.PRODUKT, angelegt(repo.produktAnlegen("Kekse", werte())).let { it.id to it.art })
        assertEquals(ZutatArt.ZUTAT, db.zutatDao().nachId("m")?.art)
    }

    @Test
    fun basisMlUndGenaueKj() = runTest {
        val saft = Packungswerte(null, NutrientBasis.PER_100_ML, mapOf(Nutrient.ENERGY_KJ to BigDecimal("1502.3")), null, "Open Food Facts")
        val z = angelegt(repo.produktAnlegen("Saft", saft))
        assertEquals(NutrientBasis.PER_100_ML, z.nutrientBasis)
        assertEquals(BigDecimal("1502.3"), z.energyKj)
        assertEquals("Open Food Facts", z.nutrientSource)
    }

    @Test
    fun ohneNamenUngueltig() = runTest {
        assertIs<ZutatErgebnis.Ungueltig>(repo.produktAnlegen("   ", werte()))
        assertIs<ZutatErgebnis.Ungueltig>(repo.produktAnlegen("x".repeat(201), werte()))
        assertEquals(0, db.zutatDao().alle().size)
    }
}
