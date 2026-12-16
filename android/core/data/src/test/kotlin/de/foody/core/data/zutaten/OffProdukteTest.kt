package de.foody.core.data.zutaten

import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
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
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 46: Produkte aus Open Food Facts merken (Strichcode als Kennung), nur mit Namen, ohne Änderung kein Schreiben. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class OffProdukteTest {
    private lateinit var db: FoodyDatenbank
    private var jetzt = 1L
    private val produkte get() = OffProdukte(db) { jetzt }
    private val nutella = Packungswerte(
        "Nutella", NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(2252), Nutrient.FAT_G to BigDecimal("30.9")),
        "3017620422003", Packungswerte.QUELLE_OFF, marke = "Ferrero", packungsgroesse = "450 g",
    )

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    @Test fun merkenUndAlsPackungLesen() = runTest {
        produkte.merken(nutella)
        val e = produkte.alle().first().single()
        assertEquals("3017620422003", e.id)
        assertEquals("Ferrero", e.marke)
        assertEquals(nutella, e.packung())
    }

    @Test fun nurOffMitStrichcodeUndNamen() = runTest {
        produkte.merken(nutella.copy(quelle = "Packung (Foto)"))
        produkte.merken(nutella.copy(strichcode = null))
        produkte.merken(nutella.copy(strichcode = "40A"))
        produkte.merken(nutella.copy(strichcode = "123456789012345"))
        produkte.merken(nutella.copy(name = " "))
        assertEquals(emptyList(), produkte.alle().first())
    }

    /** Fremde Texte werden gekürzt (Sync-Server nimmt höchstens 200 Zeichen). */
    @Test fun langeTexteGekuerzt() = runTest {
        produkte.merken(nutella.copy(name = "N".repeat(300), marke = "M".repeat(300), packungsgroesse = "1".repeat(300)))
        val e = produkte.alle().first().single()
        assertEquals(listOf(200, 200, 200), listOf(e.name.length, e.marke!!.length, e.packungsgroesse!!.length))
    }

    /** Suche liefert „2252.0“ und „ferrero“, der Scan „2252“ und „Ferrero“: dasselbe Produkt, nichts zu schreiben. */
    @Test fun gleicheWerteAndersGeschriebenSchreibenNicht() = runTest {
        produkte.merken(nutella)
        jetzt = 5
        produkte.merken(nutella.copy(marke = "FERRERO", werte = mapOf(Nutrient.ENERGY_KJ to BigDecimal("2252.0"), Nutrient.FAT_G to BigDecimal("30.90"))))
        val e = db.offProduktDao().nachId("3017620422003")!!
        assertEquals(1L, e.updatedAt)
        assertEquals("Ferrero", e.marke)
    }

    @Test fun erneutGemerktBehaeltAnlageUndSchreibtNurBeiAenderung() = runTest {
        produkte.merken(nutella)
        jetzt = 5
        produkte.merken(nutella)
        assertEquals(1L, db.offProduktDao().nachId("3017620422003")!!.updatedAt)
        produkte.merken(nutella.copy(werte = mapOf(Nutrient.ENERGY_KJ to BigDecimal(2255))))
        val e = db.offProduktDao().nachId("3017620422003")!!
        assertEquals(1L, e.createdAt)
        assertEquals(5L, e.updatedAt)
        assertEquals(BigDecimal(2255), e.energyKj)
        assertNull(e.fat)
    }
}
