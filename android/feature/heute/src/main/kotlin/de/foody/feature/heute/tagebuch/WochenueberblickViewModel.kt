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
import de.foody.domain.Tagesziele
import de.foody.domain.Wochenueberblick
import de.foody.domain.montagVon
import de.foody.feature.heute.Zeitgeber
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

/** Die gezeigte Woche mit dem kcal-Ziel jedes Tages ([ziele]); [heute] ist der heutige Tag. */
data class WochenueberblickZustand(val ueberblick: Wochenueberblick, val ziele: Tagesziele, val heute: LocalDate) {
    /** Gibt es eine spätere Woche zu sehen? Nie eine in der Zukunft. */
    val weiter: Boolean get() = ueberblick.montag < montagVon(heute)
}

/**
 * Wochenüberblick (Regel 55): Die gewählte Woche liegt im [SavedStateHandle] und übersteht Drehen und Prozessende;
 * Einträge, Tagesziel und Profil wirken sofort, und um Mitternacht rückt „heute“ weiter. Die gezeigte Woche bleibt dabei
 * stehen: Von Sonntag auf Montag wird sie zur vergangenen, „Nächste Woche“ führt zur neuen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WochenueberblickViewModel @Inject constructor(
    private val gespeichert: SavedStateHandle,
    tagebuch: TagebuchRepository,
    ziel: TageszielSpeicher,
    profil: ProfilRepository,
    zeit: Zeitgeber,
) : ViewModel() {
    private val montag = gespeichert.getStateFlow<Long?>(MONTAG, null)

    private val heute = zeit.jetzt().map { it.toLocalDate() }.distinctUntilChanged()

    val zustand: StateFlow<WochenueberblickZustand?> = combine(montag.filterNotNull(), heute) { gewaehlt, heute ->
        hoechstensLaufende(LocalDate.ofEpochDay(gewaehlt), heute) to heute
    }.flatMapLatest { (mo, heute) ->
        combine(tagebuch.zwischen(mo, mo.plusDays(6)), ziel.ziele(), profil.profil()) { eintraege, ziele, p ->
            val ueberblick = Wochenueberblick.berechnen(eintraege.map { EintragAmTag(it.datum, it.werte()) }, mo, heute, p)
            WochenueberblickZustand(ueberblick, ziele, heute)
        }
    }.stateIn(viewModelScope, SolangeAppOffen, null)

    /** Beim ersten Öffnen die Woche von [tag], gezeigt höchstens die laufende; danach bleibt die geblätterte. */
    fun oeffnen(tag: LocalDate) {
        if (montag.value == null) gespeichert[MONTAG] = montagVon(tag).toEpochDay()
    }

    /** Blättert um [wochen]; nie in die Zukunft. Ohne gezeigte Woche passiert nichts. */
    fun blaettern(wochen: Long) {
        val heute = zustand.value?.heute ?: return
        // Von der gewählten Woche aus, nicht von der gezeigten: Bei zwei schnellen Tipps ist sie noch nicht geladen
        val von = hoechstensLaufende(LocalDate.ofEpochDay(montag.value ?: return), heute)
        gespeichert[MONTAG] = hoechstensLaufende(von.plusWeeks(wochen), heute).toEpochDay()
    }

    private fun hoechstensLaufende(montag: LocalDate, heute: LocalDate): LocalDate = minOf(montag, montagVon(heute))

    private companion object {
        /** Eigener Name, damit er nicht mit dem Argument `montag` der Route zusammenfällt (dasselbe [SavedStateHandle]). */
        const val MONTAG = "wochenueberblick.montag"
    }
}
