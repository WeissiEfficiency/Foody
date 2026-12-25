package de.foody.core.data.sanitas

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.TAGESZIEL_MAX
import de.foody.core.data.TAGESZIEL_MIN
import de.foody.domain.Tagesziele
import de.foody.domain.Wochenziel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ob das Tagesziel aus Sanitas kommt ([an]), was das letzte Lesen seit dem Start der App ergab ([lage], `null` = noch
 * nicht gelesen) und die zuletzt gelesenen Ziele ([gemerkt]).
 */
data class SanitasStand(val an: Boolean, val lage: SanitasLage? = null, val gemerkt: List<Wochenziel> = emptyList()) {
    /** Die Ziele, die gelten: nur mit eingeschaltetem Schalter. */
    val ziele: List<Wochenziel> get() = if (an) gemerkt else emptyList()
}

/**
 * Schalter „Tagesziel aus Sanitas“ und die zuletzt gelesenen Ziele, beides nur auf diesem Gerät in den Prefs `foody`
 * (ADR 0032); Sicherung und Sync kennen sie nicht. Gelesen wird nur mit eingeschaltetem Schalter: beim Einschalten, wenn
 * die App nach vorn kommt und vor dem Zeichnen der kcal-Widgets.
 *
 * Foody spiegelt, was Sanitas zuletzt gesagt hat: Gelesene Ziele ersetzen die gemerkten. Ist Sanitas weg oder nicht echt,
 * fallen sie weg, und das eigene Ziel gilt. Ließ sich Sanitas nur gerade nicht lesen, bleiben sie.
 */
@Singleton
class SanitasZiele(
    kontext: Context,
    private val quelle: SanitasQuelle,
    private val bereich: CoroutineScope,
) {
    @Inject
    constructor(@ApplicationContext kontext: Context) :
        this(kontext, SanitasLeser(kontext), CoroutineScope(SupervisorJob() + Dispatchers.IO))

    private val prefs = kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE)
    private val einesZurZeit = Mutex()
    private val _stand = MutableStateFlow(
        SanitasStand(
            an = prefs.getBoolean(Einstellungsschluessel.TAGESZIEL_AUS_SANITAS, false),
            gemerkt = zieleAusText(prefs.getString(Einstellungsschluessel.SANITAS_ZIELE, null)),
        ),
    )
    val stand: StateFlow<SanitasStand> = _stand.asStateFlow()

    /** Merkt sich den Schalter; Einschalten liest gleich. */
    fun setzen(an: Boolean) {
        prefs.edit { putBoolean(Einstellungsschluessel.TAGESZIEL_AUS_SANITAS, an) }
        _stand.update { it.copy(an = an, lage = null) }
        if (an) anstossen()
    }

    /** Liest im Hintergrund neu, wenn eingeschaltet; der [Job] endet damit. */
    fun anstossen(): Job = bereich.launch { auffrischen() }

    private suspend fun auffrischen() = einesZurZeit.withLock {
        if (!_stand.value.an) return@withLock
        val antwort = quelle.lesen()
        // Währenddessen ausgeschaltet: Das Ergebnis kommt zu spät
        if (!_stand.value.an) return@withLock
        val gemerkt = when (antwort.lage) {
            SanitasLage.GELESEN -> antwort.ziele
            SanitasLage.NICHT_INSTALLIERT, SanitasLage.FREMD -> emptyList()
            SanitasLage.VERALTET, SanitasLage.NICHT_LESBAR -> _stand.value.gemerkt
        }
        if (gemerkt != _stand.value.gemerkt) prefs.edit { putString(Einstellungsschluessel.SANITAS_ZIELE, zieleAlsText(gemerkt)) }
        _stand.update { it.copy(lage = antwort.lage, gemerkt = gemerkt) }
    }
}

/** Ziele für die Prefs: `2026-12-21=2100,2026-12-28=2200`. */
internal fun zieleAlsText(ziele: List<Wochenziel>): String = ziele.joinToString(",") { "${it.ab}=${it.kcal}" }

/** Liest [zieleAlsText] zurück, mit derselben Prüfung wie beim Lesen aus Sanitas. */
internal fun zieleAusText(text: String?): List<Wochenziel> = Tagesziele.geordnet(
    text.orEmpty().split(',').mapNotNull {
        Tagesziele.zeile(it.substringBefore('='), it.substringAfter('=', "").toLongOrNull(), TAGESZIEL_MIN..TAGESZIEL_MAX)
    },
)
