package de.foody.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.sanitas.SanitasZiele
import de.foody.domain.Tagesziele
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

/** Kleinstes und größtes Tagesziel in kcal. */
const val TAGESZIEL_MIN = 500
const val TAGESZIEL_MAX = 10_000

/**
 * Das eigene Tagesziel in kcal aus den Prefs `foody` (`dailyKcalGoal`, wie v1; 0 oder fehlend = kein Ziel) und mit [ziele]
 * das Ziel, das an einem Tag gilt: das aus Sanitas, wenn eingeschaltet, sonst das eigene (Regel 61).
 */
class TageszielSpeicher @Inject constructor(
    @ApplicationContext kontext: Context,
    private val sanitas: SanitasZiele = SanitasZiele(kontext),
) {
    private val prefs = kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE)

    /** Welches Ziel an welchem Tag gilt. */
    fun ziele(): Flow<Tagesziele> =
        combine(tagesziel(), sanitas.stand) { eigenes, s -> Tagesziele(eigenes, s.ziele) }.distinctUntilChanged()

    /** Das gespeicherte eigene Ziel sofort, etwa als Startwert vor dem ersten Wert von [tagesziel]. */
    fun aktuell(): Int? = prefs.getInt(Einstellungsschluessel.TAGESZIEL, 0).takeIf { it > 0 }

    /** Das eigene Ziel, auch wenn gerade das aus Sanitas gilt; zum Anzeigen am Tag ist [ziele] da. */
    fun tagesziel(): Flow<Int?> = callbackFlow {
        fun senden() = trySend(aktuell())
        val hoerer = SharedPreferences.OnSharedPreferenceChangeListener { _, schluessel ->
            if (schluessel == Einstellungsschluessel.TAGESZIEL) senden()
        }
        prefs.registerOnSharedPreferenceChangeListener(hoerer)
        senden()
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(hoerer) }
    }.distinctUntilChanged()

    /** `null` entfernt das eigene Ziel; [TAGESZIEL_MIN]–[TAGESZIEL_MAX] wird gespeichert, alles andere abgelehnt. */
    fun setzen(kcal: Int?) {
        if (kcal == null) {
            prefs.edit { remove(Einstellungsschluessel.TAGESZIEL) }
            return
        }
        require(kcal in TAGESZIEL_MIN..TAGESZIEL_MAX) { "Tagesziel muss $TAGESZIEL_MIN–$TAGESZIEL_MAX kcal sein" }
        prefs.edit { putInt(Einstellungsschluessel.TAGESZIEL, kcal) }
    }
}
