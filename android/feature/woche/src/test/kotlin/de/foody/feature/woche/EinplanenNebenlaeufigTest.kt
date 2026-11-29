package de.foody.feature.woche

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Einplanen von der Planen-Seite, während noch gespeichert wird: Die Transaktionen laufen auf einem eigenen Thread
 * hinter einer Schranke, damit ein zweiter Tipp oder ein Drehen genau in das laufende Speichern fällt.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EinplanenNebenlaeufigTest {
    private val schranke = AtomicReference(CountDownLatch(0))
    private val schreiben = Executors.newSingleThreadExecutor()
    private lateinit var db: FoodyDatenbank
    private lateinit var u: WocheTestUmgebung

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK)
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { auftrag -> schreiben.execute { schranke.get().await(10, TimeUnit.SECONDS); auftrag.run() } }
            .build()
        runBlocking { db.hauptspeisen() }
        u = WocheTestUmgebung(db)
    }

    @After
    fun tearDown() {
        schranke.get().countDown()
        u.viewModels.schliessen()
        db.close()
        schreiben.shutdownNow()
        schreiben.awaitTermination(5, TimeUnit.SECONDS)
        Dispatchers.resetMain()
    }

    private fun warte(bedingung: () -> Boolean) {
        val bis = System.currentTimeMillis() + 10_000
        while (!bedingung() && System.currentTimeMillis() < bis) Thread.sleep(10)
        assertTrue(bedingung(), "Zeit abgelaufen")
    }

    private fun eintraege() = runBlocking { db.planEintragDao().alle() }

    /** Doppeltipp: ein Eintrag; „eingeplant“ erst nach dem Speichern, und nur einmal. */
    @Test
    fun doppeltippEinEintrag() {
        val vm = u.vm()
        val zu = CountDownLatch(1)
        schranke.set(zu)
        vm.einplanen(vm.heuteDatum, "ABENDESSEN", "h1", null)
        vm.einplanen(vm.heuteDatum, "ABENDESSEN", "h1", null)
        assertFalse(vm.eingeplant.value)
        zu.countDown()
        warte { vm.eingeplant.value }
        Thread.sleep(200)
        assertEquals(1, eintraege().size)
        vm.eingeplantErledigt()
        assertFalse(vm.eingeplant.value)
    }

    /** Drehen während des Speicherns: Das ViewModel bleibt, sein Speichern endet und meldet „eingeplant“ der neuen Seite. */
    @Test
    fun speichernUeberstehtNeuaufbau() {
        val vm = u.vm()
        val zu = CountDownLatch(1)
        schranke.set(zu)
        vm.einplanen(vm.heuteDatum, "ABENDESSEN", "h1", null)
        // die neu aufgebaute Seite tippt noch einmal, während das erste Speichern läuft
        vm.einplanen(vm.heuteDatum, "ABENDESSEN", "h1", null)
        zu.countDown()
        warte { vm.eingeplant.value }
        Thread.sleep(200)
        assertEquals(1, eintraege().size)
    }
}
