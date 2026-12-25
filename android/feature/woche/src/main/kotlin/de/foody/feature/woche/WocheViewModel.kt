package de.foody.feature.woche

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.PlanEintragEntity
import de.foody.core.data.rezepte.RezeptKarte
import de.foody.core.data.woche.WocheRepository
import de.foody.core.data.woche.WochenAnsicht
import de.foody.core.designsystem.SolangeAppOffen
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.domain.LeereTageFuellen
import de.foody.domain.Mahlzeit
import de.foody.domain.Tagesziele
import de.foody.domain.montagVon
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * „Leere Tage füllen“: Vorschlag für [tage]; [abgewaehlt] wird nicht angelegt; [hinweis] statt Vorschlag; [meldung]
 * nach einem „↻“ ohne Alternative.
 */
data class FuellenZustand(
    val mahlzeit: Mahlzeit,
    val tage: List<LocalDate>,
    val vorschlag: Map<LocalDate, String>,
    val abgewaehlt: Set<LocalDate>,
    val hinweis: String?,
    val meldung: String? = null,
)

private const val MONTAG = "montag"

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WocheViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val repo: WocheRepository,
    ziel: TageszielSpeicher,
    private val clock: Clock,
) : ViewModel() {
    private val montag = saved.getStateFlow(MONTAG, montagVon(LocalDate.now(clock)).toEpochDay())

    val woche: StateFlow<WochenAnsicht?> = montag.flatMapLatest { repo.woche(LocalDate.ofEpochDay(it)) }
        .stateIn(viewModelScope, SolangeAppOffen, null)

    val ziele: StateFlow<Tagesziele> = ziel.ziele().stateIn(viewModelScope, SolangeAppOffen, Tagesziele(null))

    val zeigtHeute: StateFlow<Boolean> = montag.map { it == montagVon(LocalDate.now(clock)).toEpochDay() }
        .stateIn(viewModelScope, SolangeAppOffen, true)

    /** Rezepte für „+ Mahlzeit“ (ohne archivierte). */
    val rezeptAuswahl: StateFlow<List<RezeptKarte>> = repo.rezeptAuswahl()
        .stateIn(viewModelScope, SolangeAppOffen, emptyList())

    private val fuellenStand = MutableStateFlow<FuellenZustand?>(null)
    val fuellen: StateFlow<FuellenZustand?> = fuellenStand.asStateFlow()
    private var seed = 0L
    private val uebernehmenGesperrt = MutableStateFlow(false)

    /** Heutiges Datum nach der Uhr (für die Hervorhebung). */
    val heuteDatum: LocalDate get() = LocalDate.now(clock)

    fun blaettern(wochen: Long) {
        saved[MONTAG] = montag.value + wochen * 7
    }

    fun heute() {
        saved[MONTAG] = montagVon(LocalDate.now(clock)).toEpochDay()
    }

    /** [portionen] `null` = die des Rezepts. */
    fun hinzufuegen(datum: LocalDate, mahlzeit: String, rezeptId: String, portionen: Int? = null) =
        viewModelScope.launch { repo.hinzufuegen(datum, mahlzeit, rezeptId, portionen) }

    private val einplanenLaeuft = MutableStateFlow(false)
    private val eingeplantStand = MutableStateFlow(false)

    /** Die Planen-Seite hat gespeichert und darf schließen (aus dem Rezept: zurück dorthin); siehe [eingeplantErledigt]. */
    val eingeplant: StateFlow<Boolean> = eingeplantStand.asStateFlow()

    /**
     * Einplanen von der Planen-Seite: im ViewModel, damit das Speichern ein Drehen übersteht; höchstens eines zur Zeit
     * (Doppeltipp, auch von der neu aufgebauten Seite). Danach wird [eingeplant] wahr.
     */
    fun einplanen(datum: LocalDate, mahlzeit: String, rezeptId: String, portionen: Int?) {
        if (!einplanenLaeuft.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                repo.hinzufuegen(datum, mahlzeit, rezeptId, portionen)
            } finally {
                einplanenLaeuft.value = false
            }
            eingeplantStand.value = true
        }
    }

    fun eingeplantErledigt() {
        eingeplantStand.value = false
    }

    fun portionen(id: String, n: Int) = viewModelScope.launch { repo.portionen(id, n) }

    fun verschieben(id: String, datum: LocalDate) = viewModelScope.launch { repo.verschieben(id, datum) }

    fun umbenennen(id: String, mahlzeit: String) = viewModelScope.launch { repo.umbenennen(id, mahlzeit) }

    fun gekocht(id: String, an: Boolean) = viewModelScope.launch { repo.gekocht(id, an) }

    suspend fun entfernen(id: String): PlanEintragEntity? = repo.entfernen(id)

    fun wiederherstellen(e: PlanEintragEntity) = viewModelScope.launch { repo.wiederherstellen(e) }

    /**
     * Füllen-Aktionen laufen nacheinander: eine neue bricht die vorige ab (ein Chip-Tipp gewinnt gegen den davor),
     * Schließen und Übernehmen brechen jede laufende ab.
     */
    private var fuellenAuftrag: Job? = null

    private fun fuellenStarten(block: suspend () -> Unit) {
        fuellenAuftrag?.cancel()
        fuellenAuftrag = viewModelScope.launch { block() }
    }

    /** Schreibt nur in den Zustand, für den gerechnet wurde (gleiche Tage und Mahlzeit); Abwahlen bleiben. */
    private fun fuellenAendern(fuer: FuellenZustand, f: (FuellenZustand) -> FuellenZustand) = fuellenStand.update { aktuell ->
        if (aktuell != null && aktuell.tage == fuer.tage && aktuell.mahlzeit == fuer.mahlzeit) f(aktuell) else aktuell
    }

    /** Öffnet „Leere Tage füllen“ für die gezeigte Woche; „heute“ gilt zum Zeitpunkt des Aufrufs. */
    fun fuellenOeffnen(mahlzeit: Mahlzeit = Mahlzeit.ABENDESSEN) = fuellenStarten {
        val tage = repo.leereTage(LocalDate.ofEpochDay(montag.value), mahlzeit, LocalDate.now(clock))
        seed = clock.millis()
        val vorschlag = repo.vorschlagen(tage, mahlzeit, seed)
        val hinweis = when {
            tage.isEmpty() -> "Alle Tage ab heute haben schon ein ${mahlzeit.anzeigename()}"
            vorschlag.isEmpty() -> when (repo.leerGrund(mahlzeit)) {
                LeereTageFuellen.LeerGrund.KEINE_REZEPTE -> "Noch keine Rezepte – erst welche anlegen oder importieren"
                LeereTageFuellen.LeerGrund.KEINE_PASSENDEN ->
                    "Kein Rezept passt zum ${mahlzeit.anzeigename()} – Einordnung im Rezept prüfen"
                LeereTageFuellen.LeerGrund.KUERZLICH_GEPLANT -> "Keine passenden Rezepte – alles schon in den letzten 14 Tagen geplant"
            }
            else -> null
        }
        fuellenStand.value = FuellenZustand(mahlzeit, tage, vorschlag, emptySet(), hinweis)
    }

    /** Neuer Vorschlag für alle Tage; abgewählte bleiben abgewählt. */
    fun neuMischen() = fuellenStarten {
        val z = fuellenStand.value ?: return@fuellenStarten
        seed++
        val vorschlag = repo.vorschlagen(z.tage, z.mahlzeit, seed)
        fuellenAendern(z) { it.copy(vorschlag = vorschlag, meldung = null) }
    }

    /**
     * Neuer Vorschlag nur für [datum]; die übrigen Tage bleiben, kein Rezept doppelt. Die übrigen (gewählten) Vorschläge
     * zählen wie Geplantes in die Abwechslung; ohne Alternative bleibt der Tag und [FuellenZustand.meldung] sagt es.
     */
    fun tagNeu(datum: LocalDate) = fuellenStarten {
        val z = fuellenStand.value ?: return@fuellenStarten
        seed++
        val andere = z.vorschlag - datum - z.abgewaehlt
        val neu = repo.vorschlagen(listOf(datum), z.mahlzeit, seed, ausgeschlossen = z.vorschlag.values.toSet(), vorgemerkt = andere)[datum]
        fuellenAendern(z) {
            if (neu == null) it.copy(meldung = "Kein anderes passendes Rezept für ${tagKurz(datum)}")
            else it.copy(vorschlag = it.vorschlag + (datum to neu), meldung = null)
        }
    }

    fun abwaehlen(datum: LocalDate) = fuellenStand.update { z ->
        z?.copy(abgewaehlt = if (datum in z.abgewaehlt) z.abgewaehlt - datum else z.abgewaehlt + datum, meldung = null)
    }

    /** Legt die gewählten Vorschläge an und schließt; `null` bei einem zweiten Tipp, solange der erste läuft. */
    suspend fun uebernehmen(): Int? {
        if (!uebernehmenGesperrt.compareAndSet(expect = false, update = true)) return null
        try {
            fuellenAuftrag?.cancel()
            val z = fuellenStand.value ?: return null
            val n = repo.uebernehmen(z.vorschlag - z.abgewaehlt, z.mahlzeit)
            fuellenStand.value = null
            return n
        } finally {
            uebernehmenGesperrt.value = false
        }
    }

    fun fuellenSchliessen() {
        fuellenAuftrag?.cancel()
        fuellenStand.value = null
    }
}
