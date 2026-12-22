package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.profil.ProfilRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.designsystem.SolangeAppOffen
import de.foody.domain.EintragAmTag
import de.foody.domain.Wochenueberblick
import de.foody.domain.montagVon
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Die gezeigte Woche mit dem kcal-Tagesziel ([ziel], `null` ohne); [heute] ist der heutige Tag. */
data class WochenueberblickZustand(val ueberblick: Wochenueberblick, val ziel: Int?, val heute: LocalDate) {
    /** Gibt es eine spätere Woche zu sehen? Nie eine in der Zukunft. */
    val weiter: Boolean get() = ueberblick.montag < montagVon(heute)
}

/**
 * Wochenüberblick (Regel 55): Die gewählte Woche liegt im [SavedStateHandle] und übersteht Drehen und Prozessende;
 * Einträge, Tagesziel und Profil wirken sofort.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WochenueberblickViewModel @Inject constructor(
    private val gespeichert: SavedStateHandle,
    tagebuch: TagebuchRepository,
    ziel: TageszielSpeicher,
    profil: ProfilRepository,
    /** Uhr für „heute“ (aus `DatenModul.uhr`; Tests geben den Tag vor). */
    private val uhr: Clock,
) : ViewModel() {
    private val montag = gespeichert.getStateFlow<Long?>(MONTAG, null)

    val zustand: StateFlow<WochenueberblickZustand?> = montag.filterNotNull().flatMapLatest { tag ->
        val mo = LocalDate.ofEpochDay(tag)
        combine(tagebuch.zwischen(mo, mo.plusDays(6)), ziel.tagesziel(), profil.profil()) { eintraege, kcalZiel, p ->
            val heute = LocalDate.now(uhr)
            val ueberblick = Wochenueberblick.berechnen(eintraege.map { EintragAmTag(it.datum, it.werte()) }, mo, heute, p)
            WochenueberblickZustand(ueberblick, kcalZiel, heute)
        }
    }.stateIn(viewModelScope, SolangeAppOffen, null)

    /** Beim ersten Öffnen die Woche von [tag], höchstens die laufende; danach bleibt die geblätterte. */
    fun oeffnen(tag: LocalDate) {
        if (montag.value == null) zeigen(montagVon(tag))
    }

    /** Blättert um [wochen]; nie in die Zukunft. */
    fun blaettern(wochen: Long) {
        montag.value?.let { zeigen(LocalDate.ofEpochDay(it).plusWeeks(wochen)) }
    }

    private fun zeigen(neu: LocalDate) {
        gespeichert[MONTAG] = minOf(neu, montagVon(LocalDate.now(uhr))).toEpochDay()
    }

    private companion object {
        /** Eigener Name, damit er nicht mit dem Argument `montag` der Route zusammenfällt (dasselbe [SavedStateHandle]). */
        const val MONTAG = "wochenueberblick.montag"
    }
}
