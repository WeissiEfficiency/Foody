package de.foody.feature.einkauf

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Vorschau und „Liste anlegen“, während eine Abfrage noch läuft: Abfragen und Transaktionen laufen auf eigenen Threads
 * hinter einer Schranke, damit ein Tipp (anderer Zeitraum, Schließen, zweiter Tipp) genau in die laufende Arbeit fällt.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EinkaufNebenlaeufigTest {
    private val schranke = AtomicReference(CountDownLatch(0))
    private val abfragen = Executors.newFixedThreadPool(2)
    private val transaktionen = Executors.newSingleThreadExecutor()

    /** Aufträge von Room, die warten oder laufen. */
    private val offen = AtomicInteger()
    private lateinit var db: FoodyDatenbank
    private lateinit var u: EinkaufTestUmgebung

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK)
            .setQueryExecutor { auftrag -> hinterDerSchranke(abfragen, auftrag) }
            .setTransactionExecutor { auftrag -> hinterDerSchranke(transaktionen, auftrag) }
            .build()
        runBlocking {
            db.einkaufBestand()
            db.planen("s1", MITTWOCH, "c")
            db.planen("s2", MITTWOCH.plusDays(10), "p")
        }
        u = EinkaufTestUmgebung(db)
    }

    @After
    fun tearDown() {
        schranke.get().countDown()
        u.viewModels.schliessen()
        db.close()
        abfragen.shutdownNow()
        transaktionen.shutdownNow()
        // Erst wenn die Room-Threads fertig sind: Sonst setzen sie noch Coroutinen auf Dispatchers.Main fort, während
        // resetMain ihn umstellt („Dispatchers.Main is used concurrently with setting it“)
        abfragen.awaitTermination(5, TimeUnit.SECONDS)
        transaktionen.awaitTermination(5, TimeUnit.SECONDS)
        Dispatchers.resetMain()
    }

    /** Der Auftrag wartet an der Schranke, die beim Einreihen steht; eine spätere hält ihn nicht auf. */
    private fun hinterDerSchranke(thread: ExecutorService, auftrag: Runnable) {
        val davor = schranke.get()
        offen.incrementAndGet()
        thread.execute {
            try {
                davor.await(10, TimeUnit.SECONDS)
                auftrag.run()
            } finally {
                offen.decrementAndGet()
            }
        }
    }

    /**
     * Wartet, bis Room nichts mehr zu tun hat. Dann ist auch gerechnet, was daran hing: Der Haupt-Dispatcher setzt
     * Coroutinen gleich im Auftrag fort ([UnconfinedTestDispatcher]), ein Folgeauftrag zählt also, bevor dieser endet.
     */
    private fun warteAufRuhe() = warte { offen.get() == 0 }

    private fun warte(bedingung: () -> Boolean) {
        val bis = System.currentTimeMillis() + 10_000
        while (!bedingung() && System.currentTimeMillis() < bis) Thread.sleep(10)
        assertTrue(bedingung(), "Zeit abgelaufen")
    }

    private fun geoeffnet(): EinkaufViewModel {
        val vm = u.vm().apply { anzeigen(null) }
        vm.blattOeffnen(Blatt.Vorschau)
        warte { vm.vorschau.value?.zeilen != null }
        return vm
    }

    /** Die Rechnung zum alten Zeitraum hängt und wird erst nach der neuen fertig. */
    @Test
    fun neuerZeitraumGewinnt() {
        val vm = geoeffnet()
        val zu = CountDownLatch(1)
        schranke.set(zu)
        vm.zeitraum(MITTWOCH, MITTWOCH.plusDays(1))
        schranke.set(CountDownLatch(0))
        vm.zeitraum(MITTWOCH.plusDays(9), MITTWOCH.plusDays(11))
        warte { vm.vorschau.value?.zeilen != null }
        zu.countDown()
        warteAufRuhe()
        val v = vm.vorschau.value!!
        assertEquals(MITTWOCH.plusDays(9), v.von)
        // Nur die Reispfanne (100 g Zwiebeln) liegt im zweiten Zeitraum
        assertEquals("100 g", v.zeilen!!.single { it.name == "Zwiebeln" }.menge)
    }

    @Test
    fun schliessenWaehrendRechnungBleibtZu() {
        val vm = geoeffnet()
        val zu = CountDownLatch(1)
        schranke.set(zu)
        vm.zeitraum(MITTWOCH, MITTWOCH.plusDays(2))
        vm.blattSchliessen()
        zu.countDown()
        warteAufRuhe()
        assertNull(vm.vorschau.value)
        assertNull(vm.blatt.value)
    }

    @Test
    fun anlegenDoppeltEineListe() {
        val vm = geoeffnet()
        val zu = CountDownLatch(1)
        schranke.set(zu)
        val ergebnisse = runBlocking {
            // Beide laufen sofort los, bis zur Schranke: Der zweite Tipp fällt sicher in den ersten
            val zwei = List(2) { async(start = CoroutineStart.UNDISPATCHED) { vm.anlegen() } }
            zu.countDown()
            zwei.awaitAll()
        }
        assertEquals(1, ergebnisse.filterNotNull().size)
        assertEquals(1, runBlocking { db.einkaufslisteDao().alle() }.size)
    }
}
