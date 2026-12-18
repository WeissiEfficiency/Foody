package de.foody.domain

import java.util.Locale

/** Wie gut ein Name zur Eingabe passt (Regel 44); in dieser Reihenfolge, das Beste zuerst. */
enum class Trefferart {
    /** Der Name (ohne Zusatz nach Komma oder Klammer) ist die Eingabe: „Reis (roh)“ zu „Reis“, „Hafer Flocken“ zu „Haferflocken“. */
    GLEICH,

    /** Der Name beginnt mit der Eingabe als ganzem Wort: „Milch 3,5 %“. */
    WORTANFANG,

    /** Der Name beginnt mit der Eingabe: „Milchreis“, „Müsli-Riegel“. */
    ANFANG,

    /** Ein späteres Wort beginnt mit der Eingabe: „Fettarme Milch“; bei mehreren Wörtern passen alle einzeln. */
    WORT,

    /** Die Eingabe steckt in einem Wort des Namens: „Buttermilch“. */
    TEIL,

    /** Mit Tippfehler: ab vier Zeichen ein Fehler, ab acht zwei („Bananne“, „Mozarela“). */
    AEHNLICH,
}

/**
 * Ein Treffer zum Ordnen: [wert] ist, was die Liste zeigt; [oft] wie oft schon gegessen; [ausKatalog] aus dem eigenen
 * Katalog statt aus dem BLS; [vorrang] steht bei gleicher Art ganz vorn (bevorzugter Eintrag eines regionalen Namens).
 */
data class Suchkandidat<T>(
    val wert: T,
    val art: Trefferart,
    val oft: Int = 0,
    val ausKatalog: Boolean = true,
    val name: String,
    val vorrang: Boolean = false,
)

/**
 * Rang und Reihenfolge der Suche (Regel 44, V4): Namen werden ohne Groß/klein und ohne Umlautpunkte verglichen
 * (ä = a, ß = ss), Wörter über Leerzeichen und Bindestrich hinweg zusammengezogen („hafer flocken“ = „haferflocken“).
 * Kein Ähnlichkeitsvergleich zum Zusammenführen (Invariante 7): Ähnliche Treffer sind nur ein Angebot, der Nutzer wählt.
 */
object Suchrang {
    /** Ab so vielen Zeichen ist ein Tippfehler erlaubt, ab [ZWEI_FEHLER] zwei. */
    private const val TIPPFEHLER_AB = 4
    private const val ZWEI_FEHLER = 8

    /** Ähnliche Treffer kommen nur dazu, wenn es weniger echte gibt. */
    const val AEHNLICHE_UNTER = 3

    /** Kürzere Wörter zählen weder für den Ersatz noch als eigenes Suchwort (Zahlen zählen immer). */
    private const val MIN_WORT = 2
    private const val MIN_ERSATZ = 3

    private val TRENNER = Regex("""[^\p{L}\p{N}]+""")
    private val LEERRAUM = Regex("""\s+""")

    /** Ende des Kopfs: Komma (nicht das in „1,5“) oder Klammer. */
    private val KOPF_ENDE = Regex(""",(?!\d)|[(\[]""")

    /** Rang von [name] zur [eingabe]; `null`, wenn er nicht passt. */
    fun rang(name: String, eingabe: String): Trefferart? = rang(Suchname(name), woerter(eingabe).map { listOf(it) })

    /** Wie [rang] mit dem schon zerlegten [name]. */
    fun rang(name: String, alternativen: List<List<String>>): Trefferart? = rang(Suchname(name), alternativen)

    /**
     * Rang mit Alternativen je Wort ([alternativen], schon normalisiert, etwa regionale Namen): Jedes Wort muss mit
     * einer seiner Alternativen passen. Bei mehreren Wörtern zählt das Ganze zusammengezogen, sonst das schlechteste
     * Wort, mindestens [Trefferart.WORT]; ein Tippfehler im Ganzen nur, wenn die Wörter einzeln nicht passen.
     */
    fun rang(name: Suchname, alternativen: List<List<String>>): Trefferart? {
        if (alternativen.isEmpty()) return null
        val ganz = if (alternativen.size > 1) name.rang(alternativen.joinToString("") { it.first() }) else null
        if (ganz != null && ganz != Trefferart.AEHNLICH) return ganz
        val je = alternativen.map { alt -> alt.mapNotNull { name.rang(it) }.minOrNull() ?: return ganz }
        val schlechtestes = je.max()
        return if (alternativen.size > 1) maxOf(schlechtestes, Trefferart.WORT) else schlechtestes
    }

    /**
     * Wörter für den Ersatzvorschlag, wenn mehrere Wörter zusammen nichts finden: jedes für sich, hinten zuerst (das
     * Produktwort steht meist hinter der Marke: „Barilla Spaghetti“ → „Spaghetti“, „Barilla“), wie getippt. Ein Wort
     * allein hat keinen.
     */
    fun ersatzWoerter(eingabe: String): List<String> {
        val w = eingabe.split(TRENNER).filter { it.length >= MIN_ERSATZ }
        return if (w.size < 2) emptyList() else w.reversed().distinctBy { normal(it) }
    }

    /**
     * Gemeinsame Reihenfolge: Art, dann oft Gegessenes, dann Katalog vor BLS, dann der bevorzugte Eintrag eines
     * regionalen Namens, dann kürzere und alphabetisch. Ähnliche (Tippfehler) nur, wenn es weniger als
     * [AEHNLICHE_UNTER] andere gibt.
     */
    fun <T> ordnen(kandidaten: List<Suchkandidat<T>>): List<Suchkandidat<T>> {
        val echte = kandidaten.count { it.art != Trefferart.AEHNLICH }
        return kandidaten.filter { it.art != Trefferart.AEHNLICH || echte < AEHNLICHE_UNTER }.sortedWith(
            compareBy<Suchkandidat<T>> { it.art }
                .thenByDescending { it.oft }
                .thenByDescending { it.ausKatalog }
                .thenByDescending { it.vorrang }
                .thenBy { it.name.length }
                .thenBy { it.name.lowercase(Locale.GERMAN) },
        )
    }

    /**
     * Begriff, unter dem eine erfolglose Suche gezählt wird (Regel 45, V10): klein, Leerraum zusammengezogen, wie getippt
     * (Umlaute bleiben); `null` unter zwei Zeichen.
     */
    fun lueckenBegriff(suche: String): String? =
        suche.trim().replace(LEERRAUM, " ").lowercase(Locale.GERMAN).takeIf { it.length >= MIN_WORT }

    /**
     * Normalisierte Wörter der Eingabe: ab zwei Zeichen, Zahlen auch einstellig („Milch 1,5“). Bindestrich trennt hier;
     * mehrere Wörter zählen auch zusammengezogen.
     */
    fun woerter(text: String): List<String> =
        normal(text).split(TRENNER).filter { it.length >= MIN_WORT || (it.isNotEmpty() && it.all(Char::isDigit)) }

    /** Klein, ohne Umlautpunkte, ß als ss. */
    fun normal(text: String): String = text.lowercase(Locale.GERMAN)
        .replace('ä', 'a').replace('ö', 'o').replace('ü', 'u').replace("ß", "ss")

    /**
     * Ein Name, einmal zerlegt (zum Zwischenspeichern, etwa für den BLS): [kopf] = bis zum ersten Komma oder zur ersten
     * Klammer (ein Komma zwischen Ziffern zählt nicht).
     */
    class Suchname(roh: String) {
        private val alleWoerter: List<String> = teile(roh)
        private val kopf: List<String> = teile(roh.split(KOPF_ENDE).first())
        private val kopfZusammen = kopf.joinToString("")
        private val kopfAnfaenge = (1 until kopf.size).map { k -> kopf.take(k).joinToString("") }
        private val spaetere = (1 until alleWoerter.size).map { i -> alleWoerter.drop(i).joinToString("") }

        internal fun rang(eingabe: String): Trefferart? {
            if (eingabe.isEmpty()) return null
            return when {
                kopfZusammen == eingabe -> Trefferart.GLEICH
                eingabe in kopfAnfaenge -> Trefferart.WORTANFANG
                kopfZusammen.startsWith(eingabe) -> Trefferart.ANFANG
                spaetere.any { it.startsWith(eingabe) } -> Trefferart.WORT
                alleWoerter.any { eingabe in it } -> Trefferart.TEIL
                aehnlich(eingabe) -> Trefferart.AEHNLICH
                else -> null
            }
        }

        /**
         * Tippfehler-Toleranz: Die Eingabe gleicht dem Anfang eines Wortes oder des zusammengezogenen Kopfs bis auf
         * erlaubte Fehler; sonst nicht über Wortgrenzen hinweg („Milka“ ist nicht „mit Käse“). Zahlen müssen stimmen:
         * Mit einer Ziffer in der Eingabe gibt es keine Toleranz („Milch 1,5“ ist nicht „Milch 3,5 %“).
         */
        private fun aehnlich(eingabe: String): Boolean {
            if (eingabe.length < TIPPFEHLER_AB || eingabe.any(Char::isDigit)) return false
            val erlaubt = if (eingabe.length >= ZWEI_FEHLER) 2 else 1
            return (alleWoerter + kopfZusammen).any { wort ->
                (eingabe.length - erlaubt..eingabe.length + erlaubt).any { l ->
                    l in 1..wort.length && abstand(eingabe, wort.substring(0, l)) <= erlaubt
                }
            }
        }

        /** Wörter des Namens; ein Bindestrich verbindet („Müsli-Riegel“ ist ein Wort). */
        private fun teile(text: String): List<String> =
            normal(text).replace("-", "").split(TRENNER).filter { it.isNotEmpty() }
    }

    /** Editierabstand mit Vertauschung benachbarter Zeichen (optimal string alignment). */
    internal fun abstand(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val kosten = if (a[i - 1] == b[j - 1]) 0 else 1
                d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + kosten)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
            }
        }
        return d[a.length][b.length]
    }
}
