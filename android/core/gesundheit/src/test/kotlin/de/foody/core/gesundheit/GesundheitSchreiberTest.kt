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
    private val schreiber = GesundheitSchreiber(
        einstellung, zugang, offen, GesundheitAbbildung({ ZoneOffset.UTC }, { geraet(411, null, null) }), uhr,
    )
    private val montag = LocalDate.of(2026, 12, 21)
    private val sonntag = montag.minusDays(1)

    @After
    fun tearDown() = db.close()

    private suspend fun eintrag(id: String, tag: LocalDate = montag, kj: String = "1000") = db.tagebuchDao().upsert(
        TagebuchEintragEntity(
            id = id, datum = tag, mahlzeit = "FRUEHSTUECK", art = TagebuchArt.FREI, name = id, energieKj = BigDecimal(kj), createdAt = 1, updatedAt = 1,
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
    fun ersetztJeTagErstLoeschenDannSchreibenUndErledigt() = runTest {
        einstellung.setzen(true)
        eintrag("a")
        eintrag("b")
        eintrag("c", tag = sonntag)
        assertEquals(Lauf.Fertig(2, nochOffen = false), schreiber.ausfuehren())
        assertEquals(listOf("löschen $sonntag", "schreiben [c]", "löschen $montag", "schreiben [a, b]"), zugang.aufrufe)
        assertEquals(emptyList(), offen.alle())
        assertEquals(uhr.millis(), einstellung.zuletztGeschrieben.value)
        assertEquals(Device.TYPE_PHONE, zugang.inHealthConnect.getValue(montag).first().metadata.device?.type)
        // Gelöscht: der Tag wird leer geschrieben, also nur gelöscht
        db.tagebuchDao().loeschen("c")
        schreiber.ausfuehren()
        assertEquals(listOf("löschen $sonntag", "schreiben []"), zugang.aufrufe.takeLast(2))
        assertFalse(sonntag in zugang.inHealthConnect)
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
}
