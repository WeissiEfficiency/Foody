package de.foody.core.gesundheit

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.aggregate.AggregationResultGroupedByDuration
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ChangesResponse
import androidx.health.connect.client.response.InsertRecordsResponse
import androidx.health.connect.client.response.ReadRecordResponse
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import kotlin.reflect.KClass

/** Ersatz für den [HealthConnectClient]: merkt sich Lösch- und Schreibaufrufe; nur, was [HealthConnectZugang] braucht. */
internal class ErsatzClient(var erteilt: Set<String> = emptySet()) : HealthConnectClient {
    val geloescht = mutableListOf<Pair<KClass<out Record>, TimeRangeFilter>>()
    val geschrieben = mutableListOf<List<Record>>()

    override val permissionController = object : PermissionController {
        override suspend fun getGrantedPermissions(): Set<String> = erteilt

        override suspend fun revokeAllPermissions() = error("nicht gebraucht")
    }

    override suspend fun insertRecords(records: List<Record>): InsertRecordsResponse {
        geschrieben += records
        return InsertRecordsResponse(records.map { it.metadata.clientRecordId.orEmpty() })
    }

    override suspend fun deleteRecords(recordType: KClass<out Record>, timeRangeFilter: TimeRangeFilter) {
        geloescht += recordType to timeRangeFilter
    }

    override suspend fun updateRecords(records: List<Record>) = error("nicht gebraucht")

    override suspend fun deleteRecords(recordType: KClass<out Record>, recordIdsList: List<String>, clientRecordIdsList: List<String>) =
        error("nicht gebraucht")

    override suspend fun <T : Record> readRecord(recordType: KClass<T>, recordId: String): ReadRecordResponse<T> = error("nicht gebraucht")

    override suspend fun <T : Record> readRecords(request: ReadRecordsRequest<T>): ReadRecordsResponse<T> = error("nicht gebraucht")

    override suspend fun aggregate(request: AggregateRequest): AggregationResult = error("nicht gebraucht")

    override suspend fun aggregateGroupByDuration(request: AggregateGroupByDurationRequest): List<AggregationResultGroupedByDuration> =
        error("nicht gebraucht")

    override suspend fun aggregateGroupByPeriod(request: AggregateGroupByPeriodRequest): List<AggregationResultGroupedByPeriod> =
        error("nicht gebraucht")

    override suspend fun getChangesToken(request: ChangesTokenRequest): String = error("nicht gebraucht")

    override suspend fun getChanges(changesToken: String): ChangesResponse = error("nicht gebraucht")
}

/** Ersatz für den [GesundheitZugang]: ein Tagebuch je Tag in Health Connect; [fehler] wirft beim nächsten Schreiben. */
internal class ErsatzZugang(var verfuegbar: Boolean = true, var erlaubt: Boolean = true) : GesundheitZugang {
    val aufrufe = mutableListOf<String>()
    val inHealthConnect = mutableMapOf<LocalDate, List<NutritionRecord>>()
    var fehler: Exception? = null
    var alleGeloescht = 0

    /** Wird nach dem Löschen eines Tages und vor dem Schreiben ausgeführt (Änderung „während des Schreibens“). */
    var waehrendDesSchreibens: (suspend () -> Unit)? = null

    override fun verfuegbar() = verfuegbar

    override suspend fun erlaubt() = erlaubt

    override suspend fun tagLoeschen(datum: LocalDate) {
        aufrufe += "löschen $datum"
        inHealthConnect.remove(datum)
    }

    override suspend fun schreiben(datensaetze: List<NutritionRecord>) {
        waehrendDesSchreibens?.let {
            waehrendDesSchreibens = null
            it()
        }
        fehler?.let {
            fehler = null
            throw it
        }
        aufrufe += "schreiben ${datensaetze.map { it.metadata.clientRecordId }}"
        datensaetze.groupBy { it.startTime.atZone(java.time.ZoneOffset.UTC).toLocalDate() }.forEach { (tag, d) -> inHealthConnect[tag] = d }
    }

    override suspend fun allesLoeschen() {
        fehler?.let {
            fehler = null
            throw it
        }
        alleGeloescht++
        inHealthConnect.clear()
    }
}
