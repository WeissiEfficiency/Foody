package de.foody.core.gesundheit

import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.time.TimeRangeFilter
import de.foody.core.healthconnect.HealthConnectZugang
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.reflect.KClass

/** Ersatz für den [HealthConnectZugang]: merkt sich Lösch- und Schreibaufrufe. */
internal class ErsatzHealthConnect(var verfuegbar: Boolean = true, var erteilt: Set<String> = emptySet()) : HealthConnectZugang {
    val geloescht = mutableListOf<Pair<KClass<out Record>, TimeRangeFilter>>()
    val geschrieben = mutableListOf<List<Record>>()

    override fun verfuegbar() = verfuegbar

    override suspend fun erlaubt(erlaubnisse: Set<String>) = erteilt.containsAll(erlaubnisse)

    override suspend fun schreiben(datensaetze: List<Record>) {
        geschrieben += datensaetze
    }

    override suspend fun loeschen(art: KClass<out Record>, zeitraum: TimeRangeFilter) {
        geloescht += art to zeitraum
    }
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
