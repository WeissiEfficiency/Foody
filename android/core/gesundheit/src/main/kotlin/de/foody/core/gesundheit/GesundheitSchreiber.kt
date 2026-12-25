package de.foody.core.gesundheit

import android.os.RemoteException
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.gesundheit.OffeneTage
import de.foody.domain.Gesundheitsdaten
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/** Ergebnis eines Laufs der Aufgabe. */
sealed interface Lauf {
    /** Ausgeschaltet, Health Connect nicht verfügbar oder ohne Erlaubnis: nichts geschrieben, die Tage bleiben offen. */
    data object Gesperrt : Lauf

    /**
     * Alle offenen Tage geschrieben ([tage], verworfene alte zählen nicht); [nochOffen]: Während des Laufs kam immer
     * wieder etwas dazu. [wartetBis]: Dann ist der nächste Lauf nötig, die Tage bleiben bis dahin offen. Entweder
     * bekommt ein Eintrag seine feste Uhrzeit (heute steht er vorerst mit der aktuellen da, für später noch gar nicht),
     * oder eine Änderung ist noch keine Minute alt.
     */
    data class Fertig(val tage: Int, val nochOffen: Boolean, val wartetBis: Instant? = null) : Lauf

    /** Health Connect hat einen Aufruf abgelehnt oder nicht beantwortet; die Tage bleiben offen. */
    data object Fehler : Lauf
}

/**
 * Ein Lauf der Aufgabe (ADR 0028, Punkt 4): Erst prüfen, ob eingeschaltet, Health Connect verfügbar und die Erlaubnis
 * da ist; fehlt etwas, schreibt er nichts. Offene Tage vor [Gesundheitsdaten.rueckwirkendAb] verwirft er ohne
 * Schreiben. Ist die letzte Änderung an den übrigen noch keine Minute alt ([Gesundheitsdaten.ruhigAb]), schreibt er noch
 * nichts, auch keinen anderen Tag (siehe unten); so geht ein Eintrag, den man gleich wieder löscht, nie hinaus. Sonst
 * ersetzt er sie in Runden: erst die Einträge aller Tage lesen, dann **alle** Tage in Ortszeit löschen, dann alle
 * Einträge schreiben, dann jeden Tag erledigen, aber nur, wenn sich seine Einträge dabei nicht geändert haben. Bricht der
 * Lauf ab, bleiben die Tage offen und kommen beim nächsten wieder dran.
 *
 * Was heute vor seiner festen Uhrzeit eingetragen ist, steht vorerst mit der aktuellen Zeit da
 * ([Gesundheitsdaten.zeitraeume]). Sein Tag bleibt offen, und der Lauf nach dieser Uhrzeit ersetzt ihn wie jeden anderen.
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
            var durchlauf = 0
            val wartend = mutableMapOf<LocalDate, Wartend>()
            var tage = offeneTage(wartend)
            // Ein Tag, der sich beim Schreiben ändert, bleibt offen: noch ein Durchlauf, aber nicht endlos
            while (tage.isNotEmpty() && durchlauf < DURCHLAEUFE) {
                ruhigAb(tage)?.let { bis ->
                    if (geschrieben > 0) einstellung.geschrieben(uhr.millis())
                    return Lauf.Fertig(geschrieben, nochOffen = false, wartetBis = bis)
                }
                runde(tage, wartend)
                geschrieben += tage.size
                durchlauf++
                tage = offeneTage(wartend)
            }
            // Auch ohne geschriebene Tage ist ein früherer Fehler vorbei
            if (geschrieben > 0) einstellung.geschrieben(uhr.millis()) else einstellung.fehlerVorbei()
            Lauf.Fertig(geschrieben, nochOffen = tage.isNotEmpty(), wartetBis = wartend.values.minOfOrNull { it.bis })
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

    /** Wann seit der letzten Änderung an [tage] eine Minute vergangen ist; `null` = schon jetzt. */
    private suspend fun ruhigAb(tage: List<LocalDate>): Instant? =
        Gesundheitsdaten.ruhigAb(tage.flatMap { offen.eintraege(it) }.map { it.updatedAt }, uhr.instant())

    /** Ein in diesem Lauf geschriebener Tag, der bis [bis] offen bleibt: Dann bekommt ein Eintrag seine feste Uhrzeit. */
    private class Wartend(val eintraege: List<TagebuchEintragEntity>, val bis: Instant)

    /**
     * Die offenen Tage ab [Gesundheitsdaten.rueckwirkendAb]; ältere sind damit verworfen. Ohne die Tage, die in diesem
     * Lauf schon dran waren, nur noch warten und sich seitdem nicht geändert haben.
     */
    private suspend fun offeneTage(wartend: Map<LocalDate, Wartend>): List<LocalDate> {
        offen.vorVerwerfen(Gesundheitsdaten.rueckwirkendAb(LocalDate.now(uhr)))
        return offen.alle().filter { tag -> wartend[tag]?.let { it.eintraege != offen.eintraege(tag) } ?: true }
    }

    /**
     * Eine Runde über [tage]: lesen, alle löschen, alle schreiben, je Tag erledigen. Ein Tag mit Einträgen, deren Uhrzeit
     * noch bevorsteht, bleibt offen und kommt nach [wartend].
     */
    private suspend fun runde(tage: List<LocalDate>, wartend: MutableMap<LocalDate, Wartend>) {
        val jetzt = uhr.instant()
        val eintraege = tage.associateWith { offen.eintraege(it) }
        val daten = eintraege.mapValues { (tag, e) -> abbildung.tagesdaten(tag, e, jetzt) }
        for (tag in tage) zugang.tagLoeschen(tag)
        zugang.schreiben(daten.values.flatMap { it.datensaetze })
        for ((tag, e) in eintraege) {
            val bis = daten.getValue(tag).wartetBis
            if (bis == null) {
                wartend.remove(tag)
                offen.erledigen(tag, e)
            } else {
                wartend[tag] = Wartend(e, bis)
            }
        }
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
