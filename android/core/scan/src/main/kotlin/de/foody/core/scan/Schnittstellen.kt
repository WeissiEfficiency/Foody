package de.foody.core.scan

import de.foody.core.data.zutaten.Packungswerte
import de.foody.domain.ScanErgebnis

/** Liest einen Strichcode (EAN/UPC). */
fun interface StrichcodeLeser {
    suspend fun lesen(): StrichcodeStatus
}

sealed interface StrichcodeStatus {
    data class Gelesen(val code: String) : StrichcodeStatus
    data object Abgebrochen : StrichcodeStatus
    data object WirdGeladen : StrichcodeStatus
    data object Fehler : StrichcodeStatus
}

/** Erkennt die Nährwerttabelle auf einem Bild (Uri als Text, damit die Schnittstelle ohne Android-Typen testbar bleibt). */
fun interface TabellenScanner {
    suspend fun scan(bildUri: String): ScanStatus
}

sealed interface ScanStatus {
    data class Erkannt(val ergebnis: ScanErgebnis) : ScanStatus

    /** Das Erkennungsmodul wird gerade über die Play-Dienste geladen; der Download ist angestoßen. */
    data object WirdGeladen : ScanStatus
    data object Fehler : ScanStatus
}

/** Online-Produktsuche per Strichcode und, für die Markensuche (V5), per Name. */
fun interface ProduktSuche {
    suspend fun suche(code: String): Antwort

    /** Produkte zum Suchtext [text]; ohne eigene Umsetzung offline. */
    suspend fun namen(text: String): NamenAntwort = NamenAntwort.Offline

    sealed interface Antwort {
        data class Gefunden(val packung: Packungswerte) : Antwort
        data object Unbekannt : Antwort
        data object Offline : Antwort
    }

    sealed interface NamenAntwort {
        /** Eintragbare Treffer (mit Strichcode, Namen und Energie), in der Reihenfolge von Open Food Facts. */
        data class Gefunden(val treffer: List<Packungswerte>) : NamenAntwort
        data object Offline : NamenAntwort

        /** Die Online-Produktsuche ist aus: Es ging keine Anfrage hinaus. */
        data object Aus : NamenAntwort

        /** Zu viele Suchen in der letzten Minute (Grenze von Open Food Facts): Es ging keine Anfrage hinaus. */
        data object Gebremst : NamenAntwort
    }
}

/** Merkt Treffer aus Open Food Facts (`off_produkt`, Regel 46). */
fun interface ProduktGedaechtnis {
    suspend fun merken(p: Packungswerte)
}

/** Eine eigene Zutat, die einen Strichcode trägt. */
data class ZutatTreffer(val id: String, val name: String)

/** Eigene Zutaten mit gemerktem Strichcode. */
fun interface KatalogSuche {
    suspend fun mitStrichcode(code: String): ZutatTreffer?
}

/** Laufen Google-Play-Dienste? Ohne sie gibt es weder Code Scanner noch Texterkennung. */
fun interface PlayDienste {
    fun verfuegbar(): Boolean

    /** Scanner-Module im Hintergrund vorladen lassen (die Play-Dienste wählen den Zeitpunkt, z. B. im WLAN). */
    fun vorladen() {}
}

/** Dürfen Produktnummer und Suchtext an Open Food Facts gehen? (Einstellung „Online-Produktsuche“) */
fun interface OnlineSucheErlaubt {
    fun erlaubt(): Boolean
}

/** Ergebnis eines Scans für die Oberfläche. */
sealed interface ScanAusgang {
    /** Werte zum Vorausfüllen (Open Food Facts oder Foto). */
    data class Gefunden(val packung: Packungswerte) : ScanAusgang

    /** Die Zutat [id] („[name]“) trägt diesen [strichcode] schon. */
    data class ImKatalog(val id: String, val name: String, val strichcode: String) : ScanAusgang

    /** Strichcode gelesen, aber keine Werte – Foto anbieten; [strichcode] beim Speichern trotzdem merken. */
    data class NichtGefunden(val strichcode: String, val grund: Grund) : ScanAusgang

    /** Foto ohne erkennbare Nährwerttabelle. */
    data class KeineTabelle(val strichcode: String?) : ScanAusgang
    data object WirdGeladen : ScanAusgang
    data object NichtVerfuegbar : ScanAusgang
    data object Abgebrochen : ScanAusgang
    data object Fehler : ScanAusgang

    /** Warum ein gelesener Strichcode keine Werte brachte – bestimmt die Meldung. */
    enum class Grund { UNBEKANNT, OFFLINE, ONLINE_AUS }
}
