package de.foody.feature.einstellungen

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.Darstellung
import de.foody.core.data.DarstellungSpeicher
import de.foody.core.data.StilWahl
import de.foody.core.data.TAGESZIEL_MAX
import de.foody.core.data.TAGESZIEL_MIN
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.profil.ProfilRepository
import de.foody.core.data.sanitas.SanitasZiele
import de.foody.core.data.sicherung.LoeschErgebnis
import de.foody.core.data.sicherung.Sicherung
import de.foody.core.data.suche.SuchLuecken
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.designsystem.SolangeAppOffen
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.zuckerHinweis
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilAkzent
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.token.Farbwelt
import de.foody.core.erkennung.ErkennungEinstellung
import de.foody.core.erkennung.ModellDateien
import de.foody.core.erkennung.ModellVerwaltung
import de.foody.core.gesundheit.ERLAUBNIS_ERNAEHRUNG
import de.foody.core.gesundheit.GesundheitStatus
import de.foody.core.gesundheit.GesundheitSteuerung
import de.foody.core.scan.ScanEinstellung
import de.foody.domain.Altersgruppe
import de.foody.domain.Geschlecht
import de.foody.domain.Mahlzeit
import de.foody.domain.Profil
import de.foody.domain.zuckerRichtwert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import de.foody.core.gesundheit.LoeschErgebnis as HcLoeschErgebnis

private fun EinstellungenZustand.mitStil(w: StilWahl) =
    copy(stil = FoodyStil.ausName(w.stil), variante = StilVariante.ausName(w.variante), akzent = w.akzent)

/** Eine Zeile der Lücken-Liste: Begriff, wie oft und wann zuletzt. */
data class ErfolgloseSuche(val begriff: String, val anzahl: Int, val zuletzt: LocalDate)

/** Was gerade läuft; solange eine Aktion läuft, werden weitere ignoriert. */
enum class Aktion { ERSTELLEN, TABELLE, WIEDERHERSTELLEN, LOESCHEN, MODELL_INSTALLIEREN, MODELL_ENTFERNEN }

/** Eine Mahlzeit-Vorlage in den Einstellungen: Name, Mahlzeit und Zahl der Lebensmittel. */
data class VorlageZeile(val id: String, val name: String, val mahlzeit: String, val anzahl: Int)

/** Zustand der Einstellungsseite; [gesperrt]: Wiederherstellen und Löschen nicht erlaubt (Sync verbunden). */
data class EinstellungenZustand(
    val darstellung: Darstellung = Darstellung.SYSTEM,
    /** Das eigene Tagesziel, auch wenn gerade das aus Sanitas gilt ([sanitas]). */
    val tagesziel: Int? = null,
    val konto: VerbindungsZustand? = null,
    val laeuft: Aktion? = null,
    /** Anzahl Zutaten im Katalog (Zeile „Zutatenkatalog“). */
    val zutaten: Int? = null,
    /** Schalter „Online-Produktsuche“ (Open Food Facts beim Scan und in der Markensuche). */
    val onlineSuche: Boolean = true,
    /** Gewählte Farbwelt (Einstellungen › Darstellung); wirkt nur bei Milchglas. */
    val farbwelt: Farbwelt = Farbwelt.Standard,
    /** Gewählter Stil mit Variante und Akzent (Name; `null` = Standard des Stils). */
    val stil: FoodyStil = FoodyStil.Standard,
    val variante: StilVariante = StilVariante.Standard,
    val akzent: String? = null,
    /** Schalter „Foto erkennen“ (nur dieses Gerät). */
    val fotoErkennung: Boolean = true,
    /** Größe des installierten Modells für die Fotoerkennung; `null`: keins. */
    val modellBytes: Long? = null,
    /** Schalter „Shamisen beim Blättern“ (nur im Edo zu sehen). */
    val shamisen: Boolean = false,
    /** Lücken-Liste (V10): erfolglose Suchen beim Eintragen, häufigste zuerst. */
    val erfolgloseSuchen: List<ErfolgloseSuche> = emptyList(),
    /** Mahlzeit-Vorlagen (Regel 52), nach Mahlzeit und Name. */
    val vorlagen: List<VorlageZeile> = emptyList(),
    /** Health Connect (ADR 0028): Stand des Schalters und der letzten Läufe, nur dieses Gerät. */
    val gesundheit: GesundheitStatus = GesundheitStatus.Aus,
    /** Statuszeile zu [gesundheit], Uhrzeit in der Zone der Uhr. */
    val gesundheitText: String = gesundheitStatusText(GesundheitStatus.Aus, ZoneId.of("UTC")),
    /** Die Erlaubnis wurde beim Einschalten abgelehnt; der Schalter bleibt aus. Übersteht ein Prozessende. */
    val gesundheitAbgelehnt: Boolean = false,
    /** Profil für die Referenzwerte (ADR 0029), mit dem anderen Gerät abgeglichen. */
    val profil: Profil = Profil(),
    /** Zeitraum und Umfang der CSV-Tabelle (Regel 59). */
    val tabelle: TabelleZustand = TabelleZustand(),
    /** Schalter „Tagesziel aus Sanitas“ (ADR 0032), nur dieses Gerät. */
    val sanitas: SanitasAnzeige = SanitasAnzeige(),
) {
    val gesperrt: Boolean get() = konto?.verbunden == true
}

/**
 * Einstellungen: Darstellung, Stil, Farbwelt und Tagesziel sofort speichern; Sicherung erstellen, wiederherstellen und alles löschen
 * sowie das Tagebuch als Tabelle speichern und das Modell der Fotoerkennung installieren und entfernen im [viewModelScope] (Drehen bricht sie nicht ab),
 * Health Connect ein- und ausschalten (ADR 0028),
 * Ergebnis als Meldung. Die Dateidialoge liegen in der Route; hier
 * kommt nur die Uri an.
 */
@HiltViewModel
class EinstellungenViewModel @Inject constructor(
    @ApplicationContext private val kontext: Context,
    private val darstellungen: DarstellungSpeicher,
    private val ziel: TageszielSpeicher,
    private val sanitas: SanitasZiele,
    private val sicherung: Sicherung,
    zutaten: ZutatenRepository,
    private val konto: KontoZugriff,
    private val scan: ScanEinstellung,
    private val modell: ModellVerwaltung,
    private val erkennung: ErkennungEinstellung,
    private val luecken: SuchLuecken,
    private val vorlagen: VorlagenRepository,
    private val profile: ProfilRepository,
    private val tagebuch: TagebuchRepository,
    private val gesundheit: GesundheitSteuerung,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val laufend = MutableStateFlow<Aktion?>(null)
    val laeuft: StateFlow<Aktion?> = laufend.asStateFlow()
    private val abgelehnt = saved.getStateFlow(GESUNDHEIT_ABGELEHNT, false)

    /** Gewählter Zeitraum der Tabelle als Text; übersteht den Dateidialog auch nach einem Prozessende. */
    private val tabelleVon = saved.getStateFlow<String?>(TABELLE_VON, null)
    private val tabelleBis = saved.getStateFlow<String?>(TABELLE_BIS, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tabelle: Flow<TabelleZustand> = combine(tagebuch.zeitspanne(), tabelleVon, tabelleBis) { spanne, von, bis ->
        TabelleZustand(von.alsTag() ?: spanne.erster, bis.alsTag() ?: spanne.letzter, gewaehlt = von != null || bis != null)
            .takeIf { spanne.erster != null } ?: TabelleZustand()
    }.flatMapLatest { t ->
        if (t.von == null || t.bis == null) flowOf(t) else tagebuch.anzahlZwischen(t.von, t.bis).map { t.copy(eintraege = it) }
    }

    val zustand: StateFlow<EinstellungenZustand> =
        combine(darstellungen.darstellung(), ziel.tagesziel(), konto.zustand, laufend, zutaten.anzahl()) { d, t, k, l, n ->
            EinstellungenZustand(d, t, k, l, n)
        }.combine(scan.onlineSuche) { z, online -> z.copy(onlineSuche = online) }
            .combine(darstellungen.farbwelt()) { z, w -> z.copy(farbwelt = Farbwelt.ausName(w)) }
            .combine(darstellungen.stil()) { z, s -> z.mitStil(s) }
            .combine(erkennung.an) { z, an -> z.copy(fotoErkennung = an) }
            .combine(modell.stand) { z, s -> z.copy(modellBytes = s.bytes()) }
            .combine(darstellungen.shamisen()) { z, an -> z.copy(shamisen = an) }
            .combine(luecken.alle()) { z, l ->
                z.copy(erfolgloseSuchen = l.map { ErfolgloseSuche(it.begriff, it.anzahl, Instant.ofEpochMilli(it.zuletzt).atZone(clock.zone).toLocalDate()) })
            }
            .combine(vorlagen.alle()) { z, v ->
                // Eine unbekannte Mahlzeit (neuere App) gilt als Snack, wie in der Anzeige des Tagebuchs
                z.copy(vorlagen = v.map { VorlageZeile(it.id, it.name, (Mahlzeit.ausText(it.mahlzeit) ?: Mahlzeit.SNACK).anzeigename(), it.positionen.size) })
            }
            .combine(gesundheit.status) { z, s -> z.copy(gesundheit = s, gesundheitText = gesundheitStatusText(s, clock.zone)) }
            .combine(abgelehnt) { z, a -> z.copy(gesundheitAbgelehnt = a) }
            .combine(profile.profil()) { z, p -> z.copy(profil = p) }
            .combine(tabelle) { z, t -> z.copy(tabelle = t) }
            .combine(sanitas.stand) { z, s -> z.copy(sanitas = sanitasAnzeige(s, z.tagesziel, LocalDate.now(clock))) }
            .stateIn(
                viewModelScope, SolangeAppOffen,
                // Startwerte sofort aus den Prefs: kein Umspringen, bis der Kontostand da ist
                EinstellungenZustand(
                    darstellung = darstellungen.aktuell(), farbwelt = Farbwelt.ausName(darstellungen.farbweltAktuell()),
                    tagesziel = ziel.aktuell(), onlineSuche = scan.onlineSuche.value,
                    fotoErkennung = erkennung.an.value, modellBytes = modell.stand.value.bytes(),
                    shamisen = darstellungen.shamisenAktuell(),
                    sanitas = sanitasAnzeige(sanitas.stand.value, ziel.aktuell(), LocalDate.now(clock)),
                ).mitStil(darstellungen.stilAktuell()),
            )

    private val kanal = Channel<String>(Channel.BUFFERED)
    val meldungen: Flow<String> = kanal.receiveAsFlow()

    /** Abgleich sofort anstoßen (Karte „Konto“). */
    fun jetztAbgleichen() = konto.jetztSynchronisieren()

    /** Vom Server abmelden; die Daten auf dem Gerät bleiben (nach der Rückfrage auf der Karte). */
    fun trennen() {
        viewModelScope.launch { konto.trennen() }
    }

    fun darstellungSetzen(d: Darstellung) = darstellungen.setzen(d)

    fun farbweltSetzen(w: Farbwelt) = darstellungen.farbweltSetzen(w.name)

    fun stilSetzen(s: FoodyStil) = darstellungen.stilSetzen(s.name)

    fun stilVarianteSetzen(v: StilVariante) = darstellungen.stilVarianteSetzen(v.name)

    fun stilAkzentSetzen(a: StilAkzent) = darstellungen.stilAkzentSetzen(a.name)

    fun shamisenSetzen(an: Boolean) = darstellungen.shamisenSetzen(an)

    /** Wirkt sofort für alle Scan-Einstiege (Tagebuch, Zutateneditor, „Neue Zutat“). */
    fun onlineSucheSetzen(an: Boolean) = scan.setzen(an)

    /** Wirkt sofort für den Foto-Knopf im Tagebuch; gilt nur für dieses Gerät. */
    fun fotoErkennungSetzen(an: Boolean) = erkennung.setzen(an)

    /** Kopiert die beiden gewählten Modelldateien (bei 2,95 GB dauert das eine Weile); Ergebnis als Meldung. */
    fun modellInstallieren(uris: List<Uri>) = starten(Aktion.MODELL_INSTALLIEREN) {
        modellMeldung(modell.importieren(uris.map(Uri::toString)))
    }

    /**
     * Ergebnis der Erlaubnis-Anfrage von Health Connect: erteilt → einschalten (die letzten 30 Tage werden geschrieben),
     * abgelehnt → der Schalter bleibt aus, darunter der Hinweis mit dem Weg zu Health Connect.
     */
    fun gesundheitErlaubnis(erteilt: Set<String>) {
        val ja = ERLAUBNIS_ERNAEHRUNG in erteilt
        saved[GESUNDHEIT_ABGELEHNT] = !ja
        if (ja) viewModelScope.launch { gesundheit.einschalten() }
    }

    /** Schalter aus: Foody schreibt nicht mehr, was in Health Connect steht, bleibt. */
    fun gesundheitAusschalten() {
        saved[GESUNDHEIT_ABGELEHNT] = false
        gesundheit.ausschalten()
    }

    /** Die Seite kommt nach vorn (etwa aus den Einstellungen von Health Connect): Erlaubnis neu prüfen. */
    fun gesundheitPruefen() {
        viewModelScope.launch { if (gesundheit.erlaubnisPruefen()) saved[GESUNDHEIT_ABGELEHNT] = false }
    }

    /** „Foody-Daten aus Health Connect löschen“ (nach der Rückfrage); Ergebnis als Meldung. */
    fun gesundheitLoeschen() {
        viewModelScope.launch {
            kanal.send(
                when (gesundheit.foodyDatenLoeschen()) {
                    HcLoeschErgebnis.GELOESCHT -> "Foody-Daten in Health Connect gelöscht"
                    HcLoeschErgebnis.OHNE_ERLAUBNIS -> "Ohne Erlaubnis kann Foody in Health Connect nichts löschen"
                    HcLoeschErgebnis.FEHLER -> "Löschen in Health Connect fehlgeschlagen"
                },
            )
        }
    }

    fun modellEntfernen() = starten(Aktion.MODELL_ENTFERNEN) {
        modell.entfernen()
        "Modell entfernt"
    }

    /** Schalter „Tagesziel aus Sanitas“; das eigene Ziel bleibt gespeichert. */
    fun sanitasSetzen(an: Boolean) = sanitas.setzen(an)

    /** Die Seite kommt nach vorn (etwa nach einem Update von Sanitas): neu lesen, wenn eingeschaltet. */
    fun sanitasAuffrischen() {
        sanitas.anstossen()
    }

    /** Prüft die Eingabe beim Tippen, ohne zu speichern. Leer = kein Ziel; Tausenderpunkte und Leerzeichen erlaubt. */
    fun tageszielEingabe(text: String): Boolean = tageszielLesen(text) != null

    /** Geschlecht für die Referenzwerte (`null` = „Keine Angabe“); die Altersgruppe bleibt, wie sie ist. */
    fun geschlechtSetzen(g: Geschlecht?) {
        viewModelScope.launch { profile.geschlechtSetzen(g) }
    }

    /** Altersgruppe für die Referenzwerte (`null` = „Keine Angabe“); das Geschlecht bleibt, wie es ist. */
    fun altersgruppeSetzen(a: Altersgruppe?) {
        viewModelScope.launch { profile.altersgruppeSetzen(a) }
    }

    /** Speichert das eigene Ziel bei „Fertig“ oder beim Verlassen der Seite; `false` = ungültig, nichts gespeichert. */
    fun tageszielSpeichern(text: String): Boolean {
        val gelesen = tageszielLesen(text) ?: return false
        ziel.setzen(gelesen.kcal)
        return true
    }

    fun dateiname(): String = "foody-sicherung-${LocalDate.now(clock)}.zip"

    fun sicherungErstellen(uri: Uri) = starten(Aktion.ERSTELLEN) {
        dateiSchreiben(uri, "w") { sicherung.schreiben(it) }
        "Sicherung gespeichert"
    }

    /** Beginn der Tabelle; liegt er nach dem Ende, rückt das Ende mit. */
    fun tabelleVonSetzen(tag: LocalDate) {
        val bis = zustand.value.tabelle.bis
        saved[TABELLE_VON] = tag.toString()
        if (bis != null && bis < tag) saved[TABELLE_BIS] = tag.toString()
    }

    /** Ende der Tabelle; liegt es vor dem Beginn, rückt der Beginn mit. */
    fun tabelleBisSetzen(tag: LocalDate) {
        val von = zustand.value.tabelle.von
        saved[TABELLE_BIS] = tag.toString()
        if (von != null && von > tag) saved[TABELLE_VON] = tag.toString()
    }

    /** Wieder vom ersten bis zum letzten Eintrag. */
    fun tabelleAlles() {
        saved[TABELLE_VON] = null
        saved[TABELLE_BIS] = null
    }

    /** „foody-tagebuch-2026-11-01-bis-2026-12-23.csv“ mit dem Zeitraum der Tabelle. */
    fun tabelleDateiname(): String = zustand.value.tabelle.let { "foody-tagebuch-${it.von}-bis-${it.bis}.csv" }

    /** Schreibt das Tagebuch im gewählten Zeitraum als CSV-Tabelle (Regel 59) nach [uri]. */
    fun tabelleErstellen(uri: Uri) = starten(Aktion.TABELLE) {
        val eintraege = tagebuch.zwischen(tabelleVon.value.alsTag() ?: LocalDate.MIN, tabelleBis.value.alsTag() ?: LocalDate.MAX).first()
        // „wt“: Wer eine vorhandene, längere Tabelle überschreibt, soll keine alten Zeilen am Ende behalten
        dateiSchreiben(uri, "wt") { it.write(tabelleText(eintraege).toByteArray()) }
        "Tabelle gespeichert: ${eintraegeText(eintraege.size)}"
    }

    /** Schreibt mit [inhalt] in die Datei aus dem Dateidialog; [modus] wie bei `openOutputStream`. */
    private suspend fun dateiSchreiben(uri: Uri, modus: String, inhalt: suspend (OutputStream) -> Unit) {
        try {
            withContext(Dispatchers.IO) {
                val aus = kontext.contentResolver.openOutputStream(uri, modus) ?: error("Datei lässt sich nicht öffnen")
                aus.use { inhalt(it) }
            }
        } catch (e: Throwable) {
            // Gescheitert oder abgebrochen: keine halbe Datei liegen lassen, die wie eine gültige aussieht
            withContext(NonCancellable + Dispatchers.IO) { halbeDateiEntfernen(uri) }
            throw e
        }
    }

    /** Bestmöglich: Dokument über SAF löschen, eine `file:`-Uri direkt. */
    private fun halbeDateiEntfernen(uri: Uri) {
        runCatching {
            if (uri.scheme == ContentResolver.SCHEME_FILE) {
                uri.path?.let { File(it).delete() }
            } else {
                DocumentsContract.deleteDocument(kontext.contentResolver, uri)
            }
        }
    }

    fun wiederherstellen(uri: Uri) = starten(Aktion.WIEDERHERSTELLEN) {
        val ergebnis = withContext(Dispatchers.IO) {
            kontext.contentResolver.openInputStream(uri)?.use { sicherung.lesen(it) }
        }
        ergebnis?.let(::importMeldung) ?: "Die Datei lässt sich nicht öffnen"
    }

    /** Benennt die Vorlage [id] um (Regel 52); ein leerer Name ändert nichts. */
    fun vorlageUmbenennen(id: String, name: String) {
        viewModelScope.launch { vorlagen.umbenennen(id, name) }
    }

    /** Löscht die Vorlage [id]; die Einträge im Tagebuch bleiben. */
    fun vorlageLoeschen(id: String) {
        viewModelScope.launch { vorlagen.loeschen(id)?.let { kanal.send("Vorlage „${it.name}“ gelöscht") } }
    }

    /** Leert die Lücken-Liste (Einstellungen › Daten). */
    fun erfolgloseSuchenLeeren() {
        viewModelScope.launch {
            try {
                luecken.leeren()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                kanal.send("Liste nicht geleert: ${e.message ?: "unbekannter Fehler"}")
            }
        }
    }

    fun allesLoeschen() = starten(Aktion.LOESCHEN) {
        when (sicherung.allesLoeschen()) {
            LoeschErgebnis.Fertig -> "Alle Daten gelöscht"
            LoeschErgebnis.SyncAktiv -> ERST_TRENNEN
        }
    }

    /**
     * Führt eine Aktion aus, solange keine andere läuft. Fehler (Datei nicht lesbar, Cloud-Datei offline, Speicher voll)
     * werden zur Meldung statt den Prozess zu beenden.
     */
    private fun starten(aktion: Aktion, arbeit: suspend () -> String) {
        if (!laufend.compareAndSet(null, aktion)) return
        viewModelScope.launch {
            try {
                val meldung = try {
                    arbeit()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    fehlerMeldung(aktion, e)
                }
                kanal.send(meldung)
            } finally {
                laufend.value = null
            }
        }
    }

    private fun fehlerMeldung(aktion: Aktion, e: Exception): String = when (aktion) {
        Aktion.ERSTELLEN -> "Sicherung fehlgeschlagen: ${e.message ?: "unbekannter Fehler"}"
        Aktion.TABELLE -> "Tabelle nicht gespeichert: ${e.message ?: "unbekannter Fehler"}"
        Aktion.WIEDERHERSTELLEN -> "Die Datei lässt sich nicht öffnen"
        Aktion.LOESCHEN -> "Löschen fehlgeschlagen: ${e.message ?: "unbekannter Fehler"}"
        Aktion.MODELL_INSTALLIEREN -> MODELL_FEHLER
        Aktion.MODELL_ENTFERNEN -> "Entfernen fehlgeschlagen: ${e.message ?: "unbekannter Fehler"}"
    }
}

private fun ModellDateien.Stand.bytes(): Long? = (this as? ModellDateien.Stand.Bereit)?.bytes

/** Schlüssel im `SavedStateHandle`: Hinweis nach abgelehnter Erlaubnis von Health Connect. */
private const val GESUNDHEIT_ABGELEHNT = "gesundheitAbgelehnt"

/** Schlüssel im `SavedStateHandle`: gewählter Zeitraum der Tabelle (ISO-Datum), ohne Wahl leer. */
private const val TABELLE_VON = "tabelleVon"
private const val TABELLE_BIS = "tabelleBis"

private fun String?.alsTag(): LocalDate? = this?.let(LocalDate::parse)

private val AM_UM = DateTimeFormatter.ofPattern("d.M.yyyy 'um' HH:mm")

/** Statuszeile des Abschnitts „Health Connect“; [zone] für die Uhrzeit des letzten Schreibens. */
internal fun gesundheitStatusText(s: GesundheitStatus, zone: ZoneId): String = when (s) {
    is GesundheitStatus.NichtVerfuegbar -> "Nicht verfügbar"
    GesundheitStatus.Aus -> "Aus"
    GesundheitStatus.ErlaubnisFehlt -> "Erlaubnis fehlt"
    is GesundheitStatus.Fehler -> "Fehler: ${s.text}. Foody versucht es wieder."
    is GesundheitStatus.Bereit -> s.zuletztGeschrieben?.let { "Zuletzt geschrieben am ${Instant.ofEpochMilli(it).atZone(zone).format(AM_UM)}" }
        ?: "An, noch nichts geschrieben"
}

/** Gelesenes Tagesziel; [kcal] `null` = kein Ziel. */
internal data class Ziel(val kcal: Int?)

/** `null` = ungültig; sonst das Ziel. Leer = kein Ziel; Tausenderpunkte und Leerzeichen erlaubt. */
internal fun tageszielLesen(text: String): Ziel? {
    val ziffern = text.replace(".", "").replace(" ", "").trim()
    if (ziffern.isEmpty()) return Ziel(null)
    return ziffern.toIntOrNull()?.takeIf { it in TAGESZIEL_MIN..TAGESZIEL_MAX }?.let(::Ziel)
}

/** Zucker-Richtwert zum eingegebenen Ziel (Regel 36), ohne Ziel 50 g; `null` bei ungültiger Eingabe. */
internal fun zuckerZumZiel(text: String): String? = tageszielLesen(text)?.let { zuckerHinweis(zuckerRichtwert(it.kcal)) }
