package de.foody.core.gesundheit

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.time.TimeRangeFilter
import de.foody.core.healthconnect.HealthConnectZugang
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** Die einzige Erlaubnis, die Foody in Health Connect braucht: Ernährung schreiben. Gelesen wird nichts. */
val ERLAUBNIS_ERNAEHRUNG: String = HealthPermission.getWritePermission(NutritionRecord::class)

/** Die Erlaubnisse, die Foody anfragt: nur [ERLAUBNIS_ERNAEHRUNG]. */
val ERLAUBNISSE: Set<String> = setOf(ERLAUBNIS_ERNAEHRUNG)

/** Alles, was Foodys Tagebuch von Health Connect braucht: Ernährung je Tag; im Test ein Ersatz. */
interface GesundheitZugang {
    /** Health Connect ist auf dem Gerät nutzbar ([HealthConnectZugang.verfuegbar]). */
    fun verfuegbar(): Boolean

    /** Die Erlaubnis [ERLAUBNIS_ERNAEHRUNG] ist erteilt. */
    suspend fun erlaubt(): Boolean

    /** Löscht Foodys Ernährungsdatensätze von [datum], 0 bis 24 Uhr in der Ortszeit jedes Datensatzes. */
    suspend fun tagLoeschen(datum: LocalDate)

    /** Schreibt [datensaetze], wenn nötig in mehreren Aufrufen ([HealthConnectZugang.schreiben]). */
    suspend fun schreiben(datensaetze: List<NutritionRecord>)

    /** Löscht alle Ernährungsdatensätze von Foody. */
    suspend fun allesLoeschen()
}

/**
 * [GesundheitZugang] über den allgemeinen [HealthConnectZugang]: immer [ERLAUBNISSE] und [NutritionRecord]. Gelöscht
 * werden nur Foodys eigene Datensätze ([HealthConnectZugang.loeschen]); Ernährung anderer Apps bleibt unberührt, auch
 * beim Löschen über den ganzen Zeitbereich ([allesLoeschen]).
 */
internal class ErnaehrungZugang(private val zugang: HealthConnectZugang, private val jetzt: () -> Instant = Instant::now) : GesundheitZugang {
    override fun verfuegbar(): Boolean = zugang.verfuegbar()

    override suspend fun erlaubt(): Boolean = zugang.erlaubt(ERLAUBNISSE)

    override suspend fun tagLoeschen(datum: LocalDate) {
        zugang.loeschen(NutritionRecord::class, TimeRangeFilter.between(datum.atStartOfDay(), datum.plusDays(1).atStartOfDay()))
    }

    override suspend fun schreiben(datensaetze: List<NutritionRecord>) = zugang.schreiben(datensaetze)

    /** Vom Beginn der Unix-Zeit bis zehn Jahre nach [jetzt]: weiter als jedes Tagebuch. */
    override suspend fun allesLoeschen() {
        val ende = ZonedDateTime.ofInstant(jetzt(), ZoneOffset.UTC).plusYears(ZEHN_JAHRE).toInstant()
        zugang.loeschen(NutritionRecord::class, TimeRangeFilter.between(Instant.EPOCH, ende))
    }

    private companion object {
        const val ZEHN_JAHRE = 10L
    }
}
