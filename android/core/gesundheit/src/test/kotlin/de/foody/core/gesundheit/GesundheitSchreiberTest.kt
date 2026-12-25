package de.foody.core.gesundheit

import android.content.Context
import android.os.RemoteException
import androidx.health.connect.client.records.metadata.Device
import androidx.room.Room
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.gesundheit.OffeneTage
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.test.runTest
import org.junit.After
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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ein Lauf der Aufgabe: nur eingeschaltet, verfügbar und mit Erlaubnis; Tage erst nach Erfolg erledigt. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GesundheitSchreiberTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(context, FoodyDatenbank::class.java).addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
    private val offen = OffeneTage(db)
    private val einstellung = GesundheitEinstellung(context.getSharedPreferences("gesundheit-test", Context.MODE_PRIVATE).apply { edit().clear().commit() })
    private val zugang = ErsatzZugang()
    private val uhr = Clock.fixed(Instant.parse("2026-12-21T12:00:00Z"), ZoneOffset.UTC)
    private val abbildung = GesundheitAbbildung({ ZoneOffset.UTC }, { geraet(411, null, null) })
    private val schreiber = GesundheitSchreiber(einstellung, zugang, offen, abbildung, uhr)
    private val montag = LocalDate.of(2026, 12, 21)
    private val sonntag = montag.minusDays(1)

    @After
    fun tearDown() = db.close()

    private suspend fun eintrag(id: String, tag: LocalDate = montag, kj: String = "1000", version: Long = 1, mahlzeit: String = "FRUEHSTUECK") = db.tagebuchDao().upsert(
        TagebuchEintragEntity(
            id = id, datum = tag, mahlzeit = mahlzeit, art = TagebuchArt.FREI, name = id, energieKj = BigDecimal(kj), createdAt = 1, updatedAt = version,
        ),
    )

    @Test
    fun ausgeschaltetSchreibtNichts() = runTest {
        eintrag("a")
        assertEquals(Lauf.Gesperrt, schreiber.ausfuehren())
        assertEquals(emptyList(), zugang.aufrufe)
        assertEquals(listOf(montag), offen.alle())
    }

    @Test
    fun nichtVerfuegbarOderOhneErlaubnisSchreibtNichtsUndDieTageBleiben() = runTest {
        einstellung.setzen(true)
        eintrag("a")
        zugang.verfuegbar = false
        assertEquals(Lauf.Gesperrt, schreiber.ausfuehren())
        zugang.verfuegbar = true
        zugang.erlaubt = false
        assertEquals(Lauf.Gesperrt, schreiber.ausfuehren())
        assertEquals(false, einstellung.erlaubt.value)
        assertEquals(emptyList(), zugang.aufrufe)
        assertEquals(listOf(montag), offen.alle())
        // Erlaubnis wieder da: die offenen Tage werden nachgeholt
        zugang.erlaubt = true
        assertEquals(Lauf.Fertig(1, nochOffen = false), schreiber.ausfuehren())
        assertEquals(emptyList(), offen.alle())
    }

    @Test
    fun erstAlleTageLoeschenDannAlleSchreibenUndErledigen() = runTest {
        einstellung.setzen(true)
        eintrag("a")
        eintrag("b")
        eintrag("c", tag = sonntag)
        assertEquals(Lauf.Fertig(2, nochOffen = false), schreiber.ausfuehren())
        assertEquals(listOf("löschen $sonntag", "löschen $montag", "schreiben [c, a, b]"), zugang.aufrufe)
        assertEquals(emptyList(), offen.alle())
        assertEquals(uhr.millis(), einstellung.zuletztGeschrieben.value)
        assertEquals(Device.TYPE_PHONE, zugang.inHealthConnect.getValue(montag).first().metadata.device?.type)
        // Gelöscht: der Tag wird leer geschrieben, also nur gelöscht
        db.tagebuchDao().loeschen("c")
        schreiber.ausfuehren()
        assertEquals(listOf("löschen $sonntag", "schreiben []"), zugang.aufrufe.takeLast(2))
        assertFalse(sonntag in zugang.inHealthConnect)
    }

    /** Ein Lauf zu einer anderen Zeit am selben Bestand. */
    private fun schreiberUm(zeit: String) = GesundheitSchreiber(einstellung, zugang, offen, abbildung, Clock.fixed(Instant.parse(zeit), ZoneOffset.UTC))

    /** Was am Montag in Health Connect steht, als „id Ende“. */
    private fun amMontag() = zugang.inHealthConnect[montag].orEmpty().map { "${it.metadata.clientRecordId} ${it.endTime}" }.sorted()

    @Test
    fun fruehEingetragenStehtVorerstMitDerAktuellenZeitDa() = runTest {
        einstellung.setzen(true)
        eintrag("f")
        eintrag("abend", mahlzeit = "ABENDESSEN")
        eintrag("morgen", tag = montag.plusDays(1))
        // Mittags: das Abendessen vorerst um 12:00, der Eintrag für morgen noch gar nicht; geschrieben wird nur einmal
        assertEquals(Lauf.Fertig(2, nochOffen = false, wartetBis = Instant.parse("2026-12-21T19:01:00Z")), schreiber.ausfuehren())
        assertEquals(listOf("löschen $montag", "löschen ${montag.plusDays(1)}", "schreiben [abend, f]"), zugang.aufrufe)
        assertEquals(listOf("abend 2026-12-21T12:00:00Z", "f 2026-12-21T08:01:00Z"), amMontag())
        assertEquals(setOf(montag), zugang.inHealthConnect.keys)
        assertEquals(listOf(montag, montag.plusDays(1)), offen.alle())
        // Nach 19:01 steht es mit der festen Uhrzeit da, nicht doppelt, und der Tag ist fertig; morgen wartet weiter
        assertEquals(Lauf.Fertig(2, nochOffen = false, wartetBis = Instant.parse("2026-12-22T08:01:00Z")), schreiberUm("2026-12-21T19:01:00Z").ausfuehren())
        assertEquals(listOf("abend 2026-12-21T19:01:00Z", "f 2026-12-21T08:01:00Z"), amMontag())
        assertEquals(listOf(montag.plusDays(1)), offen.alle())
    }

    @Test
    fun frueherEintragSpaeterGeloeschtVerschwindet() = runTest {
        einstellung.setzen(true)
        eintrag("f")
        eintrag("abend", mahlzeit = "ABENDESSEN")
        schreiber.ausfuehren()
        assertEquals(2, amMontag().size)
        db.tagebuchDao().loeschen("abend")
        assertEquals(Lauf.Fertig(1, nochOffen = false), schreiberUm("2026-12-21T13:00:00Z").ausfuehren())
        assertEquals(listOf("f 2026-12-21T08:01:00Z"), amMontag())
        assertEquals(emptyList(), offen.alle())
    }

    /** Vom frühen Abendessen heute auf morgen verschoben: Der vorläufige Datensatz verschwindet, morgen wartet. */
    @Test
    fun frueherEintragAufMorgenVerschoben() = runTest {
        einstellung.setzen(true)
        eintrag("abend", mahlzeit = "ABENDESSEN")
        schreiber.ausfuehren()
        eintrag("abend", tag = montag.plusDays(1), version = 2, mahlzeit = "ABENDESSEN")
        schreiber.ausfuehren()
        assertEquals(emptySet(), zugang.inHealthConnect.keys)
        assertEquals(listOf(montag.plusDays(1)), offen.alle())
    }

    /** Eine Änderung, die noch keine Minute alt ist, hält den ganzen Lauf auf; gleich wieder gelöscht geht sie nie hinaus. */
    @Test
    fun inDerErstenMinuteGehtNichtsHinaus() = runTest {
        einstellung.setzen(true)
        eintrag("alt", tag = sonntag)
        val ebenEingetragen = Instant.parse("2026-12-21T11:59:30Z")
        eintrag("eben", version = ebenEingetragen.toEpochMilli(), mahlzeit = "ABENDESSEN")
        assertEquals(Lauf.Fertig(0, nochOffen = false, wartetBis = ebenEingetragen.plusSeconds(60)), schreiber.ausfuehren())
        assertEquals(emptyList(), zugang.aufrufe)
        assertEquals(listOf(sonntag, montag), offen.alle())
        db.tagebuchDao().loeschen("eben")
        assertEquals(Lauf.Fertig(2, nochOffen = false), schreiberUm("2026-12-21T12:00:30Z").ausfuehren())
        assertEquals("schreiben [alt]", zugang.aufrufe.last())
        assertEquals(emptyList(), offen.alle())
    }

    /** Eingetragen, während ein Lauf schreibt: nicht noch im selben Lauf, sondern nach der Minute. */
    @Test
    fun eintragWaehrendDesLaufsWartetSeineMinute() = runTest {
        einstellung.setzen(true)
        eintrag("f")
        zugang.waehrendDesSchreibens = { eintrag("neu", version = uhr.millis()) }
        assertEquals(Lauf.Fertig(1, nochOffen = false, wartetBis = uhr.instant().plusSeconds(60)), schreiber.ausfuehren())
        assertEquals(listOf("f 2026-12-21T08:01:00Z"), amMontag())
        assertEquals(listOf(montag), offen.alle())
        assertEquals(uhr.millis(), einstellung.zuletztGeschrieben.value)
    }

    @Test
    fun aenderungAnEinemWartendenTagKommtImSelbenLaufNochDran() = runTest {
        einstellung.setzen(true)
        eintrag("abend", mahlzeit = "ABENDESSEN")
        zugang.waehrendDesSchreibens = {
            eintrag("f")
        }
        assertEquals(Lauf.Fertig(2, nochOffen = false, wartetBis = Instant.parse("2026-12-21T19:01:00Z")), schreiber.ausfuehren())
        assertEquals("schreiben [abend, f]", zugang.aufrufe.last())
        assertEquals(listOf(montag), offen.alle())
    }

    @Test
    fun fehlerLaesstDenTagOffenUndWirdAufgezeichnet() = runTest {
        einstellung.setzen(true)
        eintrag("a")
        zugang.fehler = RemoteException("weg")
        assertEquals(Lauf.Fehler, schreiber.ausfuehren())
        assertEquals(listOf(montag), offen.alle())
        assertEquals("Health Connect war nicht erreichbar", einstellung.fehler.value)
        assertNull(einstellung.zuletztGeschrieben.value)
        // Der nächste Lauf holt ihn nach, der Fehler ist vorbei
        assertEquals(Lauf.Fertig(1, nochOffen = false), schreiber.ausfuehren())
        assertNull(einstellung.fehler.value)
        assertEquals(emptyList(), offen.alle())
    }

    @Test
    fun entzogeneErlaubnisWaehrendDesLaufs() = runTest {
        einstellung.setzen(true)
        eintrag("a")
        zugang.fehler = SecurityException("entzogen")
        assertEquals(Lauf.Gesperrt, schreiber.ausfuehren())
        assertEquals(false, einstellung.erlaubt.value)
        assertEquals(listOf(montag), offen.alle())
    }

    @Test
    fun aenderungWaehrendDesSchreibensKommtImSelbenLaufNochDran() = runTest {
        einstellung.setzen(true)
        eintrag("a")
        zugang.waehrendDesSchreibens = { eintrag("a", kj = "2000") }
        assertEquals(Lauf.Fertig(2, nochOffen = false), schreiber.ausfuehren())
        assertEquals(listOf("löschen $montag", "schreiben [a]", "löschen $montag", "schreiben [a]"), zugang.aufrufe)
        assertEquals(2000.0, zugang.inHealthConnect.getValue(montag).single().energy!!.inKilojoules, 1e-9)
        assertTrue(offen.alle().isEmpty())
    }

    @Test
    fun eintragAufEinenFrueherenTagVerschoben() = runTest {
        einstellung.setzen(true)
        eintrag("a", version = 5)
        schreiber.ausfuehren()
        assertEquals(listOf(montag), zugang.inHealthConnect.keys.toList())
        // Auf Sonntag verschoben, mit kleinerer Version (die Uhr des anderen Geräts geht nach): Ein Upsert auf den
        // Datensatz am Montag verwürfe Health Connect still, das Löschen des Montags nähme ihn danach mit
        eintrag("a", tag = sonntag, version = 2)
        assertEquals(listOf(sonntag, montag), offen.alle())
        assertEquals(Lauf.Fertig(2, nochOffen = false), schreiber.ausfuehren())
        assertEquals(mapOf(sonntag to listOf("a")), zugang.inHealthConnect.mapValues { (_, d) -> d.map { it.metadata.clientRecordId } })
        assertEquals(2L, zugang.inHealthConnect.getValue(sonntag).single().metadata.clientRecordVersion)
        // Und mit größerer Version zurück auf Montag
        eintrag("a", tag = montag, version = 9)
        schreiber.ausfuehren()
        assertEquals(listOf(montag), zugang.inHealthConnect.keys.toList())
    }

    @Test
    fun offeneTageVorDreissigTagenWerdenVerworfen() = runTest {
        einstellung.setzen(true)
        // Etwa nach dem Wiederherstellen einer Sicherung oder dem ersten Sync: auch sehr alte Tage sind offen
        eintrag("uralt", tag = montag.minusDays(400))
        eintrag("alt", tag = montag.minusDays(31))
        eintrag("grenze", tag = montag.minusDays(30))
        eintrag("a")
        assertEquals(Lauf.Fertig(2, nochOffen = false), schreiber.ausfuehren())
        assertEquals(setOf(montag.minusDays(30), montag), zugang.inHealthConnect.keys)
        assertEquals(listOf("löschen ${montag.minusDays(30)}", "löschen $montag", "schreiben [grenze, a]"), zugang.aufrufe)
        assertEquals(emptyList(), offen.alle())
    }

    @Test
    fun allesLoeschenLaesstAlteTageInHealthConnectStehen() = runTest {
        einstellung.setzen(true)
        val alterTag = montag.minusDays(40)
        eintrag("alt", tag = alterTag)
        eintrag("a")
        // Der alte Tag steht schon in Health Connect (geschrieben, als er noch keine 30 Tage alt war)
        zugang.schreiben(abbildung.tagesdaten(alterTag, offen.eintraege(alterTag), uhr.instant()).datensaetze)
        schreiber.ausfuehren()
        assertEquals(setOf(alterTag, montag), zugang.inHealthConnect.keys)
        // „Alle Daten löschen“: Nur die letzten 30 Tage werden in Health Connect nachgezogen
        db.tagebuchDao().loeschen("alt")
        db.tagebuchDao().loeschen("a")
        assertEquals(Lauf.Fertig(1, nochOffen = false), schreiber.ausfuehren())
        assertEquals(setOf(alterTag), zugang.inHealthConnect.keys)
        assertEquals(emptyList(), offen.alle())
    }

    @Test
    fun fertigOhneTageSetztDenFehlerZurueck() = runTest {
        einstellung.setzen(true)
        einstellung.fehlgeschlagen("Schreiben fehlgeschlagen")
        assertEquals(Lauf.Fertig(0, nochOffen = false), schreiber.ausfuehren())
        assertNull(einstellung.fehler.value)
        // Nur verworfene alte Tage: ebenso
        eintrag("alt", tag = montag.minusDays(31))
        einstellung.fehlgeschlagen("Schreiben fehlgeschlagen")
        assertEquals(Lauf.Fertig(0, nochOffen = false), schreiber.ausfuehren())
        assertNull(einstellung.fehler.value)
        assertEquals(emptyList(), zugang.aufrufe)
    }
}
