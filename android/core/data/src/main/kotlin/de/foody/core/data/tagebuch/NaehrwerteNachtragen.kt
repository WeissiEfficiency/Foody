package de.foody.core.data.tagebuch

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.alsIngredient
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.domain.Nutrient
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import javax.inject.Inject

/**
 * Trägt Ballaststoffe, Salz und die übrigen Nährstoffe alter Tagebucheinträge einmal je Gerät nach (ADR 0026, Punkt 6;
 * Regel 43), nach dem Muster von [ZuckerNachtragen].
 *
 * - Betroffen sind Rezept- und Zutateinträge von vor Datenbank 12: ohne Herkunft und ohne übrige Werte. Gerechnet wird
 *   aus dem heutigen Rezept bzw. der heutigen Zutat; beide Geräte rechnen aus denselben Daten dasselbe.
 * - Gesetzt werden nur die übrigen Werte, ihre Lücken und `updatedAt` (damit es synchronisiert); Energie, Makros und
 *   Zucker bleiben, wie sie festgehalten wurden (ADR 0007), die Herkunft bleibt leer („vor V4“).
 * - Danach merkt es sich [Einstellungsschluessel.NAEHRWERTE_NACHGETRAGEN]; spätere Starts lesen nichts.
 */
class NaehrwerteNachtragen(
    private val db: FoodyDatenbank,
    private val prefs: SharedPreferences,
    private val uhr: () -> Long,
) {
    @Inject constructor(db: FoodyDatenbank, @ApplicationContext kontext: Context) :
        this(db, kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE), System::currentTimeMillis)

    /** Anzahl der Einträge, die Werte bekommen haben. */
    suspend fun nachtragen(): Int {
        if (prefs.getBoolean(Einstellungsschluessel.NAEHRWERTE_NACHGETRAGEN, false)) return 0
        // In einer Transaktion: Der Sync läuft beim Start gleichzeitig und darf keine Zeile dazwischen ändern.
        val anzahl = db.withTransaction {
            val offen = db.tagebuchDao().alle().filter { it.art != TagebuchArt.FREI && it.herkunft == null && it.weitereWerte().isEmpty() }
            if (offen.isEmpty()) return@withTransaction 0
            val katalog = db.zutatDao().alle().associate { it.id to it.alsIngredient() }
            val jetzt = uhr()
            offen.count { e ->
                val w = heutigeWerte(db, e, katalog)?.takeIf { it.weitere.isNotEmpty() } ?: return@count false
                // Lücken nur der nachgetragenen Werte: die von Energie und Makros gehören zu den festgehaltenen Werten
                val luecken = lueckenAus(e.unvollstaendig) + w.luecken.filter { it in Tagebuch.WEITERE }
                db.tagebuchDao().upsert(
                    e.copy(
                        ballaststoffe = w.weitere[Nutrient.FIBER_G], salz = w.weitere[Nutrient.SALT_G],
                        zusatz = ZusatzNaehrwerte.aus(w.weitere), unvollstaendig = lueckenText(luecken),
                        updatedAt = maxOf(jetzt, e.updatedAt + 1),
                    ),
                )
                true
            }
        }
        prefs.edit { putBoolean(Einstellungsschluessel.NAEHRWERTE_NACHGETRAGEN, true) }
        return anzahl
    }
}
