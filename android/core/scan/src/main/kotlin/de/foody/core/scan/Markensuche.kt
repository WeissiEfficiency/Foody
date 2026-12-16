package de.foody.core.scan

import de.foody.domain.Suchrang
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Markensuche (V5, Regel 46): fragt Open Food Facts nach Produkten zum Suchtext – nur mit eingeschalteter
 * Online-Produktsuche und höchstens [MAX_JE_MINUTE] Anfragen je Minute (Grenze von Open Food Facts). Gefundenes bleibt
 * für die letzten [MERKEN] Suchtexte im Speicher, solange die App läuft; dieselbe Suche geht dann nicht noch einmal
 * hinaus. Zeichen, die die Suche als Abfragesprache läse („(“, „:“, „!“ …), werden zu Leerzeichen. Eine für die ganze
 * App (`ScanModul`), damit die Grenze über alle Bildschirme gilt. [zeit] in ms, monoton (nicht die Wanduhr).
 */
class Markensuche(
    private val suche: ProduktSuche,
    private val online: OnlineSucheErlaubt,
    private val zeit: () -> Long,
) {
    private val sperre = Mutex()
    private val anfragen = ArrayDeque<Long>()
    private val gemerkt = object : LinkedHashMap<String, ProduktSuche.NamenAntwort.Gefunden>(MERKEN, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ProduktSuche.NamenAntwort.Gefunden>) = size > MERKEN
    }

    suspend fun suchen(text: String): ProduktSuche.NamenAntwort {
        if (!online.erlaubt()) return ProduktSuche.NamenAntwort.Aus
        val schluessel = Suchrang.lueckenBegriff(text.replace(ABFRAGEZEICHEN, " ")) ?: return ProduktSuche.NamenAntwort.Gefunden(emptyList())
        sperre.withLock {
            gemerkt[schluessel]?.let { return it }
            val jetzt = zeit()
            while (anfragen.isNotEmpty() && jetzt - anfragen.first() >= MINUTE_MS) anfragen.removeFirst()
            if (anfragen.size >= MAX_JE_MINUTE) return ProduktSuche.NamenAntwort.Gebremst
            anfragen.addLast(jetzt)
        }
        val antwort = suche.namen(schluessel)
        if (antwort is ProduktSuche.NamenAntwort.Gefunden) sperre.withLock { gemerkt[schluessel] = antwort }
        return antwort
    }

    companion object {
        /** Open Food Facts erlaubt 10 Suchen je Minute. */
        const val MAX_JE_MINUTE = 10
        const val MERKEN = 30
        private const val MINUTE_MS = 60_000L

        /** Sonderzeichen der Abfragesprache von Search-a-licious; „ja! (milch“ gäbe sonst Fehler 400. */
        private val ABFRAGEZEICHEN = Regex("""[+\-&|!(){}\[\]^"~*?:\\/]""")
    }
}
