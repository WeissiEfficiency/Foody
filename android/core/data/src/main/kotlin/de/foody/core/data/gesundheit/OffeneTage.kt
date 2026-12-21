package de.foody.core.data.gesundheit

import androidx.room.withTransaction
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.TagebuchEintragEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

/**
 * Tage, deren Ernährung noch nach Health Connect muss (`hc_offen`, ADR 0028). Vorgemerkt werden sie von Triggern bei
 * jeder Änderung im Tagebuch, beim Einschalten rückwirkend ([rueckwirkendVormerken]); die Aufgabe in
 * `:core:gesundheit` liest einen Tag ([eintraege]), schreibt ihn und erledigt ihn ([erledigen]).
 */
class OffeneTage @Inject constructor(private val db: FoodyDatenbank) {
    private val dao = db.hcOffenDao()

    /** Alle offenen Tage, älteste zuerst. */
    suspend fun alle(): List<LocalDate> = dao.alle()

    /**
     * Ein Wert bei jedem Schreiben in `tagebuch_eintrag` (und einer sofort): Jedes merkt über die Trigger seinen Tag vor
     * oder ändert einen schon offenen. Beobachtet wird das Tagebuch statt `hc_offen`, weil das Erledigen eines Tages
     * `hc_offen` selbst ändert und sonst nach jedem Lauf einen leeren nächsten anstieße.
     */
    fun aenderungen(): Flow<Unit> = db.invalidationTracker.createFlow("tagebuch_eintrag").map { }

    /** Einträge des Tages in der Reihenfolge der Tagesanzeige. */
    suspend fun eintraege(datum: LocalDate): List<TagebuchEintragEntity> = db.tagebuchDao().amTagEinmal(datum)

    /**
     * Beim Einschalten: Merkt alle Tage ab [ab] vor, an denen es Einträge gibt, und vergisst ältere offene Tage. Die
     * Trigger merken auch bei ausgeschaltetem Schalter vor; ohne das schriebe das Einschalten auch alte Tage, die nur
     * damals geändert wurden.
     */
    suspend fun rueckwirkendVormerken(ab: LocalDate) = db.withTransaction {
        dao.vorVergessen(ab)
        dao.rueckwirkendVormerken(ab)
    }

    /**
     * Verwirft die offenen Tage vor [ab], ohne sie zu schreiben (ADR 0028, Punkt 4): Wiederherstellen, erster Sync,
     * Nachtragen oder „Alle Daten löschen“ schreiben so nicht Hunderte alte Tage. Was dort schon in Health Connect steht,
     * bleibt.
     */
    suspend fun vorVerwerfen(ab: LocalDate) = dao.vorVergessen(ab)

    /**
     * Erledigt [datum], wenn der Tag noch genau die [geschrieben]en Einträge hat; sonst bleibt er offen und kommt beim
     * nächsten Lauf wieder dran. Prüfen und Erledigen in einer Transaktion: Eine Änderung während des Schreibens geht so
     * nicht verloren (ihr Trigger fände den Tag noch vorgemerkt und merkte nichts neu vor). `true` = erledigt.
     */
    suspend fun erledigen(datum: LocalDate, geschrieben: List<TagebuchEintragEntity>): Boolean = db.withTransaction {
        if (eintraege(datum) != geschrieben) return@withTransaction false
        dao.erledigen(datum)
        true
    }
}
