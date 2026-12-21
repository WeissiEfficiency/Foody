package de.foody.core.gesundheit

import android.os.RemoteException
import de.foody.core.data.gesundheit.OffeneTage
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Ergebnis eines Laufs der Aufgabe. */
sealed interface Lauf {
    /** Ausgeschaltet, Health Connect nicht verfügbar oder ohne Erlaubnis: nichts geschrieben, die Tage bleiben offen. */
    data object Gesperrt : Lauf

    /** Alle offenen Tage geschrieben; [nochOffen]: Während des Laufs kam immer wieder etwas dazu. */
    data class Fertig(val tage: Int, val nochOffen: Boolean) : Lauf

    /** Health Connect hat einen Aufruf abgelehnt oder nicht beantwortet; die Tage bleiben offen. */
    data object Fehler : Lauf
}

/**
 * Ein Lauf der Aufgabe (ADR 0028, Punkt 4): Erst prüfen, ob eingeschaltet, Health Connect verfügbar und die Erlaubnis
 * da ist; fehlt etwas, schreibt er nichts. Sonst ersetzt er je offenem Tag Foodys Datensätze – Tag in Ortszeit löschen,
 * die Einträge des Tages schreiben – und erledigt den Tag erst danach, und nur, wenn er sich dabei nicht geändert hat.
 * Bricht der Lauf ab, bleibt der Tag offen und kommt beim nächsten wieder dran.
 */
class GesundheitSchreiber @Inject constructor(
    private val einstellung: GesundheitEinstellung,
    private val zugang: GesundheitZugang,
    private val offen: OffeneTage,
    private val abbildung: GesundheitAbbildung,
    private val uhr: Clock,
) {
    suspend fun ausfuehren(): Lauf {
        if (!einstellung.an.value || !zugang.verfuegbar()) return Lauf.Gesperrt
        return try {
            val erlaubt = zugang.erlaubt()
            einstellung.erlaubnisGesehen(erlaubt)
            if (!erlaubt) return Lauf.Gesperrt
            var geschrieben = 0
            var tage = offen.alle()
            var durchlauf = 0
            // Ein Tag, der sich beim Schreiben ändert, bleibt offen: noch ein Durchlauf, aber nicht endlos
            while (tage.isNotEmpty() && durchlauf < DURCHLAEUFE) {
                for (tag in tage) tagSchreiben(tag)
                geschrieben += tage.size
                durchlauf++
                tage = offen.alle()
            }
            if (geschrieben > 0) einstellung.geschrieben(uhr.millis())
            Lauf.Fertig(geschrieben, nochOffen = tage.isNotEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            // Während des Laufs entzogen: wie ohne Erlaubnis
            einstellung.erlaubnisGesehen(false)
            Lauf.Gesperrt
        } catch (e: Exception) {
            einstellung.fehlgeschlagen(fehlerText(e))
            Lauf.Fehler
        }
    }

    private suspend fun tagSchreiben(tag: LocalDate) {
        val eintraege = offen.eintraege(tag)
        val datensaetze = abbildung.datensaetze(tag, eintraege)
        zugang.tagLoeschen(tag)
        zugang.schreiben(datensaetze)
        offen.erledigen(tag, eintraege)
    }

    private companion object {
        const val DURCHLAEUFE = 3
    }
}

/** Fehler eines Laufs als Satz für die Statuszeile; nie der Text der Ausnahme. */
internal fun fehlerText(e: Exception): String = when (e) {
    is RemoteException, is IOException -> "Health Connect war nicht erreichbar"
    is IllegalArgumentException -> "Health Connect hat Werte abgelehnt"
    else -> "Schreiben fehlgeschlagen"
}
