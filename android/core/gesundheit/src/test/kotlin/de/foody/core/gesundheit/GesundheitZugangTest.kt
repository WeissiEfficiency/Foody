package de.foody.core.gesundheit

import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Foodys Zugang vor einem Ersatz für Health Connect: Erlaubnis, Löschen je Tag und über alles, nur Ernährung. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GesundheitZugangTest {
    private val client = ErsatzHealthConnect()
    private val jetzt = Instant.parse("2026-12-21T12:00:00Z")
    private val zugang = ErnaehrungZugang(client) { jetzt }

    @Test
    fun verfuegbarUndSchreibenGehenDurch() = runTest {
        assertTrue(zugang.verfuegbar())
        client.verfuegbar = false
        assertFalse(zugang.verfuegbar())
        val beginn = Instant.parse("2026-12-21T08:00:00Z")
        val datensatz = NutritionRecord(
            startTime = beginn, startZoneOffset = ZoneOffset.UTC, endTime = beginn.plusSeconds(1), endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.manualEntry(clientRecordId = "t1", clientRecordVersion = 1),
        )
        zugang.schreiben(listOf(datensatz))
        assertEquals(listOf<List<Any>>(listOf(datensatz)), client.geschrieben)
    }

    @Test
    fun erlaubtNurMitSchreibrechtFuerErnaehrung() = runTest {
        assertEquals("android.permission.health.WRITE_NUTRITION", ERLAUBNIS_ERNAEHRUNG)
        assertFalse(zugang.erlaubt())
        client.erteilt = setOf("android.permission.health.READ_NUTRITION")
        assertFalse(zugang.erlaubt())
        client.erteilt = setOf(ERLAUBNIS_ERNAEHRUNG)
        assertTrue(zugang.erlaubt())
    }

    @Test
    fun tagLoeschenNimmtDenTagInOrtszeit() = runTest {
        zugang.tagLoeschen(LocalDate.of(2026, 12, 21))
        val (typ, filter) = client.geloescht.single()
        assertEquals(NutritionRecord::class, typ)
        assertEquals(TimeRangeFilter.between(LocalDate.of(2026, 12, 21).atStartOfDay(), LocalDate.of(2026, 12, 22).atStartOfDay()), filter)
    }

    @Test
    fun allesLoeschenUeberEinenWeitenZeitbereich() = runTest {
        zugang.allesLoeschen()
        val (typ, filter) = client.geloescht.single()
        assertEquals(NutritionRecord::class, typ)
        assertEquals(TimeRangeFilter.between(Instant.EPOCH, Instant.parse("2036-12-21T12:00:00Z")), filter)
    }
}
