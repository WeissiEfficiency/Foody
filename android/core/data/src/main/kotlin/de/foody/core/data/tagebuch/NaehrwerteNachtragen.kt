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
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import javax.inject.Inject

/**
 * Trägt Ballaststoffe, Salz und die übrigen Nährstoffe von Tagebucheinträgen einmal je Gerät nach (ADR 0026, Punkte 6
 * und 8; Regel 43), nach dem Muster von [ZuckerNachtragen].
 *
 * - Betroffen sind Rezept- und Zutateinträge von vor Datenbank 12 (ohne Herkunft) und solche mit Herkunft Startdaten,
 *   BLS oder Rezept: Bis Startdaten 12 kannten Startzutaten und früher übernommene BLS-Zutaten keine Mikros. Gerechnet wird aus dem heutigen Rezept bzw.
 *   der heutigen Zutat; beide Geräte rechnen aus denselben Daten dasselbe.
 * - Ergänzt werden nur übrige Werte, die fehlen oder nur teilweise bekannt waren ([Tagebuch.weitereErgaenzt]), dazu
 *   `updatedAt` (damit es synchronisiert); Energie, Makros, Zucker und die Herkunft bleiben (ADR 0007).
 * - Danach merkt es sich [Einstellungsschluessel.MIKROS_NACHGETRAGEN]; spätere Starts lesen nichts. Der Merker ist neu
 *   seit Startdaten 12: Geräte, die den ersten Nachtrag (bis Startdaten 11) schon hatten, laufen so noch einmal.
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
        if (prefs.getBoolean(Einstellungsschluessel.MIKROS_NACHGETRAGEN, false)) return 0
        // In einer Transaktion: Der Sync läuft beim Start gleichzeitig und darf keine Zeile dazwischen ändern.
        val anzahl = db.withTransaction {
            val offen = db.tagebuchDao().alle().filter { it.art != TagebuchArt.FREI && it.herkunft in BETROFFEN }
            if (offen.isEmpty()) return@withTransaction 0
            val katalog = db.zutatDao().alle().associate { it.id to it.alsIngredient() }
            val jetzt = uhr()
            offen.count { e ->
                val heute = heutigeWerte(db, e, katalog) ?: return@count false
                val neu = Tagebuch.weitereErgaenzt(e.weitereWerte(), lueckenAus(e.unvollstaendig), heute) ?: return@count false
                db.tagebuchDao().upsert(
                    e.copy(
                        ballaststoffe = neu.weitere[Nutrient.FIBER_G], salz = neu.weitere[Nutrient.SALT_G],
                        zusatz = ZusatzNaehrwerte.aus(neu.weitere), unvollstaendig = lueckenText(neu.luecken),
                        updatedAt = maxOf(jetzt, e.updatedAt + 1),
                    ),
                )
                true
            }
        }
        prefs.edit { putBoolean(Einstellungsschluessel.MIKROS_NACHGETRAGEN, true) }
        return anzahl
    }

    private companion object {
        /**
         * Herkünfte, deren Werte aus Start- oder BLS-Zutaten ohne Mikros stammen können (vor Startdaten 12 übernommene
         * BLS-Zutaten hatten keine); `null` = vor Datenbank 12.
         */
        val BETROFFEN = setOf(null, NaehrwertHerkunft.STARTDATEN, NaehrwertHerkunft.BLS, NaehrwertHerkunft.REZEPT)
    }
}
