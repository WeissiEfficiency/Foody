package de.foody.core.data.suche

import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.SucheOhneTrefferEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Regel 45: erfolglose Suchen je Begriff zählen, häufigste zuerst, leeren. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SuchLueckenTest {
    private lateinit var db: FoodyDatenbank
    private var jetzt = 1L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun zaehltJeBegriffHaeufigsteZuerst() = runTest {
        val luecken = SuchLuecken(db) { jetzt }
        luecken.merken("Müsli")
        jetzt = 5
        luecken.merken("  müsli ")
        luecken.merken("Barilla  Spaghetti")
        luecken.merken("a")
        assertEquals(
            listOf(SucheOhneTrefferEntity("müsli", 2, 5), SucheOhneTrefferEntity("barilla spaghetti", 1, 5)),
            luecken.alle().first(),
        )
        luecken.leeren()
        assertEquals(emptyList(), luecken.alle().first())
    }
}
