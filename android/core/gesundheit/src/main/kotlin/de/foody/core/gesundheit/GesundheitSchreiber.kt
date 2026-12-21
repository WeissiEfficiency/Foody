package de.foody.core.gesundheit

import android.os.RemoteException
import de.foody.core.data.gesundheit.OffeneTage
import de.foody.domain.Gesundheitsdaten
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Ergebnis eines Laufs der Aufgabe. */
sealed interface Lauf {
    /** Ausgeschaltet, Health Connect nicht verfügbar oder ohne Erlaubnis: nichts geschrieben, die Tage bleiben offen. */
    data object Gesperrt : Lauf

    /**
     * Alle offenen Tage geschrieben ([tage], verworfene alte zählen nicht); [nochOffen]: Während des Laufs kam immer
     * wieder etwas dazu.
     */
    data class Fertig(val tage: Int, val nochOffen: Boolean) : Lauf

    /** Health Connect hat einen Aufruf abgelehnt oder nicht beantwortet; die Tage bleiben offen. */
    data object Fehler : Lauf
}

/**
 * Ein Lauf der Aufgabe (ADR 0028, Punkt 4): Erst prüfen, ob eingeschaltet, Health Connect verfügbar und die Erlaubnis
 * da ist; fehlt etwas, schreibt er nichts. Offene Tage vor [Gesundheitsdaten.rueckwirkendAb] verwirft er ohne
 * Schreiben. Die übrigen ersetzt er in Runden: erst die Einträge aller Tage lesen, dann **alle** Tage in Ortszeit
 * löschen, dann alle Einträge schreiben, dann jeden Tag erledigen, aber nur, wenn sich seine Einträge dabei nicht
 * geändert haben. Bricht der Lauf ab, bleiben die Tage offen und kommen beim nächsten wieder dran.
 *
 * Warum erst alle löschen: Ein Eintrag, der von Tag A auf einen früheren Tag B wechselt, behält seine Tagebuch-ID als
 * `clientRecordId`. Health Connect behandelt ein Insert mit einer schon vorhandenen `clientRecordId` als Upsert und
 * ersetzt den Datensatz nur, wenn die neue `clientRecordVersion` (bei Foody `updatedAt`) größer ist als die
 * gespeicherte; sonst verwirft es das Insert still (Leitfaden „Write data“: „If the version from the inserted data is
 * higher …, the upsert happens. Otherwise, the process ignores the change“). Hätte der Eintrag an B keine größere
 * Version (etwa die Uhr des anderen Geräts geht nach), bliebe er an A stehen, und das Löschen von A nähme ihn mit.
 * Werden alle offenen Tage vor dem ersten Insert gelöscht, steht kein Datensatz dieser Tage mehr in Health Connect:
 * Jedes Insert ist dann ein echtes Insert, und die Version spielt keine Rolle, auch eine gleiche oder kleinere wird
 * angenommen. Nur ein Datensatz an einem Tag, der nicht in der Runde ist (älter als 30 Tage und verworfen), bleibt als
 * Upsert-Ziel; mit größerer Version (das Ändern setzt `updatedAt` neu) zieht er an den neuen Tag um.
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
            var tage = offeneTage()
            var durchlauf = 0
            // Ein Tag, der sich beim Schreiben ändert, bleibt offen: noch ein Durchlauf, aber nicht endlos
            while (tage.isNotEmpty() && durchlauf < DURCHLAEUFE) {
                runde(tage)
                geschrieben += tage.size
                durchlauf++
                tage = offeneTage()
            }
            // Auch ohne geschriebene Tage ist ein früherer Fehler vorbei
            if (geschrieben > 0) einstellung.geschrieben(uhr.millis()) else einstellung.fehlerVorbei()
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

    /** Die offenen Tage ab [Gesundheitsdaten.rueckwirkendAb]; ältere sind damit verworfen. */
    private suspend fun offeneTage(): List<LocalDate> {
        offen.vorVerwerfen(Gesundheitsdaten.rueckwirkendAb(LocalDate.now(uhr)))
        return offen.alle()
    }

    /** Eine Runde über [tage]: lesen, alle löschen, alle schreiben, je Tag erledigen. */
    private suspend fun runde(tage: List<LocalDate>) {
        val eintraege = tage.associateWith { offen.eintraege(it) }
        val datensaetze = eintraege.flatMap { (tag, e) -> abbildung.datensaetze(tag, e) }
        for (tag in tage) zugang.tagLoeschen(tag)
        zugang.schreiben(datensaetze)
        for ((tag, e) in eintraege) offen.erledigen(tag, e)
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
