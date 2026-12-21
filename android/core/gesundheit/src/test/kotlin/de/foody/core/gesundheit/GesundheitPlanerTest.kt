package de.foody.core.gesundheit

import android.content.Context
import android.os.RemoteException
import androidx.room.Room
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.gesundheit.OffeneTage
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Planer, Auftrag und Steuerung: Eine Änderung im Tagebuch plant eingeschaltet einen Auftrag in einer Minute,
 * ausgeschaltet nichts; Einschalten merkt die letzten 30 Tage vor und plant sofort; der Auftrag wiederholt Fehler.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GesundheitPlanerTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var db: FoodyDatenbank
    private lateinit var bereich: CoroutineScope
    private lateinit var einstellung: GesundheitEinstellung
    private lateinit var planer: GesundheitPlaner
    private lateinit var schreiber: GesundheitSchreiber
    private lateinit var dienst: GesundheitDienst
    private val zugang = ErsatzZugang()
    private val uhr = Clock.fixed(Instant.parse("2026-12-21T12:00:00Z"), ZoneOffset.UTC)
    private val heute = LocalDate.of(2026, 12, 21)
    private val workManager get() = WorkManager.getInstance(context)

    private val fabrik = object : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker? =
            if (workerClassName == GesundheitAuftrag::class.java.name) GesundheitAuftrag(appContext, workerParameters, schreiber, planer) else null
    }

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(SynchronousExecutor()).setWorkerFactory(fabrik).build())
        db = Room.inMemoryDatabaseBuilder(context, FoodyDatenbank::class.java).addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
        bereich = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        einstellung = GesundheitEinstellung(context.getSharedPreferences("gesundheit-planer", Context.MODE_PRIVATE).apply { edit().clear().commit() })
        val offen = OffeneTage(db)
        planer = GesundheitPlaner(context, einstellung, offen, bereich)
        schreiber = GesundheitSchreiber(einstellung, zugang, offen, GesundheitAbbildung({ ZoneOffset.UTC }, { geraet(411, null, null) }), uhr)
        dienst = GesundheitDienst(einstellung, zugang, offen, planer, uhr)
    }

    @After
    fun tearDown() {
        bereich.cancel()
        db.close()
    }

    private suspend fun eintrag(id: String, tag: LocalDate = heute) = db.tagebuchDao().upsert(
        TagebuchEintragEntity(id = id, datum = tag, mahlzeit = "SNACK", art = TagebuchArt.FREI, name = id, energieKj = BigDecimal("100"), createdAt = 1, updatedAt = 1),
    )

    private fun auftraege(): List<WorkInfo> = workManager.getWorkInfosForUniqueWork(GesundheitPlaner.AUFTRAG).get()

    private fun wartend() = auftraege().filter { it.state == WorkInfo.State.ENQUEUED }

    private suspend fun warteBis(bedingung: () -> Boolean) {
        val ende = System.currentTimeMillis() + 5_000
        while (!bedingung()) {
            check(System.currentTimeMillis() < ende) { "Bedingung nicht erfüllt" }
            delay(10)
        }
    }

    @Test
    fun aenderungPlantEingeschaltetInEinerMinute() = runBlocking {
        einstellung.setzen(true)
        planer.beimStart()
        eintrag("a")
        warteBis { wartend().isNotEmpty() }
        assertEquals(TimeUnit.SECONDS.toMillis(60), wartend().single().initialDelayMillis)
    }

    @Test
    fun ausgeschaltetPlantNichts() = runBlocking {
        planer.beimStart()
        eintrag("a")
        // Der Flow der offenen Tage hat geliefert (1), geplant wurde nichts
        warteBis { runBlocking { db.hcOffenDao().anzahl().first() } == 1 }
        delay(200)
        assertEquals(emptyList(), auftraege())
    }

    @Test
    fun einschaltenMerktDreissigTageVorUndSchreibtSofort() = runBlocking {
        // Geändert, als der Schalter aus war: Der Tag vor 31 Tagen ist vorgemerkt, wird beim Einschalten aber vergessen
        eintrag("alt", heute.minusDays(31))
        eintrag("a", heute.minusDays(30))
        eintrag("b", heute)
        db.openHelper.writableDatabase.execSQL("DELETE FROM hc_offen WHERE datum = ${heute.toEpochDay()}")
        dienst.einschalten()
        assertEquals(listOf(heute.minusDays(30), heute), db.hcOffenDao().alle())
        // Ohne Verzögerung läuft der Auftrag sofort und schreibt beide Tage
        warteBis { auftraege().singleOrNull()?.state == WorkInfo.State.SUCCEEDED }
        assertEquals(0, auftraege().single().initialDelayMillis)
        assertEquals(emptyList(), db.hcOffenDao().alle())
        assertEquals(setOf(heute.minusDays(30), heute), zugang.inHealthConnect.keys)
        assertEquals(GesundheitStatus.Bereit(uhr.millis()), dienst.status.first())
    }

    @Test
    fun ausschaltenBrichtAbUndLoeschtNichts() = runBlocking {
        einstellung.setzen(true)
        zugang.inHealthConnect[heute] = emptyList()
        planer.anstossen(60)
        dienst.ausschalten()
        assertTrue(auftraege().all { it.state == WorkInfo.State.CANCELLED })
        assertEquals(0, zugang.alleGeloescht)
        assertEquals(GesundheitStatus.Aus, dienst.status.first())
    }

    @Test
    fun auftragWiederholtFehlerUndGibtNachFuenfVersuchenAuf() = runBlocking {
        einstellung.setzen(true)
        eintrag("a")
        zugang.fehler = RemoteException("weg")
        val erster = TestListenableWorkerBuilder<GesundheitAuftrag>(context).setWorkerFactory(fabrik).build()
        assertEquals(ListenableWorker.Result.retry(), erster.doWork())
        zugang.fehler = RemoteException("weg")
        val letzter = TestListenableWorkerBuilder<GesundheitAuftrag>(context).setWorkerFactory(fabrik).setRunAttemptCount(4).build()
        assertEquals(ListenableWorker.Result.success(), letzter.doWork())
        assertEquals(listOf(heute), db.hcOffenDao().alle())
        assertEquals(GesundheitStatus.Fehler("Health Connect war nicht erreichbar"), dienst.status.first())
    }

    @Test
    fun statusInDerRangfolge() = runBlocking {
        zugang.verfuegbar = false
        einstellung.setzen(true)
        assertEquals(GesundheitStatus.NichtVerfuegbar, dienst.status.first())
        zugang.verfuegbar = true
        einstellung.setzen(false)
        assertEquals(GesundheitStatus.Aus, dienst.status.first())
        einstellung.setzen(true)
        assertEquals(GesundheitStatus.Bereit(null), dienst.status.first())
        zugang.erlaubt = false
        assertEquals(false, dienst.erlaubnisPruefen())
        assertEquals(GesundheitStatus.ErlaubnisFehlt, dienst.status.first())
    }

    @Test
    fun wiederErteilteErlaubnisHoltDieTageNach() = runBlocking {
        einstellung.setzen(true)
        eintrag("a")
        zugang.erlaubt = false
        assertEquals(false, dienst.erlaubnisPruefen())
        assertEquals(emptyList(), auftraege())
        zugang.erlaubt = true
        assertEquals(true, dienst.erlaubnisPruefen())
        warteBis { auftraege().singleOrNull()?.state == WorkInfo.State.SUCCEEDED }
        assertEquals(emptyList(), db.hcOffenDao().alle())
        // Schon erlaubt: Ein erneutes Prüfen (Seite kommt nach vorn) plant nichts Neues
        dienst.erlaubnisPruefen()
        assertEquals(1, auftraege().size)
    }

    @Test
    fun foodyDatenLoeschen() = runBlocking {
        zugang.inHealthConnect[heute] = emptyList()
        assertEquals(LoeschErgebnis.GELOESCHT, dienst.foodyDatenLoeschen())
        assertEquals(1, zugang.alleGeloescht)
        zugang.fehler = SecurityException("keine Erlaubnis")
        assertEquals(LoeschErgebnis.OHNE_ERLAUBNIS, dienst.foodyDatenLoeschen())
        zugang.fehler = RemoteException("weg")
        assertEquals(LoeschErgebnis.FEHLER, dienst.foodyDatenLoeschen())
    }
}
