package de.foody.core.gesundheit

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schalter „Ernährung nach Health Connect schreiben“ und was die Aufgabe zuletzt erlebt hat, nur für dieses Gerät
 * (eigene Prefs `gesundheit`): nicht synchronisiert und nicht in der Sicherung, damit nur ein Gerät schreibt (ADR 0028,
 * Punkt 6). Standard aus. [erlaubt] wird nicht gespeichert: Health Connect selbst weiß, ob die Erlaubnis noch gilt.
 */
@Singleton
class GesundheitEinstellung internal constructor(private val prefs: SharedPreferences) {
    @Inject constructor(@ApplicationContext context: Context) : this(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

    private val _an = MutableStateFlow(prefs.getBoolean(AN, false))
    val an: StateFlow<Boolean> = _an.asStateFlow()

    private val _zuletztGeschrieben = MutableStateFlow(prefs.getLong(ZULETZT, 0L).takeIf { it > 0 })

    /** Wann die Aufgabe zuletzt Tage geschrieben hat (Epoch-ms); `null` = noch nie. */
    val zuletztGeschrieben: StateFlow<Long?> = _zuletztGeschrieben.asStateFlow()

    private val _fehler = MutableStateFlow(prefs.getString(FEHLER, null))

    /** Fehler des letzten Laufs als Satz für die Statuszeile; `null` = keiner. */
    val fehler: StateFlow<String?> = _fehler.asStateFlow()

    private val _erlaubt = MutableStateFlow<Boolean?>(null)

    /** Zuletzt gesehene Erlaubnis; `null` = in diesem Prozess noch nicht geprüft. */
    val erlaubt: StateFlow<Boolean?> = _erlaubt.asStateFlow()

    /** Schalter ein oder aus; ein Fehler von früher gilt dann nicht mehr. */
    fun setzen(an: Boolean) {
        prefs.edit {
            putBoolean(AN, an)
            remove(FEHLER)
        }
        _an.value = an
        _fehler.value = null
    }

    /** Ein Lauf hat geschrieben: Zeitpunkt merken, ein früherer Fehler ist vorbei. */
    fun geschrieben(um: Long) {
        prefs.edit {
            putLong(ZULETZT, um)
            remove(FEHLER)
        }
        _zuletztGeschrieben.value = um
        _fehler.value = null
    }

    /** Ein Lauf ist ohne geschriebene Tage fertig geworden: Ein früherer Fehler ist vorbei. */
    fun fehlerVorbei() {
        prefs.edit { remove(FEHLER) }
        _fehler.value = null
    }

    /** Ein Lauf ist gescheitert; die Tage bleiben offen. */
    fun fehlgeschlagen(text: String) {
        prefs.edit { putString(FEHLER, text) }
        _fehler.value = text
    }

    fun erlaubnisGesehen(erlaubt: Boolean) {
        _erlaubt.value = erlaubt
    }

    internal companion object {
        const val PREFS = "gesundheit"
        const val AN = "ernaehrungSchreiben"
        const val ZULETZT = "zuletztGeschrieben"
        const val FEHLER = "fehler"
    }
}
