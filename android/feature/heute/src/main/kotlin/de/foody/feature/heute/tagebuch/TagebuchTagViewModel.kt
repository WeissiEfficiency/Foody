package de.foody.feature.heute.tagebuch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.designsystem.SolangeAppOffen
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.domain.EintragWerte
import de.foody.domain.Mahlzeit
import de.foody.domain.Naehrwerte
import de.foody.domain.Summe
import de.foody.domain.Tagebuch
import de.foody.domain.WieAm
import de.foody.domain.zuckerRichtwert
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Reihenfolge der Mahlzeiten im Tagebuch. */
internal val MAHLZEITEN = listOf(Mahlzeit.FRUEHSTUECK, Mahlzeit.MITTAGESSEN, Mahlzeit.SNACK, Mahlzeit.ABENDESSEN)

/** Eine Mahlzeit des Tags; [wieAm]: Tag, von dem „Wie gestern“ sie übernehmen kann (Regel 51), `null` ohne. */
data class TagAbschnitt(val mahlzeit: Mahlzeit, val eintraege: List<TagebuchEintragEntity>, val wieAm: LocalDate? = null)

/** Ein Tag des Tagebuchs; [heute] ist der echte heutige Tag (Text von „Wie gestern“), ohne Angabe der gezeigte. */
data class TagZustand(
    val datum: LocalDate,
    val summe: Summe,
    val ziel: Int?,
    val abschnitte: List<TagAbschnitt>,
    val heute: LocalDate = datum,
) {
    /** Zucker des Tages gegen den Richtwert zum Ziel (Regel 36). */
    val zucker: Zuckerstand get() = Zuckerstand(summe.zucker, zuckerRichtwert(ziel), summe.zuckerVollstaendig)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TagebuchTagViewModel @Inject constructor(
    private val tagebuch: TagebuchRepository,
    ziel: TageszielSpeicher,
    /** Uhr für „heute“ (aus `DatenModul.uhr`; Tests geben den Tag vor). */
    private val uhr: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val datum = MutableStateFlow<LocalDate?>(null)

    val zustand: StateFlow<TagZustand?> = datum.filterNotNull().flatMapLatest { tag ->
        val heute = LocalDate.now(uhr)
        val quellen = if (WieAm.angeboten(tag, heute)) tagebuch.wieAmQuellen(tag) else flowOf(emptyMap())
        combine(tagebuch.amTag(tag), ziel.tagesziel(), quellen) { eintraege, kcalZiel, wieAm ->
            TagZustand(
                datum = tag,
                summe = Tagebuch.bilanz(eintraege.map { EintragWerte(it.eintragMahlzeit(), it.werte()) }).tag,
                ziel = kcalZiel,
                heute = heute,
                abschnitte = MAHLZEITEN.map { m -> TagAbschnitt(m, eintraege.filter { it.eintragMahlzeit() == m }, wieAm[m]) },
            )
        }
    }.stateIn(viewModelScope, SolangeAppOffen, null)

    fun zeigen(tag: LocalDate) {
        datum.value = tag
    }

    /** Ändert einen Eintrag; [getippt]: Werte eines freien Eintrags getippt, nicht nur umgerechnet (Regel 43). */
    fun aendern(id: String, menge: BigDecimal?, mahlzeit: Mahlzeit, tag: LocalDate, freiWerte: Naehrwerte?, getippt: Boolean = false) {
        viewModelScope.launch { tagebuch.aendern(id, menge, mahlzeit, tag, freiWerte, getippt) }
    }

    /** „Wie gestern“ (Regel 51): übernimmt die Mahlzeit [a] nach [tag]; liefert die neuen IDs für „Rückgängig“. */
    suspend fun wieAm(tag: LocalDate, a: TagAbschnitt): List<String> = a.wieAm?.let { tagebuch.wieAm(it, tag, a.mahlzeit) }.orEmpty()

    fun rueckgaengig(ids: List<String>) {
        viewModelScope.launch { tagebuch.entfernen(ids) }
    }

    /** Löscht und liefert den Eintrag für „Rückgängig“. */
    suspend fun loeschen(id: String): TagebuchEintragEntity? = tagebuch.loeschen(id)

    fun wiederherstellen(e: TagebuchEintragEntity) {
        viewModelScope.launch { tagebuch.wiederherstellen(e) }
    }
}
