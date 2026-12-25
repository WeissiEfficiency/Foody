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

/**
 * Planer, Auftrag und Steuerung: Eine Änderung im Tagebuch plant eingeschaltet einen Auftrag in einer Minute,
 * ausgeschaltet nichts; Einschalten merkt die letzten 30 Tage vor und plant sofort; der Auftrag wiederholt Fehler und
 * plant danach einen späten Lauf; Ausschalten lässt einen laufenden Auftrag zu Ende laufen.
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
    private val uhr = Clock.fixed(Instant.parse("2026-12-21T20:00:00Z"), ZoneOffset.UTC)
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
        planer = GesundheitPlaner(context, einstellung, offen, uhr, bereich)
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
        // Der Tag ist offen, geplant wurde nichts
        assertEquals(listOf(heute), db.hcOffenDao().alle())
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
        // Was vorgemerkt ist, sieht der Lauf beim Schreiben (danach erledigt er es; der Auftrag läuft sofort los)
        var vorgemerkt = emptyList<LocalDate>()
        zugang.waehrendDesSchreibens = { vorgemerkt = db.hcOffenDao().alle() }
        dienst.einschalten()
        // Ohne Verzögerung läuft der Auftrag sofort und schreibt beide Tage
        warteBis { auftraege().singleOrNull()?.state == WorkInfo.State.SUCCEEDED }
        assertEquals(0, auftraege().single().initialDelayMillis)
        assertEquals(listOf(heute.minusDays(30), heute), vorgemerkt)
        assertEquals(emptyList(), db.hcOffenDao().alle())
        assertEquals(setOf(heute.minusDays(30), heute), zugang.inHealthConnect.keys)
        assertEquals(GesundheitStatus.Bereit(uhr.millis()), dienst.status.first())
    }

    @Test
    fun jedeAenderungImTagebuchPlantAuchOhneNeuenTag() = runBlocking {
        einstellung.setzen(true)
        planer.beimStart()
        eintrag("a")
        warteBis { wartend().isNotEmpty() }
        workManager.cancelAllWork().result.get()
        // Noch ein Eintrag am selben Tag: Die Zahl der offenen Tage bleibt 1, geplant wird trotzdem
        eintrag("b")
        warteBis { wartend().isNotEmpty() }
        assertEquals(listOf(heute), db.hcOffenDao().alle())
    }

    @Test
    fun tagWaehrendEinesLaufsKommtHinterIhn() = runBlocking {
        einstellung.setzen(true)
        eintrag("a")
        zugang.waehrendDesSchreibens = {
            // Der laufende Auftrag hat die offenen Tage schon gelesen; jetzt kommt ein Tag dazu
            eintrag("b", heute.minusDays(1))
            planer.anstossen(0)
        }
        planer.anstossen(0)
        // Ein zweiter Auftrag hinter dem laufenden, nicht verworfen (KEEP)
        warteBis { auftraege().size == 2 && auftraege().all { it.state == WorkInfo.State.SUCCEEDED } }
        assertEquals(emptyList(), db.hcOffenDao().alle())
        assertEquals(setOf(heute.minusDays(1), heute), zugang.inHealthConnect.keys)
    }

    @Test
    fun ausschaltenLaesstDenLaufendenZuEndeUndLoeschtNichts() = runBlocking {
        einstellung.setzen(true)
        eintrag("a")
        // Ausgeschaltet, nachdem der Lauf den Tag in Health Connect gelöscht hat: Er schreibt ihn trotzdem wieder
        zugang.waehrendDesSchreibens = { dienst.ausschalten() }
        planer.anstossen(0)
        warteBis { auftraege().singleOrNull()?.state?.isFinished == true }
        assertEquals(WorkInfo.State.SUCCEEDED, auftraege().single().state)
        assertEquals(setOf(heute), zugang.inHealthConnect.keys)
        assertEquals(0, zugang.alleGeloescht)
        assertEquals(GesundheitStatus.Aus, dienst.status.first())
        // Ein wartender Auftrag schreibt nach dem Ausschalten nichts mehr
        einstellung.setzen(true)
        eintrag("b", heute.minusDays(1))
        planer.anstossen(60)
        dienst.ausschalten()
        val wartender = wartend().single()
        WorkManagerTestInitHelper.getTestDriver(context)!!.setInitialDelayMet(wartender.id)
        warteBis { workManager.getWorkInfoById(wartender.id).get()?.state == WorkInfo.State.SUCCEEDED }
        assertEquals(setOf(heute), zugang.inHealthConnect.keys)
        assertEquals(listOf(heute.minusDays(1)), db.hcOffenDao().alle())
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
        // Aufgegeben: ein später Lauf in 6 Stunden, damit der Tag nicht liegen bleibt
        assertEquals(TimeUnit.HOURS.toMillis(6), wartend().single().initialDelayMillis)
    }

    @Test
    fun eintragVorSeinerUhrzeitPlantDenLaufDanach() = runBlocking {
        einstellung.setzen(true)
        // Es ist 20:00; der Snack von morgen ist um 15:31 so weit: in 19:31 h, eine Sekunde danach
        eintrag("morgen", heute.plusDays(1))
        val lauf = TestListenableWorkerBuilder<GesundheitAuftrag>(context).setWorkerFactory(fabrik).build()
        assertEquals(ListenableWorker.Result.success(), lauf.doWork())
        assertEquals(TimeUnit.MINUTES.toMillis(19 * 60 + 31) + 1000, wartend().single().initialDelayMillis)
        assertEquals(listOf(heute.plusDays(1)), db.hcOffenDao().alle())
        // Wartet schon einer, kommt keiner dazu; eine Änderung ersetzt ihn durch einen baldigen
        lauf.doWork()
        assertEquals(1, auftraege().size)
        planer.anstossen(60)
        assertEquals(TimeUnit.SECONDS.toMillis(60), wartend().single().initialDelayMillis)
    }

    /** Innerhalb der Minute gelöscht: Der geplante Lauf findet den Tag ohne den Eintrag, nach Health Connect kam er nie. */
    @Test
    fun innerhalbDerMinuteGeloeschtGehtNieHinaus() = runBlocking {
        einstellung.setzen(true)
        planer.beimStart()
        // Es ist 20:00, der Snack von heute ginge sofort
        eintrag("versehen")
        warteBis { wartend().isNotEmpty() }
        assertEquals(emptyList(), zugang.aufrufe)
        val erster = wartend().single().id
        db.tagebuchDao().loeschen("versehen")
        // Das Löschen plant neu; der Lauf danach schreibt nichts
        warteBis { wartend().singleOrNull()?.let { it.id != erster } == true }
        WorkManagerTestInitHelper.getTestDriver(context)!!.setInitialDelayMet(wartend().single().id)
        warteBis { auftraege().single().state == WorkInfo.State.SUCCEEDED }
        assertEquals(listOf("löschen $heute", "schreiben []"), zugang.aufrufe)
        assertEquals(emptyList(), db.hcOffenDao().alle())
    }

    /** Heute vor der festen Uhrzeit: schreibt gleich und plant den Lauf danach, nur einen (keine Schleife). */
    @Test
    fun frueherEintragWirdGeschriebenUndPlantGenauEinenLauf() = runBlocking {
        einstellung.setzen(true)
        db.tagebuchDao().upsert(
            TagebuchEintragEntity(id = "a", datum = heute, mahlzeit = "ABENDESSEN", art = TagebuchArt.FREI, name = "a", energieKj = BigDecimal("100"), createdAt = 1, updatedAt = 1),
        )
        val mittags = Clock.fixed(Instant.parse("2026-12-21T12:00:00Z"), ZoneOffset.UTC)
        planer = GesundheitPlaner(context, einstellung, OffeneTage(db), mittags, bereich)
        schreiber = GesundheitSchreiber(einstellung, zugang, OffeneTage(db), GesundheitAbbildung({ ZoneOffset.UTC }, { geraet(411, null, null) }), mittags)
        TestListenableWorkerBuilder<GesundheitAuftrag>(context).setWorkerFactory(fabrik).build().doWork()
        assertEquals(mittags.instant(), zugang.inHealthConnect.getValue(heute).single().endTime)
        assertEquals(TimeUnit.MINUTES.toMillis(7 * 60 + 1) + 1000, wartend().single().initialDelayMillis)
        assertEquals(1, auftraege().size)
        assertEquals(listOf("löschen $heute", "schreiben [a]"), zugang.aufrufe)
    }

    @Test
    fun statusInDerRangfolge() = runBlocking {
        zugang.verfuegbar = false
        assertEquals(GesundheitStatus.NichtVerfuegbar(an = false), dienst.status.first())
        // Eingeschaltet und dann nicht mehr verfügbar: Der Status sagt es, damit sich der Schalter ausschalten lässt
        einstellung.setzen(true)
        assertEquals(GesundheitStatus.NichtVerfuegbar(an = true), dienst.status.first())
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
        assertEquals(LoeschErgebnis.GELOESCHT, dienst.foodyDatenLoeschen())
        assertEquals(1, zugang.alleGeloescht)
        zugang.fehler = SecurityException("keine Erlaubnis")
        assertEquals(LoeschErgebnis.OHNE_ERLAUBNIS, dienst.foodyDatenLoeschen())
        zugang.fehler = RemoteException("weg")
        assertEquals(LoeschErgebnis.FEHLER, dienst.foodyDatenLoeschen())
    }
}
