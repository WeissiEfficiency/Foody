package de.foody.core.gesundheit

import androidx.health.connect.client.HealthConnectClient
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

/** Der echte Zugang vor einem Ersatz-Client: Verfügbarkeit, Erlaubnis, Löschen je Tag und Schreiben in Stücken. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class HealthConnectZugangTest {
    private val client = ErsatzClient()
    private var status = HealthConnectClient.SDK_AVAILABLE
    private val jetzt = Instant.parse("2026-12-21T12:00:00Z")
    private val zugang = HealthConnectZugang({ status }, { client }, { jetzt })

    private fun datensatz(i: Int): NutritionRecord {
        val beginn = Instant.parse("2026-12-21T08:00:00Z").plusSeconds(i.toLong())
        return NutritionRecord(
            startTime = beginn, startZoneOffset = ZoneOffset.UTC, endTime = beginn.plusSeconds(1), endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.manualEntry(clientRecordId = "t$i", clientRecordVersion = 1),
        )
    }

    @Test
    fun verfuegbarNurMitSdkAvailable() {
        assertTrue(zugang.verfuegbar())
        status = HealthConnectClient.SDK_UNAVAILABLE
        assertFalse(zugang.verfuegbar())
        status = HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED
        assertFalse(zugang.verfuegbar())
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
    fun schreibenInStueckenZuHoechstens1000() = runTest {
        zugang.schreiben((0 until 2500).map(::datensatz))
        assertEquals(listOf(1000, 1000, 500), client.geschrieben.map { it.size })
        zugang.schreiben(emptyList())
        assertEquals(3, client.geschrieben.size)
    }

    @Test
    fun allesLoeschenUeberEinenWeitenZeitbereich() = runTest {
        zugang.allesLoeschen()
        val (typ, filter) = client.geloescht.single()
        assertEquals(NutritionRecord::class, typ)
        assertEquals(TimeRangeFilter.between(Instant.EPOCH, Instant.parse("2036-12-21T12:00:00Z")), filter)
    }
}
