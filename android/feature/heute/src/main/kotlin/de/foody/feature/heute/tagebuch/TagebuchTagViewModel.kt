package de.foody.feature.heute.tagebuch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.vorlagen.VorlageEingetragen
import de.foody.core.data.vorlagen.VorlagenRepository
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/** Reihenfolge der Mahlzeiten im Tagebuch. */
internal val MAHLZEITEN = listOf(Mahlzeit.FRUEHSTUECK, Mahlzeit.MITTAGESSEN, Mahlzeit.SNACK, Mahlzeit.ABENDESSEN)

/**
 * Eine Mahlzeit des Tags; [wieAm]: Tag, von dem „Wie gestern“ sie übernehmen kann (Regel 51), `null` ohne; [vorlagen]:
 * die Vorlagen dieser Mahlzeit (Regel 52).
 */
data class TagAbschnitt(
    val mahlzeit: Mahlzeit,
    val eintraege: List<TagebuchEintragEntity>,
    val wieAm: LocalDate? = null,
    val vorlagen: List<VorlageKurz> = emptyList(),
)

/** Eine Vorlage, wie die Mahlzeitkarte sie anbietet. */
data class VorlageKurz(val id: String, val name: String)

/** Meldung einer Mahlzeitkarte für die Snackbar; [ids]: die eingetragenen Einträge für „Rückgängig“, leer ohne. */
data class TagMeldung(val text: String, val ids: List<String> = emptyList())

/**
 * Text nach dem Eintragen einer Vorlage [name] (Regel 52): „„Mein Frühstück“ eingetragen“, mit übersprungenen
 * Positionen „· 1 ausgelassen“; ganz ohne Eintrag „nichts eingetragen“ mit Grund. [ergebnis] `null`: Die Vorlage gibt es
 * nicht mehr.
 */
internal fun vorlageEingetragenText(name: String, ergebnis: VorlageEingetragen?): String = when {
    ergebnis == null -> "Die Vorlage gibt es nicht mehr"
    ergebnis.ids.isEmpty() -> "„$name“: nichts eingetragen, Lebensmittel fehlen oder lassen sich nicht rechnen"
    ergebnis.uebersprungen == 0 -> "„$name“ eingetragen"
    else -> "„$name“ eingetragen · ${ergebnis.uebersprungen} ausgelassen"
}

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
    private val vorlagen: VorlagenRepository,
    /** Uhr für „heute“ (aus `DatenModul.uhr`; Tests geben den Tag vor). */
    private val uhr: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val datum = MutableStateFlow<LocalDate?>(null)

    val zustand: StateFlow<TagZustand?> = datum.filterNotNull().flatMapLatest { tag ->
        val heute = LocalDate.now(uhr)
        val quellen = if (WieAm.angeboten(tag, heute)) tagebuch.wieAmQuellen(tag) else flowOf(emptyMap())
        combine(tagebuch.amTag(tag), ziel.tagesziel(), quellen, vorlagen.alle()) { eintraege, kcalZiel, wieAm, alleVorlagen ->
            // Eine unbekannte Mahlzeit (neuere App) gilt als Snack, wie bei den Einträgen
            val jeMahlzeit = alleVorlagen.groupBy({ Mahlzeit.ausText(it.mahlzeit) ?: Mahlzeit.SNACK }, { VorlageKurz(it.id, it.name) })
            TagZustand(
                datum = tag,
                summe = Tagebuch.bilanz(eintraege.map { EintragWerte(it.eintragMahlzeit(), it.werte()) }).tag,
                ziel = kcalZiel,
                heute = heute,
                abschnitte = MAHLZEITEN.map { m -> TagAbschnitt(m, eintraege.filter { it.eintragMahlzeit() == m }, wieAm[m], jeMahlzeit[m].orEmpty()) },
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

    private val meldungKanal = Channel<TagMeldung>(Channel.UNLIMITED)

    /**
     * Was „Wie gestern“, eine Vorlage und „Als Vorlage speichern“ ergeben haben, für die Snackbar der Seite. Ein Kanal:
     * Jede Meldung kommt einmal an, auch wenn die Seite gerade neu aufgebaut wird (Drehen).
     */
    val meldungen: Flow<TagMeldung> = meldungKanal.receiveAsFlow()

    /** Während eine Vorlage gespeichert wird: Tastatur-„Fertig“ und „Speichern“ zugleich legen sie nicht doppelt an. */
    private val speichertVorlage = AtomicBoolean(false)

    /**
     * „Wie gestern“ (Regel 51): übernimmt die Mahlzeit [a] nach [tag] und meldet, wie viele Einträge (mit ihren IDs für
     * „Rückgängig“). Ohne neue Einträge (die Mahlzeit war schon belegt) keine Meldung.
     */
    fun wieAm(tag: LocalDate, a: TagAbschnitt) {
        val von = a.wieAm ?: return
        schreiben {
            val ids = tagebuch.wieAm(von, tag, a.mahlzeit)
            when (ids.size) {
                0 -> null
                1 -> TagMeldung("1 Eintrag übernommen", ids)
                else -> TagMeldung("${ids.size} Einträge übernommen", ids)
            }
        }
    }

    /**
     * Trägt die Vorlage [v] in die Mahlzeit [mahlzeit] an [tag] ein (Regel 52), nur solange sie leer ist (ein schneller
     * zweiter Tipp trägt nichts doppelt ein, dann auch keine Meldung), und meldet es ([vorlageEingetragenText]).
     */
    fun vorlageEintragen(tag: LocalDate, mahlzeit: Mahlzeit, v: VorlageKurz) {
        schreiben {
            val e = vorlagen.eintragen(v.id, tag, mahlzeit, nurInLeere = true)
            if (e?.mahlzeitBelegt == true) null else TagMeldung(vorlageEingetragenText(v.name, e), e?.ids.orEmpty())
        }
    }

    /** Speichert die Mahlzeit [mahlzeit] an [tag] als Vorlage [name] und meldet den gespeicherten Namen; höchstens einmal zugleich. */
    fun alsVorlageSpeichern(tag: LocalDate, mahlzeit: Mahlzeit, name: String) {
        if (!speichertVorlage.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val g = withContext(NonCancellable) { vorlagen.ausMahlzeit(tag, mahlzeit, name) }
                meldungKanal.trySend(TagMeldung(g?.let { "Vorlage „${it.name}“ gespeichert" } ?: "Vorlage nicht gespeichert"))
            } finally {
                speichertVorlage.set(false)
            }
        }
    }

    /** Schreibt im viewModelScope zu Ende, auch wenn die Seite mittendrin gedreht wird, und schickt die Meldung ([meldungen]). */
    private fun schreiben(block: suspend () -> TagMeldung?) {
        viewModelScope.launch {
            withContext(NonCancellable) { block() }?.let(meldungKanal::trySend)
        }
    }

    /** „Rückgängig“ nach „Wie gestern“ oder einer Vorlage: löscht die eingetragenen, soweit unverändert. */
    fun rueckgaengig(ids: List<String>) {
        viewModelScope.launch { tagebuch.entfernen(ids) }
    }

    /** Löscht und liefert den Eintrag für „Rückgängig“. */
    suspend fun loeschen(id: String): TagebuchEintragEntity? = tagebuch.loeschen(id)

    fun wiederherstellen(e: TagebuchEintragEntity) {
        viewModelScope.launch { tagebuch.wiederherstellen(e) }
    }
}
