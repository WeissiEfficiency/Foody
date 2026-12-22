package de.foody.core.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.time.TimeRangeFilter
import kotlin.reflect.KClass

/** Höchstens so viele Datensätze je `insertRecords` (Health Connect: „at most 1000 records per write request“). */
const val HOECHSTENS_JE_AUFRUF = 1000

/**
 * Schmale Schnittstelle vor dem [HealthConnectClient], ohne Wissen über die Daten einer App (ADR 0030); im Test ein
 * Ersatz. Welche Erlaubnisse, welche Art von Datensätzen und welcher Zeitraum, sagt die App.
 */
interface HealthConnectZugang {
    /** Health Connect ist auf dem Gerät nutzbar (`getSdkStatus` = `SDK_AVAILABLE`); ab Android 14 Teil des Systems. */
    fun verfuegbar(): Boolean

    /** Alle [erlaubnisse] sind erteilt (`getGrantedPermissions`). */
    suspend fun erlaubt(erlaubnisse: Set<String>): Boolean

    /** Schreibt [datensaetze] in Stücken zu höchstens [HOECHSTENS_JE_AUFRUF]. */
    suspend fun schreiben(datensaetze: List<Record>)

    /** Löscht die eigenen Datensätze der Art [art] in [zeitraum]; Daten anderer Apps bleiben unberührt. */
    suspend fun loeschen(art: KClass<out Record>, zeitraum: TimeRangeFilter)
}

/**
 * [HealthConnectZugang] über den echten [HealthConnectClient]; [client] wird erst gebraucht, wenn Health Connect
 * [verfuegbar] ist.
 *
 * Gelöscht wird mit `deleteRecords(recordType, timeRangeFilter)`. Laut Dokumentation des `HealthConnectClient` trifft
 * das nur die eigenen Datensätze: „Deletes any Record of the given recordType in the given timeRangeFilter
 * (automatically filtered to Record belonging to the calling application).“
 */
class HealthConnectClientZugang(private val sdkStatus: () -> Int, client: () -> HealthConnectClient) : HealthConnectZugang {
    /** Der Client des Geräts; [context] ist der der App, nicht der einer Activity. */
    constructor(context: Context) : this({ HealthConnectClient.getSdkStatus(context) }, { HealthConnectClient.getOrCreate(context) })

    private val client by lazy(client)

    override fun verfuegbar(): Boolean = sdkStatus() == HealthConnectClient.SDK_AVAILABLE

    override suspend fun erlaubt(erlaubnisse: Set<String>): Boolean = client.permissionController.getGrantedPermissions().containsAll(erlaubnisse)

    override suspend fun schreiben(datensaetze: List<Record>) {
        for (stueck in datensaetze.chunked(HOECHSTENS_JE_AUFRUF)) client.insertRecords(stueck)
    }

    override suspend fun loeschen(art: KClass<out Record>, zeitraum: TimeRangeFilter) {
        client.deleteRecords(art, zeitraum)
    }
}
