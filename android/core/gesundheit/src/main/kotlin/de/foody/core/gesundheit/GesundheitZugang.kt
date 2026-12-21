package de.foody.core.gesundheit

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** Die einzige Erlaubnis, die Foody in Health Connect braucht: Ernährung schreiben. Gelesen wird nichts. */
val ERLAUBNIS_ERNAEHRUNG: String = HealthPermission.getWritePermission(NutritionRecord::class)

/** Höchstens so viele Datensätze je `insertRecords` (Health Connect: „at most 1000 records per write request“). */
const val HOECHSTENS_JE_AUFRUF = 1000

/** Schmale Schnittstelle vor dem [HealthConnectClient]: alles, was Foody von Health Connect braucht; im Test ein Ersatz. */
interface GesundheitZugang {
    /** Health Connect ist auf dem Gerät nutzbar (`getSdkStatus` = `SDK_AVAILABLE`); ab Android 14 Teil des Systems. */
    fun verfuegbar(): Boolean

    /** Die Erlaubnis [ERLAUBNIS_ERNAEHRUNG] ist erteilt (`getGrantedPermissions`). */
    suspend fun erlaubt(): Boolean

    /** Löscht Foodys Ernährungsdatensätze von [datum], 0 bis 24 Uhr in der Ortszeit jedes Datensatzes. */
    suspend fun tagLoeschen(datum: LocalDate)

    /** Schreibt [datensaetze] in Stücken zu höchstens [HOECHSTENS_JE_AUFRUF]. */
    suspend fun schreiben(datensaetze: List<NutritionRecord>)

    /** Löscht alle Ernährungsdatensätze von Foody. */
    suspend fun allesLoeschen()
}

/**
 * [GesundheitZugang] über den echten [HealthConnectClient]; [client] wird erst gebraucht, wenn Health Connect
 * [verfuegbar] ist.
 *
 * Gelöscht wird mit `deleteRecords(NutritionRecord::class, TimeRangeFilter)`. Laut Dokumentation des
 * `HealthConnectClient` trifft das nur die eigenen Datensätze: „Deletes any Record of the given recordType in the given
 * timeRangeFilter (automatically filtered to Record belonging to the calling application).“ Ernährung anderer Apps
 * bleibt also unberührt, auch beim Löschen über den ganzen Zeitbereich ([allesLoeschen]).
 */
class HealthConnectZugang(
    private val sdkStatus: () -> Int,
    client: () -> HealthConnectClient,
    private val jetzt: () -> Instant = Instant::now,
) : GesundheitZugang {
    private val client by lazy(client)

    override fun verfuegbar(): Boolean = sdkStatus() == HealthConnectClient.SDK_AVAILABLE

    override suspend fun erlaubt(): Boolean = ERLAUBNIS_ERNAEHRUNG in client.permissionController.getGrantedPermissions()

    override suspend fun tagLoeschen(datum: LocalDate) {
        client.deleteRecords(NutritionRecord::class, TimeRangeFilter.between(datum.atStartOfDay(), datum.plusDays(1).atStartOfDay()))
    }

    override suspend fun schreiben(datensaetze: List<NutritionRecord>) {
        for (stueck in datensaetze.chunked(HOECHSTENS_JE_AUFRUF)) client.insertRecords(stueck)
    }

    /** Vom Beginn der Unix-Zeit bis zehn Jahre nach [jetzt]: weiter als jedes Tagebuch. */
    override suspend fun allesLoeschen() {
        val ende = ZonedDateTime.ofInstant(jetzt(), ZoneOffset.UTC).plusYears(ZEHN_JAHRE).toInstant()
        client.deleteRecords(NutritionRecord::class, TimeRangeFilter.between(Instant.EPOCH, ende))
    }

    private companion object {
        const val ZEHN_JAHRE = 10L
    }
}
