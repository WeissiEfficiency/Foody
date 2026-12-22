package de.foody.feature.zutaten

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatAngaben
import de.foody.core.data.zutaten.ZutatEntwurf
import de.foody.core.data.zutaten.ZutatErgebnis
import de.foody.core.data.zutaten.ZutatFeld
import de.foody.core.data.zutaten.ZutatKurz
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.data.zutaten.angabenNach
import de.foody.core.data.zutaten.mitPackung
import de.foody.core.data.zutaten.pruefen
import de.foody.core.data.zutaten.werteHinweise
import de.foody.core.scan.OnlineSucheErlaubt
import de.foody.core.scan.PackungScan
import de.foody.core.scan.ScanAusgang
import de.foody.core.scan.ScanLauf
import de.foody.domain.Nutrient
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

/**
 * Zustand des Editors. [vorher] ist der Stand beim Öffnen (gespeichert werden nur Abweichungen davon); [fehler] zeigt
 * nur Felder, die der Nutzer verlassen hat, nach „Speichern“ alle; [ziele] = andere Zutaten fürs Zusammenführen;
 * [rezepte] = Zahl der Rezepte mit dieser Zutat ([verwendetIn] fasst gleichnamige Rezepte zusammen). Nach einem Scan:
 * [markiert] = Felder, die noch dem Scanwert gleichen, [scanQuelle] für „Werte aus … – bitte prüfen“;
 * [imKatalogSelbst] = Strichcode, der schon an dieser Zutat hängt und online abgerufen werden darf („Online abrufen“).
 */
data class EditorZustand(
    val geladen: Boolean = false,
    val vorher: ZutatEntwurf? = null,
    val entwurf: ZutatEntwurf? = null,
    val fehler: Map<ZutatFeld, String> = emptyMap(),
    val synonyme: List<String> = emptyList(),
    val verwendetIn: List<String> = emptyList(),
    val ziele: List<ZutatKurz> = emptyList(),
    val rezepte: Int = 0,
    val laeuft: Boolean = false,
    val markiert: Set<ZutatFeld> = emptySet(),
    val scanQuelle: String? = null,
    val imKatalogSelbst: String? = null,
    /** Werte, die nicht zusammenpassen (Regel 40, [werteHinweise]); stehen unter den Nährwerten, Speichern fragt nach. */
    val hinweise: List<String> = emptyList(),
    /**
     * Art, Marke und Herkunft, wie „Speichern“ sie mit den jetzigen Eingaben ablegt (Regel 42). Ist der Strichcode oder ein
     * Nährwert gerade ungültig, bleibt der Stand der letzten gültigen Eingaben.
     */
    val angaben: ZutatAngaben? = null,
) {
    val geaendert: Boolean get() = entwurf != vorher
}

/** Einmalige Ereignisse: [Fertig] schließt den Editor, die übrigen öffnen Dialoge oder zeigen eine Meldung. */
sealed interface EditorEreignis {
    data object Fertig : EditorEreignis

    /** Der neue Name gehört einer anderen Zutat: Zusammenführen anbieten. */
    data class NameVergeben(val id: String, val name: String) : EditorEreignis

    data class InVerwendung(val rezepte: Int) : EditorEreignis

    /** Der gescannte Strichcode gehört der Zutat [id] („[name]“): Zusammenführen anbieten. */
    data class StrichcodeGehoert(val id: String, val name: String) : EditorEreignis

    data class Meldung(val text: String) : EditorEreignis

    /** Die geänderten Werte fallen auf (Regel 40, V9): erst nach Rückfrage speichern; [hinweise] je Auffälligkeit. */
    data class WerteAuffaellig(val hinweise: List<String>) : EditorEreignis
}

/**
 * Editor einer Zutat: Entwurf bearbeiten, speichern, löschen, zusammenführen, Packung scannen. Meldungen beim Schließen
 * gehen an die Liste.
 */
@HiltViewModel
class ZutatEditorViewModel @Inject constructor(
    /** Entwurf, Markierungen, Packung und Scan-Knopf überstehen damit ein Prozessende. */
    private val gespeichert: SavedStateHandle,
    private val repo: ZutatenRepository,
    private val meldungen: ZutatenMeldungen,
    /** Für den Scan-Knopf und „Online abrufen“. */
    private val scan: PackungScan,
    private val online: OnlineSucheErlaubt,
    private val uebergabe: ZutatUebergabe,
) : ViewModel() {
    /** Der Scan-Knopf; Erkennung läuft im viewModelScope weiter, auch wenn gedreht wird. */
    val scanLauf = ScanLauf(scan, viewModelScope, gespeichert, ::packungUebernehmen, ::imKatalog)

    private val stand = MutableStateFlow(EditorZustand())
    val zustand: StateFlow<EditorZustand> = stand.asStateFlow()

    private val kanal = Channel<EditorEreignis>(Channel.BUFFERED)
    val ereignisse: Flow<EditorEreignis> = kanal.receiveAsFlow()

    private var id: String? = null
    private var sichtbar = emptySet<ZutatFeld>()
    private var zusatz = emptyMap<ZutatFeld, String>()

    /** Die zuletzt übernommene Packung; geht beim Speichern mit (genaue kJ, Quelle bleibt). */
    private var packung: Packungswerte? = null
        set(wert) {
            field = wert
            gespeichert[PACKUNG] = wert
        }

    /** Gesättigte Fettsäuren, Alkohol und Natrium der Zutat beim Öffnen: Die Werteprüfung rechnet damit. */
    private var gespeicherteZusatz = emptyMap<Nutrient, BigDecimal>()

    /** Die Zutat, wie sie gerade gespeichert ist (auch nach einem Sync): Grundlage für [EditorZustand.angaben]. */
    private var gespeicherteZutat: ZutatEntity? = null

    /** Ein Scan-Ergebnis, das vor dem Laden der Zutat kam (nach einem Prozessende); wird danach übernommen. */
    private var wartend: Packungswerte? = null

    /** Der Editor ist (durch eigene Aktion oder weil die Zutat verschwand) fertig: weitere Meldungen unterdrücken. */
    private var fertig = false

    /** Die Zutat verschwand, während eine Aktion lief: nach deren Ende schließen, falls sie es nicht selbst tut. */
    private var weg = false

    fun laden(id: String) {
        if (this.id != null) return
        this.id = id
        viewModelScope.launch {
            repo.zutat(id).collect { z ->
                if (z != null) gespeicherteZutat = z
                when {
                    z == null -> if (stand.value.laeuft) weg = true else verschwunden()
                    !stand.value.geladen -> {
                        val e = ZutatEntwurf.aus(z)
                        gespeicherteZusatz = z.zusatz.werte().mapNotNull { (n, w) -> w?.let { n to it } }.toMap()
                        // Nach einem Prozessende: Eingaben, Markierungen und Packung aus dem SavedStateHandle
                        val gerettet = gespeichert.get<String>(ENTWURF_FUER) == id
                        gespeichert[ENTWURF_FUER] = id
                        packung = if (gerettet) gespeichert[PACKUNG] else null
                        val entwurf = gespeichert.get<ZutatEntwurf>(ENTWURF).takeIf { gerettet } ?: e
                        val markiert = gespeichert.get<HashSet<ZutatFeld>>(MARKIERT).takeIf { gerettet }.orEmpty()
                        sichtbar = sichtbar + markiert
                        stand.update {
                            it.copy(
                                geladen = true, vorher = e, entwurf = entwurf, markiert = markiert, scanQuelle = packung?.quelle,
                                synonyme = repo.synonyme(z.canonicalName),
                            )
                        }
                        fehlerZeigen()
                        wartend?.let { w ->
                            wartend = null
                            packungUebernehmen(w)
                        }
                        // Aus „Neue Zutat“: gescannte Packung übernehmen bzw. „Schon im Katalog“ melden
                        uebergabe.abholen(id)?.let { (packung, meldung) ->
                            packung?.let(::packungUebernehmen)
                            meldung?.let { kanal.send(EditorEreignis.Meldung(it)) }
                        }
                    }
                    else -> fehlerZeigen()
                }
            }
        }
        viewModelScope.launch { repo.verwendetIn(id).collect { namen -> stand.update { it.copy(verwendetIn = namen) } } }
        viewModelScope.launch {
            repo.liste().collect { alle ->
                stand.update { it.copy(ziele = alle.filter { z -> z.id != id }, rezepte = alle.firstOrNull { z -> z.id == id }?.rezepte ?: 0) }
            }
        }
    }

    fun aendern(neu: ZutatEntwurf) {
        zusatz = emptyMap()
        stand.update { it.copy(entwurf = neu, markiert = nochMarkiert(it.markiert, neu, packung)) }
        sichern()
        fehlerZeigen()
    }

    /** Scan-Ergebnis übernehmen und markieren; Fehler übernommener Werte zeigen sich sofort. */
    fun packungUebernehmen(p: Packungswerte) {
        val e = stand.value.entwurf ?: run {
            wartend = p
            return
        }
        val (neu, markiert) = e.mitPackung(p)
        packung = p
        zusatz = emptyMap()
        sichtbar = sichtbar + markiert
        stand.update { it.copy(entwurf = neu, markiert = markiert, scanQuelle = p.quelle, imKatalogSelbst = null) }
        sichern()
        fehlerZeigen()
    }

    /** Entwurf und Markierungen ins SavedStateHandle (für ein Prozessende). */
    private fun sichern() {
        val s = stand.value
        gespeichert[ENTWURF] = s.entwurf
        gespeichert[MARKIERT] = HashSet(s.markiert)
    }

    /**
     * Der Strichcode gehört schon einer Zutat: dieser → Meldung, und „Online abrufen“, wenn die Online-Suche an ist;
     * einer anderen → Zusammenführen anbieten.
     */
    fun imKatalog(t: ScanAusgang.ImKatalog) {
        if (fertig) return
        if (t.id == id) {
            stand.update { it.copy(imKatalogSelbst = t.strichcode.takeIf { online.erlaubt() }) }
            kanal.trySend(EditorEreignis.Meldung(GEHOERT_SCHON))
        } else {
            kanal.trySend(EditorEreignis.StrichcodeGehoert(t.id, t.name))
        }
    }

    /** Werte zum Strichcode dieser Zutat bei Open Food Facts holen (ohne Katalog-Schritt). */
    fun onlineAbrufen() {
        val code = stand.value.imKatalogSelbst ?: return
        starten { _, _, _ ->
            when (val a = scan.online(code)) {
                is ScanAusgang.Gefunden -> packungUebernehmen(a.packung)
                else -> kanal.send(EditorEreignis.Meldung(abrufMeldung(a)))
            }
        }
    }

    /** Feld verlassen oder „Fertig“ gedrückt: ab jetzt zeigt es seinen Fehler. */
    fun feldFertig(f: ZutatFeld) {
        sichtbar = sichtbar + f
        fehlerZeigen()
    }

    /**
     * Speichert die Abweichungen vom Stand beim Öffnen. Fallen geänderte Nährwerte auf ([werteHinweise]), kommt erst
     * [EditorEreignis.WerteAuffaellig]; [trotzdem] speichert dann nach der Rückfrage.
     */
    fun speichern(trotzdem: Boolean = false) {
        sichtbar = ZutatFeld.entries.toSet()
        fehlerZeigen()
        val s = stand.value
        if (s.fehler.isNotEmpty()) return
        if (!trotzdem && !fertig && !s.laeuft && s.vorher != null && s.entwurf != null) {
            if (s.hinweise.isNotEmpty()) {
                kanal.trySend(EditorEreignis.WerteAuffaellig(s.hinweise))
                return
            }
        }
        starten { id, vorher, entwurf ->
            when (val e = repo.speichern(id, vorher, entwurf, packung)) {
                is ZutatErgebnis.Gespeichert -> schliessen(null)
                is ZutatErgebnis.NameVergeben -> kanal.send(EditorEreignis.NameVergeben(e.id, e.name))
                is ZutatErgebnis.StrichcodeVergeben -> strichcodeVergeben(e.name)
                is ZutatErgebnis.NichtGefunden -> verschwunden()
                else -> fehlerZeigen()
            }
        }
    }

    fun loeschen() = starten { id, _, _ ->
        when (val e = repo.loeschen(id)) {
            is ZutatErgebnis.Geloescht -> schliessen("Gelöscht")
            is ZutatErgebnis.InVerwendung -> kanal.send(EditorEreignis.InVerwendung(e.rezepte))
            is ZutatErgebnis.NichtGefunden -> verschwunden()
            else -> Unit
        }
    }

    /** Diese Zutat in [nachId] zusammenführen; ungespeicherte Eingaben (samt übernommener Packung) wandern mit. */
    fun zusammenfuehren(nachId: String) = starten { id, vorher, entwurf ->
        val mit = if (entwurf != vorher) vorher to entwurf else null
        when (val e = repo.zusammenfuehren(id, nachId, mit, packung)) {
            is ZutatErgebnis.Zusammengefuehrt -> schliessen("Zusammengeführt in „${e.name}“")
            // Fehlt diese Zutat selbst, schließt der Editor; sonst ist das Ziel weg
            is ZutatErgebnis.NichtGefunden ->
                if (repo.zutat(id).first() == null) verschwunden() else kanal.send(EditorEreignis.Meldung("Die Zutat gibt es nicht mehr"))
            is ZutatErgebnis.StrichcodeVergeben -> strichcodeVergeben(e.name)
            is ZutatErgebnis.Ungueltig -> {
                sichtbar = ZutatFeld.entries.toSet()
                fehlerZeigen()
            }
            else -> Unit
        }
    }

    private fun fehlerZeigen() {
        val s = stand.value
        val alle = if (s.vorher != null && s.entwurf != null) pruefen(s.vorher, s.entwurf) else emptyMap()
        val geprueft = alle.filterKeys { it in sichtbar }
        val hinweise = if (s.vorher != null && s.entwurf != null) werteHinweise(s.vorher, s.entwurf, packung, gespeicherteZusatz) else emptyList()
        val angaben = when {
            s.vorher == null || s.entwurf == null -> null
            alle.keys.none { it in ANGABEN_FELDER } -> gespeicherteZutat?.angabenNach(s.vorher, s.entwurf, packung)
            else -> s.angaben ?: gespeicherteZutat?.angabenNach(s.vorher, s.vorher)
        }
        stand.update { it.copy(fehler = geprueft + zusatz, hinweise = hinweise, angaben = angaben) }
    }

    private fun strichcodeVergeben(name: String) {
        zusatz = mapOf(ZutatFeld.STRICHCODE to "Gehört schon zu „$name“")
        fehlerZeigen()
    }

    private suspend fun schliessen(meldung: String?) {
        fertig = true
        meldung?.let(meldungen::senden)
        kanal.send(EditorEreignis.Fertig)
    }

    private suspend fun verschwunden() {
        if (fertig) return
        schliessen("Diese Zutat gibt es nicht mehr")
    }

    /** Führt eine Aktion aus, solange keine andere läuft (zweiter Tipp wird ignoriert). */
    private fun starten(arbeit: suspend (id: String, vorher: ZutatEntwurf, entwurf: ZutatEntwurf) -> Unit) {
        val s = stand.value
        val id = id ?: return
        if (fertig || s.laeuft || s.vorher == null || s.entwurf == null) return
        stand.update { it.copy(laeuft = true) }
        viewModelScope.launch {
            try {
                arbeit(id, s.vorher, s.entwurf)
            } finally {
                stand.update { it.copy(laeuft = false) }
            }
            if (weg) verschwunden()
        }
    }
}

/** Felder, aus denen Art und Herkunft folgen: ungültig lassen sie die Vorschau stehen ([EditorZustand.angaben]). */
private val ANGABEN_FELDER = ZutatFeld.entries.toSet() - setOf(ZutatFeld.NAME, ZutatFeld.DICHTE, ZutatFeld.STUECKGEWICHT)

private const val ENTWURF = "zutatEntwurf"
private const val ENTWURF_FUER = "zutatEntwurfFuer"
private const val MARKIERT = "zutatMarkiert"
private const val PACKUNG = "zutatPackung"
