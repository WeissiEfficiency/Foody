package de.foody.domain

import java.math.BigDecimal

/**
 * Ein Lebensmittel aus dem Bundeslebensmittelschlüssel (BLS 4.0, Max Rubner-Institut), Werte je 100 g. Ein fehlender
 * Nährstoff heißt „unbekannt“, nicht 0.
 */
data class BlsLebensmittel(val code: String, val name: String, val werte: Map<Nutrient, BigDecimal>)

/**
 * Ein Treffer der Suche. [vorschlagName]: so heißt die Zutat, wenn sie in den Katalog übernommen wird (ein regionaler
 * Name wie „Breze“, sonst der BLS-Name); [stueckG]: übliches Gewicht eines Stücks, falls bekannt.
 */
data class BlsTreffer(val lebensmittel: BlsLebensmittel, val vorschlagName: String, val stueckG: BigDecimal?)

/**
 * Regionaler oder umgangssprachlicher Name. [woerter]: Schreibweisen, wie getippt (normalisiert verglichen);
 * [suchwort]: Wort, das im BLS-Namen vorkommt; [bevorzugt]: BLS-Code, der ganz oben steht, mit [anzeigename] und
 * [stueckG] (übliche Größe, Näherung – im Katalog änderbar).
 */
private class Regionalname(
    val woerter: List<String>,
    val suchwort: String,
    val bevorzugt: String? = null,
    val anzeigename: String? = null,
    val stueckG: String? = null,
)

/**
 * Suche im BLS nach [Suchrang] (Regel 44), mit bairischen und österreichischen Namen („Breze“, „Semmel“, „Leberkas“,
 * „Fleischpflanzerl“). Zusammengesetztes aus zwei bekannten Namen („Leberkassemmel“) liefert die Treffer beider Teile.
 * Der Nutzer wählt den Treffer selbst; ähnliche Namen werden nie zusammengeführt (Invariante 7).
 */
object BlsSuche {
    private val regionalnamen = listOf(
        Regionalname(listOf("semmel", "semmeln", "semmerl", "weckle", "weckerl", "weck", "wecken", "schrippe", "schrippen"),
            "brötchen", bevorzugt = "B511000", stueckG = "60"),
        Regionalname(listOf("breze", "brezn", "brezen", "brezel", "brezeln", "bretzel", "laugenbreze", "laugenbrezel"),
            "laugengebäck", bevorzugt = "B723000", anzeigename = "Breze", stueckG = "80"),
        Regionalname(listOf("butterbreze", "butterbrezn", "butterbrezel"),
            "laugenbrezel mit butter", bevorzugt = "X061410", anzeigename = "Butterbreze", stueckG = "100"),
        Regionalname(listOf("leberkas", "leberkäs", "leberkäse", "fleischkas", "fleischkäs", "fleischkäse"),
            "leberkäse", bevorzugt = "W233000", anzeigename = "Leberkäse", stueckG = "100"),
        Regionalname(
            listOf("fleischpflanzerl", "fleischpflanzl", "pflanzerl", "fleischküchle", "fleischküchla", "fleischlaberl",
                "fleischlaibchen", "frikadelle", "frikadellen", "bulette", "buletten", "fleischklops", "fleischklöße"),
            "frikadelle", bevorzugt = "Y036122", anzeigename = "Fleischpflanzerl", stueckG = "100",
        ),
        Regionalname(listOf("weißwurst", "weisswurst", "weißwürste", "weisswürste", "weißwürscht"),
            "weißwurst", bevorzugt = "W224032", anzeigename = "Weißwurst", stueckG = "70"),
        Regionalname(listOf("obazda", "obatzda", "obatzter", "obazter"), "obatzter", bevorzugt = "M863000", anzeigename = "Obazda"),
        Regionalname(listOf("weißbier", "weissbier", "hefeweizen", "hefeweißbier"),
            "weizenbier", bevorzugt = "P151100", anzeigename = "Weißbier"),
        Regionalname(listOf("schweinsbraten"), "schweinebraten"),
        Regionalname(listOf("erdapfel", "erdäpfel"), "kartoffel"),
        Regionalname(listOf("topfen"), "quark"),
        Regionalname(listOf("schlagobers", "obers"), "sahne"),
        Regionalname(listOf("karfiol"), "blumenkohl"),
        Regionalname(listOf("paradeiser"), "tomate"),
        Regionalname(listOf("radi"), "rettich"),
        Regionalname(listOf("knödel", "knödl", "knedl"), "knödel"),
    )

    private val nachWort: Map<String, Regionalname> = buildMap {
        regionalnamen.forEach { r -> r.woerter.forEach { put(Suchrang.normal(it), r) } }
    }

    private val bevorzugt: Map<String, Regionalname> = regionalnamen.filter { it.bevorzugt != null }.associateBy { it.bevorzugt!! }

    /** Mindestens zwei Zeichen, sonst wäre fast alles ein Treffer. */
    private const val MIN_LAENGE = 2

    /** Ab so vielen Zeichen gilt ein angefangenes Wort schon für regionale Namen. */
    private const val MIN_ANFANG = 3

    /** Bis zu [max] Treffer für [eingabe] in der Reihenfolge von [gerankt]. */
    fun suchen(alle: List<BlsLebensmittel>, eingabe: String, max: Int = 20): List<BlsTreffer> = gerankt(alle, eingabe, max).map { it.wert }

    /** Zerlegte Namen zur zuletzt durchsuchten Liste; die Liste aus dem Auszug bleibt dieselbe. */
    @Volatile private var namen: Pair<List<BlsLebensmittel>, List<Suchrang.Suchname>>? = null

    private fun namenZu(alle: List<BlsLebensmittel>): List<Suchrang.Suchname> =
        namen?.takeIf { it.first === alle }?.second ?: alle.map { Suchrang.Suchname(it.name) }.also { namen = alle to it }

    /**
     * Bis zu [max] Treffer für [eingabe] mit ihrem Rang (Regel 44): der bevorzugte Eintrag eines regionalen Namens
     * vorn, sonst nach [Suchrang]; ein regionaler Name sucht mit seinem Suchwort weiter. [weiter] wird zwischendurch
     * aufgerufen und darf abbrechen (etwa bei neuer Eingabe).
     */
    fun gerankt(alle: List<BlsLebensmittel>, eingabe: String, max: Int = 20, weiter: () -> Unit = {}): List<Suchkandidat<BlsTreffer>> {
        val woerter = Suchrang.woerter(eingabe)
        if (woerter.isEmpty()) return emptyList()
        // Ein Wort aus zwei bekannten Namen („leberkassemmel“): die Treffer beider Teile nacheinander
        val teile = woerter.singleOrNull()?.let(::zerlegen)
        if (teile != null) {
            return teile.flatMap { gerankt(alle, it, max, weiter) }.distinctBy { it.wert.lebensmittel.code }.take(max)
        }
        // Genau getippter regionaler Name: Er steht für sein Suchwort, sein Eintrag gilt als gleich. Nur angefangen (oder
        // ein ganzes Wort wie „Butter“, mit dem ein regionaler Name beginnt): Was erst über ihn passt, zählt höchstens
        // wie ein Name, der mit der Eingabe beginnt; sein Eintrag steht dort vorn.
        fun suchwort(r: Regionalname) = Suchrang.woerter(r.suchwort).joinToString("")
        val stark = woerter.map { w -> (listOf(w) + listOfNotNull(nachWort[w]).map(::suchwort)).distinct() }
        val schwach = woerter.map { w -> (listOf(w) + regional(w).map(::suchwort)).distinct() }.takeIf { it != stark }
        val genau = woerter.mapNotNull { nachWort[it]?.bevorzugt }.toSet()
        val angefangen = woerter.flatMap { regional(it) }.mapNotNull { it.bevorzugt }.toSet() - genau
        val namen = namenZu(alle)
        val kandidaten = alle.indices.mapNotNull { i ->
            if (i % PRUEFEN_ALLE == 0) weiter()
            val l = alle[i]
            // Der bevorzugte Eintrag steht vorn, aber nur, wenn auch die übrigen Wörter passen
            val art = Suchrang.rang(namen[i], stark)
                ?: schwach?.let { Suchrang.rang(namen[i], it) }?.let { maxOf(it, Trefferart.ANFANG) }
                ?: return@mapNotNull null
            val vorrang = when (l.code) {
                in genau -> Trefferart.GLEICH
                in angefangen -> Trefferart.ANFANG
                else -> null
            }
            Suchkandidat(treffer(l), vorrang?.let { minOf(it, art) } ?: art, ausKatalog = false, name = l.name, vorrang = vorrang != null)
        }
        return Suchrang.ordnen(kandidaten).take(max)
    }

    /** So oft fragt [gerankt] nach, ob es weitergehen soll. */
    private const val PRUEFEN_ALLE = 500

    /** Treffer mit Vorschlagsname und Stückgewicht des regionalen Namens, falls [l] dessen bevorzugter Eintrag ist. */
    fun treffer(l: BlsLebensmittel): BlsTreffer {
        val r = bevorzugt[l.code]
        return BlsTreffer(l, r?.anzeigename ?: l.name, r?.stueckG?.let(::BigDecimal))
    }

    /**
     * Regionale Namen zu einem Wort: genau getroffen, sonst – ab [MIN_ANFANG] Zeichen, während noch getippt wird – alle,
     * deren Schreibweise damit beginnt („brez“ → Breze).
     */
    private fun regional(wort: String): List<Regionalname> {
        nachWort[wort]?.let { return listOf(it) }
        if (wort.length < MIN_ANFANG) return emptyList()
        return regionalnamen.filter { r -> r.woerter.any { Suchrang.normal(it).startsWith(wort) } }
    }

    /** Zerlegt ein Wort in zwei bekannte regionale Namen; sonst `null`. */
    private fun zerlegen(wort: String): List<String>? {
        if (wort in nachWort) return null
        for (i in MIN_LAENGE until wort.length - 1) {
            val vorne = wort.substring(0, i)
            val hinten = wort.substring(i)
            if (vorne in nachWort && hinten in nachWort) return listOf(vorne, hinten)
        }
        return null
    }
}
