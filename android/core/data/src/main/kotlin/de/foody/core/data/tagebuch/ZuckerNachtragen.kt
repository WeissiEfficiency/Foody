package de.foody.core.data.tagebuch

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.alsIngredient
import de.foody.core.data.alsRecipe
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.Ingredient
import de.foody.domain.Naehrwerte
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import javax.inject.Inject

/**
 * Rechnet den Zucker alter Tagebucheinträge einmal je Gerät nach (Zucker im Tagebuch gibt es seit Datenbank 11).
 *
 * - Betroffen sind Rezept- und Zutateinträge ohne Zucker. Gerechnet wird aus dem heutigen Rezept bzw. der heutigen
 *   Zutat für die gespeicherten Portionen bzw. die Menge; beide Geräte rechnen aus denselben Daten dasselbe.
 * - Gesetzt werden nur `zucker`, `zuckerVollstaendig` und `updatedAt` (damit der Wert synchronisiert); alle anderen
 *   Werte bleiben, wie sie beim Eintragen festgehalten wurden (ADR 0007).
 * - Freie Einträge und solche ohne Rezept, Zutat oder deren Zucker bleiben unbekannt.
 * - Danach merkt es sich [Einstellungsschluessel.ZUCKER_NACHGETRAGEN]; spätere Starts lesen nichts und erzeugen
 *   keinen Sync-Verkehr.
 */
class ZuckerNachtragen(
    private val db: FoodyDatenbank,
    private val prefs: SharedPreferences,
    private val uhr: () -> Long,
) {
    @Inject constructor(db: FoodyDatenbank, @ApplicationContext kontext: Context) :
        this(db, kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE), System::currentTimeMillis)

    /** Anzahl der Einträge, die Zucker bekommen haben. */
    suspend fun nachtragen(): Int {
        if (prefs.getBoolean(Einstellungsschluessel.ZUCKER_NACHGETRAGEN, false)) return 0
        // In einer Transaktion: Der Sync läuft beim Start gleichzeitig und darf keine Zeile dazwischen ändern.
        val anzahl = db.withTransaction {
            val offen = db.tagebuchDao().alle().filter { it.zucker == null && it.art != TagebuchArt.FREI }
            if (offen.isEmpty()) return@withTransaction 0
            val katalog = db.zutatDao().alle().associate { it.id to it.alsIngredient() }
            val jetzt = uhr()
            offen.count { e ->
                val w = heutigeWerte(db, e, katalog)
                val zucker = w?.zucker ?: return@count false
                db.tagebuchDao().upsert(
                    e.copy(zucker = zucker, zuckerVollstaendig = w.zuckerVollstaendig, updatedAt = maxOf(jetzt, e.updatedAt + 1)),
                )
                true
            }
        }
        prefs.edit { putBoolean(Einstellungsschluessel.ZUCKER_NACHGETRAGEN, true) }
        return anzahl
    }
}

/**
 * Werte des Eintrags [e] aus dem heutigen Rezept (für seine Portionen) bzw. der heutigen Zutat (für seine Menge);
 * `null` bei freien Einträgen und wenn Rezept, Zutat oder Menge fehlen. Für die einmaligen Nachträge.
 */
internal suspend fun heutigeWerte(db: FoodyDatenbank, e: TagebuchEintragEntity, katalog: Map<String, Ingredient>): Naehrwerte? = when (e.art) {
    TagebuchArt.REZEPT -> {
        val rezept = e.rezeptId?.let { db.rezeptDao().nachId(it) }
        val portionen = e.portionen
        if (rezept == null || portionen == null) {
            null
        } else {
            Tagebuch.naehrwerteRezept(rezept.alsRecipe(db.rezeptZutatDao().nachRezept(rezept.id)), katalog, portionen)
        }
    }
    TagebuchArt.ZUTAT -> {
        val zutat = e.zutatId?.let(katalog::get)
        if (zutat == null || e.menge == null || e.einheit == null) null else Tagebuch.naehrwerteZutat(zutat, e.menge, e.einheit)
    }
    TagebuchArt.FREI -> null
}
