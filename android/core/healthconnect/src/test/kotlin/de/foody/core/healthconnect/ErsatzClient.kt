package de.foody.core.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.aggregate.AggregationResultGroupedByDuration
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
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
import kotlin.reflect.KClass

/** Ersatz für den [HealthConnectClient]: merkt sich Lösch- und Schreibaufrufe; nur, was [HealthConnectClientZugang] braucht. */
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
