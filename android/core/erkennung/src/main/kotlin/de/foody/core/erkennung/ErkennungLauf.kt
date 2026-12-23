package de.foody.core.erkennung

import androidx.lifecycle.SavedStateHandle
import de.foody.domain.FotoVorschlag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Zustand des Foto-Knopfs ohne Oberfläche (Phase 3 zeichnet ihn). */
data class ErkennungZustand(
    /** Eine Erkennung läuft: Fortschritt mit „Abbrechen“ statt Knopf. */
    val laeuft: Boolean = false,
    /** Hinweis nach einer Erkennung ohne Vorschlag; `null`: keiner. */
    val meldung: String? = null,
    /** Datei des Kamerafotos, solange die Kamera offen ist. */
    val fotoPfad: String? = null,
    /**
     * Sofort-Start mit Foto (Widget „KI-Foto“, Knopf einer Heute-Szene): Die Seite soll gleich die Kamera öffnen, sobald
     * sie aufgeräumt hat (einmal, dann [ErkennungLauf.kameraAnfrageErledigt]).
     */
    val kameraAngefragt: Boolean = false,
)

/**
 * Ablauf hinter dem Foto-Knopf, gehalten vom ViewModel (wie `ScanLauf`): Die Erkennung läuft in [scope]
 * (`viewModelScope`) und bricht beim Drehen nicht ab. Bild, Hinweis und Kamerafoto liegen in [gespeichert]; endet der Prozess
 * mitten in der Erkennung, startet sie beim nächsten Mal von selbst neu. Ein Vorschlag geht an [onVorschlag] (füllt
 * die freien Felder vor), sonst steht eine Meldung da.
 */
class ErkennungLauf(
    private val erkenner: MahlzeitErkenner,
    private val scope: CoroutineScope,
    private val gespeichert: SavedStateHandle,
    private val onVorschlag: suspend (FotoVorschlag) -> Unit,
) {
    private val _zustand = MutableStateFlow(
        ErkennungZustand(meldung = gespeichert[MELDUNG], fotoPfad = gespeichert[FOTO], kameraAngefragt = gespeichert[ANFRAGE] ?: false),
    )
    val zustand: StateFlow<ErkennungZustand> = _zustand.asStateFlow()

    private var arbeit: Job? = null

    init {
        gespeichert.get<String>(BILD)?.let { starten(FotoAuftrag(it, gespeichert[HINWEIS] ?: "")) }
    }

    /** Die Kamera soll aufgehen, sobald die Seite bereit ist; übersteht Drehen und Prozessende bis dahin. */
    fun kameraAnfragen() = anfrage(true)

    /** Angenommen (vor dem Start der Kamera, damit ein Neuaufbau sie nicht noch einmal öffnet) oder verworfen. */
    fun kameraAnfrageErledigt() = anfrage(false)

    private fun anfrage(an: Boolean) {
        gespeichert[ANFRAGE] = an
        _zustand.value = _zustand.value.copy(kameraAngefragt = an)
    }

    fun kameraGestartet(pfad: String) {
        gespeichert[FOTO] = pfad
        _zustand.value = _zustand.value.copy(fotoPfad = pfad)
    }

    /** Die Kamera ist zurück: liefert den Pfad ihres Fotos (falls einer gemerkt war) und vergisst ihn. */
    fun kameraZurueck(): String? = _zustand.value.fotoPfad.also {
        gespeichert.remove<String>(FOTO)
        _zustand.value = _zustand.value.copy(fotoPfad = null)
    }

    /**
     * Erkennt das Foto [bildUri]. Läuft schon eine, passiert nichts. Das Foto bleibt liegen: Ein Kamerafoto gehört danach
     * zum Eintrag, aufgeräumt wird es mit ihm.
     */
    fun erkennen(bildUri: String) {
        if (arbeit?.isActive == true) return
        starten(FotoAuftrag(bildUri))
    }

    /** Erkennt das Foto [bildUri] noch einmal, jetzt mit dem [hinweis] des Nutzers; eine laufende Erkennung bricht dafür ab. */
    fun mitHinweis(bildUri: String, hinweis: String) {
        abbrechen()
        starten(FotoAuftrag(bildUri, hinweis))
    }

    fun abbrechen() {
        arbeit?.cancel()
    }

    /**
     * Startet die Erkennung als [arbeit]. Eine abgebrochene endet oft erst später (die native Seite rechnet zu Ende);
     * läuft bis dahin schon eine neue, lässt ihr Ende Bild und „läuft“ der neuen stehen. Erst zugewiesen, dann gestartet: Auf `Dispatchers.Main.immediate` liefe sie sonst schon vor der Zuweisung.
     */
    private fun starten(auftrag: FotoAuftrag) {
        gespeichert[BILD] = auftrag.bildUri
        gespeichert[HINWEIS] = auftrag.hinweis
        meldung(null)
        _zustand.value = _zustand.value.copy(laeuft = true)
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                when (val status = erkenner.erkennen(auftrag)) {
                    is ErkennungStatus.Erkannt -> onVorschlag(status.vorschlag)
                    else -> meldung(ErkennungTexte.meldung(status))
                }
            } finally {
                if (arbeit === coroutineContext[Job]) {
                    gespeichert.remove<String>(BILD)
                    gespeichert.remove<String>(HINWEIS)
                    _zustand.value = _zustand.value.copy(laeuft = false)
                }
            }
        }
        arbeit = job
        job.start()
    }

    private fun meldung(text: String?) {
        gespeichert[MELDUNG] = text
        _zustand.value = _zustand.value.copy(meldung = text)
    }

    private companion object {
        const val BILD = "fotoErkennung.bild"
        const val HINWEIS = "fotoErkennung.hinweis"
        const val FOTO = "fotoErkennung.kamera"
        const val MELDUNG = "fotoErkennung.meldung"
        const val ANFRAGE = "fotoErkennung.kameraAnfrage"
    }
}

/** Beschriftungen und Meldungen der Fotoerkennung. */
object ErkennungTexte {
    const val GALERIE = "Aus der Galerie"
    const val LAEUFT = "Erkennt das Foto … (meist unter einer Minute)"
    const val ABBRECHEN = "Abbrechen"

    /** Feld und Knopf neben dem Foto: Was der Nutzer sagt, verbessert die Schätzung am meisten (ADR 0017). */
    const val HINWEIS_FELD = "Was ist drauf? (optional)"
    const val HINWEIS_BEISPIEL = "z. B. Reis, Hähnchen, Brokkoli"
    const val MIT_HINWEIS = "Mit Hinweis erkennen"

    /** Unter der geschätzten Menge. */
    const val GEWOGEN = "Gewogen? Hier eintragen, die kcal rechnen mit."
    const val BITTE_PRUEFEN = "Geschätzt aus dem Foto – bitte prüfen"
    const val WIE_LETZTES_MAL = "Wie beim letzten Mal – bitte prüfen"

    /** Herkunft der Felder mit Werten aus dem Foto (für TalkBack). */
    const val FELD_GESCHAETZT = "geschätzt aus dem Foto, bitte prüfen"
    const val FELD_WIE_LETZTES_MAL = "vorausgefüllt wie beim letzten Mal, bitte prüfen"

    const val KEIN_MODELL = "Kein Modell für die Fotoerkennung installiert (Einstellungen)."
    const val ZU_WENIG_SPEICHER = "Zu wenig freier Arbeitsspeicher. Andere Apps schließen und noch einmal versuchen."
    const val ZEITLIMIT = "Die Erkennung hat zu lange gedauert. Noch einmal versuchen."
    const val UNLESBAR = "Auf dem Foto wurde nichts erkannt. Bitte von Hand eintragen."
    const val FEHLER = "Die Erkennung hat nicht geklappt. Bitte von Hand eintragen."

    fun meldung(status: ErkennungStatus): String? = when (status) {
        is ErkennungStatus.Erkannt -> null
        ErkennungStatus.KeinModell -> KEIN_MODELL
        ErkennungStatus.ZuWenigSpeicher -> ZU_WENIG_SPEICHER
        ErkennungStatus.Zeitlimit -> ZEITLIMIT
        ErkennungStatus.Unlesbar -> UNLESBAR
        ErkennungStatus.Fehler -> FEHLER
    }
}
