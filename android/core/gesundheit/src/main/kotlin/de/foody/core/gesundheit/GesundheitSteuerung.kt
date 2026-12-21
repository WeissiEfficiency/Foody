package de.foody.core.gesundheit

import de.foody.core.data.gesundheit.OffeneTage
import de.foody.domain.Gesundheitsdaten
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Was die Einstellungen von Health Connect zeigen, in dieser Rangfolge. */
sealed interface GesundheitStatus {
    /** Health Connect ist auf dem Gerät nicht nutzbar; [an]: Der Schalter ist trotzdem an und muss sich ausschalten lassen. */
    data class NichtVerfuegbar(val an: Boolean) : GesundheitStatus

    /** Der Schalter ist aus. */
    data object Aus : GesundheitStatus

    /** Eingeschaltet, aber die Erlaubnis fehlt (abgelehnt oder später entzogen); die Tage bleiben offen. */
    data object ErlaubnisFehlt : GesundheitStatus

    /** Der letzte Lauf ist gescheitert; [text] für die Statuszeile. */
    data class Fehler(val text: String) : GesundheitStatus

    /** Alles bereit; [zuletztGeschrieben] in Epoch-ms, `null` = noch nichts geschrieben. */
    data class Bereit(val zuletztGeschrieben: Long?) : GesundheitStatus
}

/** Ergebnis von „Foody-Daten aus Health Connect löschen“. */
enum class LoeschErgebnis { GELOESCHT, OHNE_ERLAUBNIS, FEHLER }

/** Health Connect für die Einstellungen (`:feature:einstellungen`); im Test ein Ersatz. */
interface GesundheitSteuerung {
    val status: Flow<GesundheitStatus>

    /**
     * Prüft die Erlaubnis neu (die Seite kommt nach vorn); `true` = erteilt, `false` auch, wenn Health Connect nicht
     * antwortet. Ist sie nach „Erlaubnis fehlt“ wieder da, werden die offenen Tage gleich geschrieben.
     */
    suspend fun erlaubnisPruefen(): Boolean

    /** Nach erteilter Erlaubnis: einschalten, die letzten 30 Tage mit Einträgen vormerken und gleich schreiben. */
    suspend fun einschalten()

    /**
     * Hört auf zu schreiben; was in Health Connect steht, bleibt. Ein laufender Auftrag läuft zu Ende (abgebrochen
     * zwischen Löschen und Schreiben fehlten seine Tage in Health Connect), wartende enden beim Start ohne zu schreiben.
     */
    fun ausschalten()

    /** Löscht alle Ernährungsdatensätze von Foody aus Health Connect. */
    suspend fun foodyDatenLoeschen(): LoeschErgebnis
}

/** [GesundheitSteuerung] über Einstellung, Zugang, offene Tage und Planer. */
@Singleton
class GesundheitDienst @Inject constructor(
    private val einstellung: GesundheitEinstellung,
    private val zugang: GesundheitZugang,
    private val offen: OffeneTage,
    private val planer: GesundheitPlaner,
    private val uhr: Clock,
) : GesundheitSteuerung {
    override val status: Flow<GesundheitStatus> =
        combine(einstellung.an, einstellung.erlaubt, einstellung.zuletztGeschrieben, einstellung.fehler) { an, erlaubt, zuletzt, fehler ->
            when {
                !zugang.verfuegbar() -> GesundheitStatus.NichtVerfuegbar(an)
                !an -> GesundheitStatus.Aus
                erlaubt == false -> GesundheitStatus.ErlaubnisFehlt
                fehler != null -> GesundheitStatus.Fehler(fehler)
                else -> GesundheitStatus.Bereit(zuletzt)
            }
        }.distinctUntilChanged()

    override suspend fun erlaubnisPruefen(): Boolean {
        if (!zugang.verfuegbar()) return false
        return try {
            val vorher = einstellung.erlaubt.value
            zugang.erlaubt().also { erlaubt ->
                einstellung.erlaubnisGesehen(erlaubt)
                // Wieder erteilt (etwa in den Einstellungen von Health Connect): die liegen gebliebenen Tage gleich nachholen
                if (erlaubt && vorher == false && einstellung.an.value) planer.anstossen(verzoegerungSekunden = 0)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Health Connect antwortet nicht: nichts Neues gesehen, der zuletzt gesehene Stand bleibt
            false
        }
    }

    override suspend fun einschalten() {
        einstellung.erlaubnisGesehen(true)
        einstellung.setzen(true)
        offen.rueckwirkendVormerken(Gesundheitsdaten.rueckwirkendAb(LocalDate.now(uhr)))
        planer.anstossen(verzoegerungSekunden = 0)
    }

    override fun ausschalten() {
        einstellung.setzen(false)
    }

    override suspend fun foodyDatenLoeschen(): LoeschErgebnis = try {
        zugang.allesLoeschen()
        LoeschErgebnis.GELOESCHT
    } catch (e: CancellationException) {
        throw e
    } catch (_: SecurityException) {
        LoeschErgebnis.OHNE_ERLAUBNIS
    } catch (_: Exception) {
        LoeschErgebnis.FEHLER
    }
}
