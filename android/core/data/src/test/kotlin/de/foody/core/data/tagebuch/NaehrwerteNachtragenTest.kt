package de.foody.core.data.tagebuch

import android.content.Context
import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.RezeptZutatEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.bestand
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.TagebuchArt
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Regel 43 / ADR 0026, Punkt 6: alte Einträge bekommen die übrigen Nährwerte einmal je Gerät. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class NaehrwerteNachtragenTest {
    private lateinit var db: FoodyDatenbank
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("naehrwerte-test", Context.MODE_PRIVATE)
    private val tag = LocalDate.of(2026, 11, 2)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
        prefs.edit().clear().commit()
    }

    private fun nachtrag(jetzt: Long = 9_000L) = NaehrwerteNachtragen(db, prefs) { jetzt }

    private suspend fun hafer() = db.zutatDao().upsert(
        ZutatEntity(
            id = "z-hafer", canonicalName = "Haferflocken", nutrientBasis = NutrientBasis.PER_100_G,
            energyKj = BigDecimal("1500"), protein = BigDecimal("13"), fiber = BigDecimal("10"),
            zusatz = ZusatzNaehrwerte(eisen = BigDecimal("4")), createdAt = 1, updatedAt = 1,
        ),
    )

    /** Alter Eintrag (vor Datenbank 12) mit festgehaltenen Werten, die heute so nicht mehr herauskämen. */
    private fun eintrag(id: String, art: TagebuchArt) = TagebuchEintragEntity(
        id = id, datum = tag, mahlzeit = "ABENDESSEN", art = art, name = id,
        energieKj = BigDecimal("999"), eiweiss = BigDecimal("1.5"), kohlenhydrate = null, fett = null,
        vollstaendig = true, createdAt = 1, updatedAt = 5,
    )

    private fun BigDecimal?.ist(erwartet: String) = assertEquals(0, BigDecimal(erwartet).compareTo(assertNotNull(this)), "$this ≠ $erwartet")

    @Test
    fun alteEintraegeBekommenNurDieUebrigenWerte() = runTest {
        hafer()
        val alt = eintrag("t-zutat", TagebuchArt.ZUTAT).copy(zutatId = "z-hafer", menge = BigDecimal("50"), einheit = MeasureUnit.GRAM)
        db.tagebuchDao().upsert(alt)

        assertEquals(1, nachtrag().nachtragen())

        val e = assertNotNull(db.tagebuchDao().nachId("t-zutat"))
        e.ballaststoffe.ist("5")
        e.zusatz.eisen.ist("2")
        assertEquals(9_000L, e.updatedAt)
        assertNull(e.herkunft, "Herkunft alter Einträge bleibt leer")
        // Energie, Makros und Zucker bleiben, wie sie festgehalten wurden.
        assertEquals(alt, e.copy(ballaststoffe = null, zusatz = ZusatzNaehrwerte(), updatedAt = 5))
        assertEquals(0, nachtrag(10_000L).nachtragen(), "läuft nur einmal")
    }

    @Test
    fun lueckenNurFuerDieNachgetragenenWerte() = runTest {
        db.bestand() // Reispfanne: 400 g Reis für 2 Portionen, Reis ohne Ballaststoffe
        hafer()
        db.rezeptZutatDao().upsert(RezeptZutatEntity("l2", "r1", "z-hafer", BigDecimal("100"), MeasureUnit.GRAM, 1, null, false))
        db.tagebuchDao().upsert(eintrag("t-rezept", TagebuchArt.REZEPT).copy(rezeptId = "r1", portionen = BigDecimal.ONE))

        assertEquals(1, nachtrag().nachtragen())

        val e = assertNotNull(db.tagebuchDao().nachId("t-rezept"))
        e.ballaststoffe.ist("5")
        assertEquals(setOf(Nutrient.FIBER_G, Nutrient.IRON_MG), lueckenAus(e.unvollstaendig), "Eiweiß gehört zu den festgehaltenen Werten")
    }

    @Test
    fun neueFreieUndQuelloseEintraegeBleiben() = runTest {
        hafer()
        val neu = eintrag("t-neu", TagebuchArt.ZUTAT)
            .copy(zutatId = "z-hafer", menge = BigDecimal("50"), einheit = MeasureUnit.GRAM, herkunft = NaehrwertHerkunft.OPEN_FOOD_FACTS)
        val frei = eintrag("t-frei", TagebuchArt.FREI)
        val ohneZutat = eintrag("t-weg", TagebuchArt.ZUTAT).copy(zutatId = "z-weg", menge = BigDecimal("50"), einheit = MeasureUnit.GRAM)
        listOf(neu, frei, ohneZutat).forEach { db.tagebuchDao().upsert(it) }

        assertEquals(0, nachtrag().nachtragen())

        assertEquals(neu, db.tagebuchDao().nachId("t-neu"))
        assertEquals(frei, db.tagebuchDao().nachId("t-frei"))
        assertEquals(ohneZutat, db.tagebuchDao().nachId("t-weg"))
    }

    @Test
    fun nachDemErstenNachtragKommenDieMikrosDerStartdaten() = runTest {
        // Der erste Nachtrag (bis Startdaten 11) lief schon: Ballaststoffe da, Mikros fehlten, weil die Zutat keine hatte
        prefs.edit().putBoolean("naehrwerteNachgetragen", true).commit()
        hafer()
        val alt = eintrag("t-zutat", TagebuchArt.ZUTAT)
            .copy(zutatId = "z-hafer", menge = BigDecimal("50"), einheit = MeasureUnit.GRAM, ballaststoffe = BigDecimal("3"))
        db.tagebuchDao().upsert(alt)

        assertEquals(1, nachtrag().nachtragen())

        val e = assertNotNull(db.tagebuchDao().nachId("t-zutat"))
        e.zusatz.eisen.ist("2")
        e.ballaststoffe.ist("3") // bekannt: bleibt, wie festgehalten
        assertEquals(alt, e.copy(zusatz = ZusatzNaehrwerte(), updatedAt = 5))
        assertEquals(0, nachtrag(10_000L).nachtragen(), "läuft nur einmal")
    }

    @Test
    fun eintraegeAusFrueherUebernommenenBlsZutatenBekommenMikros() = runTest {
        hafer()
        val alt = eintrag("t-bls", TagebuchArt.ZUTAT)
            .copy(zutatId = "z-hafer", menge = BigDecimal("50"), einheit = MeasureUnit.GRAM, herkunft = NaehrwertHerkunft.BLS)
        db.tagebuchDao().upsert(alt)

        assertEquals(1, nachtrag().nachtragen())

        assertNotNull(db.tagebuchDao().nachId("t-bls")).zusatz.eisen.ist("2")
    }

    @Test
    fun eintraegeAusStartdatenBekommenFehlendeMikros() = runTest {
        hafer()
        val alt = eintrag("t-start", TagebuchArt.ZUTAT).copy(
            zutatId = "z-hafer", menge = BigDecimal("50"), einheit = MeasureUnit.GRAM, herkunft = NaehrwertHerkunft.STARTDATEN,
            ballaststoffe = BigDecimal("3"),
        )
        db.tagebuchDao().upsert(alt)

        assertEquals(1, nachtrag().nachtragen())

        val e = assertNotNull(db.tagebuchDao().nachId("t-start"))
        e.zusatz.eisen.ist("2")
        e.ballaststoffe.ist("3")
        assertEquals(NaehrwertHerkunft.STARTDATEN, e.herkunft)
    }
}
