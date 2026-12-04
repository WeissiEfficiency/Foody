package de.foody.core.data.tagebuch

import android.content.Context
import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.RezeptZutatEntity
import de.foody.core.data.db.SyncZustandEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.bestand
import de.foody.domain.MeasureUnit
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ZuckerNachtragenTest {
    private lateinit var db: FoodyDatenbank
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("zucker-test", Context.MODE_PRIVATE)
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

    private fun nachtrag(jetzt: Long = 9_000L) = ZuckerNachtragen(db, prefs) { jetzt }

    /** Alter Eintrag ohne Zucker, mit festgehaltenen Werten, die heute so nicht mehr herauskämen. */
    private fun eintrag(id: String, art: TagebuchArt, zucker: BigDecimal? = null, aenderung: Long = 5) = TagebuchEintragEntity(
        id = id, datum = tag, mahlzeit = "ABENDESSEN", art = art, name = id,
        energieKj = BigDecimal("999"), eiweiss = BigDecimal("1.5"), kohlenhydrate = BigDecimal("2.5"), fett = BigDecimal("3.5"),
        vollstaendig = false, createdAt = 1, updatedAt = aenderung, zucker = zucker, zuckerVollstaendig = zucker != null,
    )

    @Test
    fun rezeptUndZutatBekommenNurZucker() = runTest {
        db.bestand() // Reispfanne: 400 g Reis für 2 Portionen, Reis 0,5 g Zucker je 100 g
        val rezept = eintrag("t-rezept", TagebuchArt.REZEPT).copy(rezeptId = "r1", portionen = BigDecimal(2))
        val zutat = eintrag("t-zutat", TagebuchArt.ZUTAT).copy(zutatId = "z-reis", menge = BigDecimal("300"), einheit = MeasureUnit.GRAM)
        db.tagebuchDao().upsert(rezept)
        db.tagebuchDao().upsert(zutat)

        assertEquals(2, nachtrag().nachtragen())

        val r = assertNotNull(db.tagebuchDao().nachId("t-rezept"))
        assertEquals(0, BigDecimal(2).compareTo(r.zucker))
        assertTrue(r.zuckerVollstaendig)
        assertEquals(9_000L, r.updatedAt)
        // Alles andere bleibt, wie es beim Eintragen festgehalten wurde.
        assertEquals(rezept, r.copy(zucker = null, zuckerVollstaendig = false, updatedAt = 5))
        val z = assertNotNull(db.tagebuchDao().nachId("t-zutat"))
        assertEquals(0, BigDecimal("1.5").compareTo(z.zucker))
        assertEquals(zutat, z.copy(zucker = null, zuckerVollstaendig = false, updatedAt = 5))
    }

    @Test
    fun ohneQuelleBleibtUnbekannt() = runTest {
        db.bestand()
        db.zutatDao().upsert(ZutatEntity(id = "z-x", canonicalName = "Unbekannt", createdAt = 1, updatedAt = 1))
        val eintraege = listOf(
            eintrag("t-geloescht", TagebuchArt.REZEPT).copy(rezeptId = "weg", portionen = BigDecimal.ONE),
            eintrag("t-frei", TagebuchArt.FREI),
            eintrag("t-ohne-zucker", TagebuchArt.ZUTAT).copy(zutatId = "z-x", menge = BigDecimal("50"), einheit = MeasureUnit.GRAM),
            eintrag("t-ohne-portionen", TagebuchArt.REZEPT).copy(rezeptId = "r1"),
        )
        eintraege.forEach { db.tagebuchDao().upsert(it) }

        assertEquals(0, nachtrag().nachtragen())

        assertEquals(eintraege, eintraege.map { assertNotNull(db.tagebuchDao().nachId(it.id)) })
    }

    @Test
    fun zuckerNurTeilweiseBekannt() = runTest {
        db.bestand()
        db.zutatDao().upsert(ZutatEntity(id = "z-x", canonicalName = "Unbekannt", createdAt = 1, updatedAt = 1))
        db.rezeptZutatDao().upsert(RezeptZutatEntity("l2", "r1", "z-x", BigDecimal("100"), MeasureUnit.GRAM, 1, null, false))
        db.tagebuchDao().upsert(eintrag("t1", TagebuchArt.REZEPT).copy(rezeptId = "r1", portionen = BigDecimal.ONE))

        nachtrag().nachtragen()

        val e = assertNotNull(db.tagebuchDao().nachId("t1"))
        assertEquals(0, BigDecimal.ONE.compareTo(e.zucker))
        assertFalse(e.zuckerVollstaendig)
    }

    @Test
    fun vorhandenerZuckerBleibt() = runTest {
        db.bestand()
        val mit = eintrag("t1", TagebuchArt.REZEPT, zucker = BigDecimal("7")).copy(rezeptId = "r1", portionen = BigDecimal.ONE)
        db.tagebuchDao().upsert(mit)

        assertEquals(0, nachtrag().nachtragen())

        assertEquals(mit, db.tagebuchDao().nachId("t1"))
    }

    @Test
    fun laeuftEinmalJeGeraet() = runTest {
        db.bestand()
        db.syncDao().upsertZustand(SyncZustandEntity(active = true, serverUrl = "https://foody.example"))
        db.tagebuchDao().upsert(eintrag("t1", TagebuchArt.REZEPT).copy(rezeptId = "r1", portionen = BigDecimal.ONE))
        db.syncDao().outboxLeeren()

        assertEquals(1, nachtrag().nachtragen())
        assertEquals(listOf("t1"), db.syncDao().outbox().map { it.recordId }, "der Nachtrag geht per Sync hinaus")

        // Ein später (etwa per Sync) gekommener alter Eintrag ändert nichts: Der Nachtrag lief schon.
        db.tagebuchDao().upsert(eintrag("t2", TagebuchArt.REZEPT).copy(rezeptId = "r1", portionen = BigDecimal.ONE))
        db.syncDao().outboxLeeren()
        assertEquals(0, nachtrag(jetzt = 10_000L).nachtragen())
        assertTrue(db.syncDao().outbox().isEmpty())
        assertNull(db.tagebuchDao().nachId("t2")?.zucker)
        assertEquals(9_000L, db.tagebuchDao().nachId("t1")?.updatedAt)
    }

    @Test
    fun zeitstempelGehtNieZurueck() = runTest {
        db.bestand()
        // Vom anderen Gerät mit vorgehender Uhr: Der Nachtrag muss trotzdem der neuere Stand sein.
        db.tagebuchDao().upsert(eintrag("t1", TagebuchArt.REZEPT, aenderung = 20_000L).copy(rezeptId = "r1", portionen = BigDecimal.ONE))

        nachtrag(jetzt = 9_000L).nachtragen()

        assertEquals(20_001L, db.tagebuchDao().nachId("t1")?.updatedAt)
    }
}
