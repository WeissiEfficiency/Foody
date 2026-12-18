package de.foody.domain

/**
 * Keine Dubletten (V9): Vor dem Anlegen einer Zutat schlägt Foody eine vorhandene vor – mit gleichem Strichcode oder
 * sehr ähnlichem Namen. Nur ein Angebot (Invariante 7): Der Nutzer wählt, angelegt werden kann trotzdem.
 *
 * Namen werden wie in der Suche verglichen (ohne Groß/klein, ä = a, ß = ss, Satzzeichen trennen Wörter).
 */
object Dubletten {
    /** Wie nah sich zwei Namen sind, das Nächste zuerst. */
    enum class Naehe {
        /** Dieselben Wörter, auch in anderer Reihenfolge: „Natur Skyr“ = „Skyr, natur“. */
        GLEICH,

        /**
         * Der eine Name beginnt mit allen, mindestens zwei Wörtern des anderen: „Skyr Natur“ – „Skyr natur 0,2 %“; ein
         * einzelnes Wort reicht nicht („Reis“ ist nicht „Reis mit Hähnchen“).
         */
        ANFANG,

        /** Bis auf einen Tippfehler gleich (ab zehn Zeichen zwei); Zahlen müssen stimmen. */
        TIPPFEHLER,
    }

    /** Ab so vielen Zeichen (ohne Leerraum) zählt ein Tippfehler, ab [ZWEI_FEHLER] zwei. */
    private const val TIPPFEHLER_AB = 5
    private const val ZWEI_FEHLER = 10

    private val TRENNER = Regex("""[^\p{L}\p{N}]+""")

    /** Ein Name, einmal zerlegt (zum Zwischenspeichern für den ganzen Katalog). */
    class Name(roh: String) {
        internal val woerter: List<String> = Suchrang.normal(roh).split(TRENNER).filter { it.isNotEmpty() }
        internal val sortiert: List<String> = woerter.sorted()
        internal val zusammen: String = woerter.joinToString("")
        internal val ziffern: String = zusammen.filter(Char::isDigit)
    }

    /** [Naehe] von [a] und [b]; `null`, wenn sie sich nicht ähnlich genug sind. */
    fun naehe(a: String, b: String): Naehe? = naehe(Name(a), Name(b))

    /** [Naehe] zweier zerlegter Namen. */
    fun naehe(a: Name, b: Name): Naehe? {
        if (a.woerter.isEmpty() || b.woerter.isEmpty()) return null
        if (a.sortiert == b.sortiert) return Naehe.GLEICH
        val (kurz, lang) = if (a.woerter.size <= b.woerter.size) a.woerter to b.woerter else b.woerter to a.woerter
        if (kurz.size >= 2 && lang.take(kurz.size) == kurz) return Naehe.ANFANG
        val la = a.zusammen.length
        val lb = b.zusammen.length
        // Mehr als zwei Zeichen Längenunterschied sind nie ein Tippfehler: spart den Editierabstand für fast alle
        if (minOf(la, lb) < TIPPFEHLER_AB || kotlin.math.abs(la - lb) > 2 || a.ziffern != b.ziffern) return null
        val erlaubt = if (maxOf(la, lb) >= ZWEI_FEHLER) 2 else 1
        return Naehe.TIPPFEHLER.takeIf { Suchrang.abstand(a.zusammen, b.zusammen) <= erlaubt }
    }

    /**
     * Die vorhandene Zutat zu [name] und [strichcode]: zuerst eine mit gleichem Strichcode, sonst die mit dem nächsten
     * Namen ([naehe]; bei gleicher Nähe die erste). `null`, wenn keine passt.
     */
    fun <T> finden(name: String, strichcode: String?, kandidaten: List<T>, nameVon: (T) -> Name, codeVon: (T) -> String?): T? {
        if (!strichcode.isNullOrBlank()) kandidaten.firstOrNull { codeVon(it) == strichcode }?.let { return it }
        val gesucht = Name(name)
        if (gesucht.woerter.isEmpty()) return null
        var bester: T? = null
        var naechste = Int.MAX_VALUE
        for (k in kandidaten) {
            val n = naehe(gesucht, nameVon(k))?.ordinal ?: continue
            if (n < naechste) {
                bester = k
                naechste = n
                if (n == 0) break
            }
        }
        return bester
    }
}
