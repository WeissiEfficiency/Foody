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
import java.time.ZoneOffset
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

/**
 * Ersatz für den [GesundheitZugang]: Health Connect als Datensätze je `clientRecordId`, wie das echte: Ein Insert mit
 * einer vorhandenen ID ist ein Upsert und ersetzt den Datensatz nur bei größerer `clientRecordVersion`, sonst wird es
 * still verworfen; [tagLoeschen] löscht, was an dem Tag beginnt (UTC). [fehler] wirft beim nächsten Schreiben.
 */
internal class ErsatzZugang(var verfuegbar: Boolean = true, var erlaubt: Boolean = true) : GesundheitZugang {
    val aufrufe = mutableListOf<String>()
    private val gespeichert = linkedMapOf<String, NutritionRecord>()

    /** Was in Health Connect steht, nach Tag. */
    val inHealthConnect: Map<LocalDate, List<NutritionRecord>> get() = gespeichert.values.groupBy { it.tag() }
    var fehler: Exception? = null
    var alleGeloescht = 0

    /** Wird nach dem Löschen und vor dem Schreiben ausgeführt (Änderung „während des Schreibens“). */
    var waehrendDesSchreibens: (suspend () -> Unit)? = null

    override fun verfuegbar() = verfuegbar

    override suspend fun erlaubt() = erlaubt

    override suspend fun tagLoeschen(datum: LocalDate) {
        aufrufe += "löschen $datum"
        gespeichert.values.removeAll { it.tag() == datum }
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
        for (d in datensaetze) {
            val id = d.metadata.clientRecordId!!
            val vorhanden = gespeichert[id]
            if (vorhanden == null || d.metadata.clientRecordVersion > vorhanden.metadata.clientRecordVersion) gespeichert[id] = d
        }
    }

    override suspend fun allesLoeschen() {
        fehler?.let {
            fehler = null
            throw it
        }
        alleGeloescht++
        gespeichert.clear()
    }
}

private fun NutritionRecord.tag(): LocalDate = startTime.atZone(ZoneOffset.UTC).toLocalDate()
