package de.foody.core.data.gesundheit

import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Offene Tage für Health Connect: ein Tag wird nur erledigt, wenn er sich beim Schreiben nicht geändert hat. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class OffeneTageTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
        .addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
    private val offen = OffeneTage(db)
    private val tag = LocalDate.of(2026, 12, 21)

    @After
    fun tearDown() = db.close()

    private fun eintrag(id: String, kj: String = "500") = TagebuchEintragEntity(
        id = id, datum = tag, mahlzeit = "SNACK", art = TagebuchArt.FREI, name = "Apfel", energieKj = BigDecimal(kj), createdAt = 1, updatedAt = 1,
    )

    @Test
    fun unveraendertWirdErledigt() = runTest {
        db.tagebuchDao().upsert(eintrag("a"))
        val gelesen = offen.eintraege(tag)
        assertTrue(offen.erledigen(tag, gelesen))
        assertEquals(emptyList(), offen.alle())
    }

    @Test
    fun aenderungWaehrendDesSchreibensLaesstDenTagOffen() = runTest {
        db.tagebuchDao().upsert(eintrag("a"))
        val gelesen = offen.eintraege(tag)
        // Während Health Connect schreibt: geändert (auch ohne neues updatedAt), dazu, gelöscht
        db.tagebuchDao().upsert(eintrag("a", kj = "600"))
        assertFalse(offen.erledigen(tag, gelesen))
        db.tagebuchDao().upsert(eintrag("b"))
        assertFalse(offen.erledigen(tag, offen.eintraege(tag).take(1)))
        db.tagebuchDao().loeschen("b")
        assertEquals(listOf(tag), offen.alle())
        assertTrue(offen.erledigen(tag, offen.eintraege(tag)))
    }

    @Test
    fun geloeschterTagWirdLeerErledigt() = runTest {
        db.tagebuchDao().upsert(eintrag("a"))
        db.tagebuchDao().loeschen("a")
        assertEquals(listOf(tag), offen.alle())
        assertTrue(offen.erledigen(tag, emptyList()))
    }
}
