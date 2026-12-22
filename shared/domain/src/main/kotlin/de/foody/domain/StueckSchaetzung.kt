package de.foody.domain

import java.math.BigDecimal
import java.util.Locale

/**
 * Geschätztes Gewicht eines Stücks nach dem Namen, wenn die Zutat selbst keines kennt (BLS-Treffer wie „Döner Kebab, …“),
 * und das Wort dafür ([StueckWort], Regel 57). Grundlage: die Stückgewichte der Startdaten, die Zutaten mit Stückangabe aus
 * dem Rezeptkorpus und übliche Portionen von Fertiggerichten. Eine Näherung zum Anpassen – beim Eintragen änderbar, die
 * Zutat merkt sich den Wert.
 *
 * Verglichen wird nur der Kopf des Namens: ohne Klammern und bis zum ersten Komma (im BLS folgt danach die Zubereitung)
 * oder Wort wie „mit“, „in“, „und“ („Eintopf mit Speck“ ist kein Speck); vor einem Bindestrich steht nur ein Zusatz
 * („Quark-Plunder“). Wort für Wort, ohne Groß/klein: Ein Stichwort
 * trifft ein gleiches Wort; ab [MIN_ENDUNG] Zeichen auch das Ende eines zusammengesetzten Worts („Gemüsezwiebel“ →
 * „zwiebel“). Treffen mehrere, gilt das Gericht vor seinem Belag („Pizza Salami“) und der Belag vor Gemüse und Obst
 * („Joghurt Erdbeere“), bei gleichem [Rang] das längste („frühlingszwiebel“ vor „zwiebel“).
 */
object StueckSchaetzung {
    /** Kürzere Stichwörter („ei“) treffen nur als ganzes Wort, sonst wäre „Brei“ ein Ei. */
    private const val MIN_ENDUNG = 4

    /** Wer gewinnt, wenn ein Name mehrere Stichwörter enthält; der erste zuerst. */
    private enum class Rang { GERICHT, SONST, PFLANZE }

    private class Eintrag(val gramm: BigDecimal, val rang: Rang, val wort: StueckWort)

    private val eintraege: Map<String, Eintrag> = buildMap {
        fun eintrag(gramm: String, rang: Rang, wort: StueckWort, woerter: Array<out String>) =
            Eintrag(BigDecimal(gramm), rang, wort).let { e -> woerter.forEach { put(it, e) } }
        fun gericht(gramm: String, vararg woerter: String) = eintrag(gramm, Rang.GERICHT, StueckWort.STUECK, woerter)
        fun scheibe(gramm: String, vararg woerter: String) = eintrag(gramm, Rang.SONST, StueckWort.SCHEIBE, woerter)
        fun becher(gramm: String, vararg woerter: String) = eintrag(gramm, Rang.SONST, StueckWort.BECHER, woerter)
        fun pflanze(gramm: String, vararg woerter: String) = eintrag(gramm, Rang.PFLANZE, StueckWort.STUECK, woerter)
        fun sonst(gramm: String, vararg woerter: String) = eintrag(gramm, Rang.SONST, StueckWort.STUECK, woerter)
        // Fertiggerichte und Imbiss
        gericht("350", "döner", "doener", "dürüm", "dürum", "kebab", "pizza")
        gericht("250", "burger", "hamburger", "cheeseburger", "wrap")
        gericht("150", "hotdog", "currywurst", "frühlingsrolle")
        gericht("200", "leberkässemmel", "fischbrötchen", "sandwich")
        gericht("120", "muffin", "berliner", "krapfen", "donut")
        gericht("60", "brezelstange")
        gericht("50", "schokoriegel")
        gericht("25", "riegel", "müsliriegel")
        // Eier
        gericht("52", "ei", "eier", "hühnerei", "hühnereier", "vollei") // ohne Schale (V14)
        gericht("18", "eigelb")
        gericht("33", "eiweiß", "eiklar")
        // Gemüse
        pflanze("80", "zwiebel", "zwiebeln", "karotte", "karotten", "möhre", "möhren", "gelbe rübe", "gelbrübe")
        pflanze("250", "gemüsezwiebel", "gemüsezwiebeln")
        pflanze("15", "frühlingszwiebel", "frühlingszwiebeln", "lauchzwiebel", "lauchzwiebeln")
        pflanze("25", "schalotte", "schalotten")
        pflanze("4", "knoblauch", "knoblauchzehe", "knoblauchzehen", "zehe")
        pflanze("50", "knoblauchknolle")
        pflanze("100", "tomate", "tomaten", "petersilienwurzel", "rübe", "weiße rübe")
        pflanze("15", "cherrytomate", "cherrytomaten", "kirschtomate", "kirschtomaten")
        pflanze("150", "kartoffel", "kartoffeln", "pellkartoffel", "paprika", "paprikaschote", "paprikaschoten", "rote bete",
            "pastinake", "chicorée", "pak choi", "avocado")
        pflanze("300", "aubergine", "kohlrabi")
        pflanze("200", "zucchini", "lauch", "porree", "lauchstange", "porreestange")
        pflanze("25", "schnittlauch")
        pflanze("50", "bärlauch")
        pflanze("400", "gurke", "salatgurke", "brokkoli", "suppengrün")
        pflanze("40", "gewürzgurke", "gewürzgurken", "staudensellerie")
        pflanze("600", "knollensellerie", "sellerie", "sellerieknolle")
        pflanze("800", "wirsing", "chinakohl")
        pflanze("1000", "weißkohl", "rotkohl", "blaukraut")
        pflanze("500", "eisbergsalat")
        pflanze("300", "blattsalat", "kopfsalat")
        pflanze("250", "fenchel")
        pflanze("1200", "hokkaido", "hokkaidokürbis", "kürbis")
        pflanze("20", "champignon", "champignons", "spargel", "spargelstange")
        pflanze("100", "portobello", "portobellopilz", "portobellopilze")
        pflanze("12", "chili", "chilischote", "chilischoten", "peperoni")
        pflanze("10", "radieschen", "maiskölbchen", "okraschote")
        pflanze("250", "maiskolben")
        pflanze("30", "ingwer", "ingwerwurzel")
        pflanze("15", "zitronengras")
        // Obst
        pflanze("150", "apfel", "äpfel", "pfirsich", "nektarine")
        pflanze("120", "banane", "bananen", "zitrone", "zitronen")
        pflanze("170", "birne", "birnen")
        pflanze("200", "orange", "orangen")
        pflanze("350", "grapefruit")
        pflanze("70", "mandarine", "mandarinen", "clementine", "clementinen")
        pflanze("60", "limette", "limetten")
        pflanze("75", "kiwi")
        pflanze("400", "mango")
        pflanze("600", "ananas")
        pflanze("1500", "melone", "honigmelone")
        pflanze("35", "pflaume", "pflaumen", "zwetschge", "zwetschgen", "aprikose", "aprikosen")
        pflanze("15", "erdbeere", "erdbeeren")
        pflanze("6", "kirsche", "kirschen")
        pflanze("5", "traube", "trauben", "weintraube", "weintrauben")
        // Brot und Gebäck
        gericht("60", "brötchen", "semmel", "semmeln", "burgerbrötchen", "croissant", "tortilla")
        gericht("70", "laugenbrötchen", "pitabrot", "pita")
        gericht("80", "brezel", "breze", "brezn")
        gericht("65", "vollkornbrötchen")
        scheibe("50", "scheibe brot", "brotscheibe", "vollkornbrot", "brot")
        scheibe("25", "toast", "toastbrot", "toastscheibe")
        gericht("90", "bagel", "naan", "naanbrot")
        gericht("250", "baguette")
        gericht("300", "ciabatta")
        gericht("400", "fladenbrot")
        scheibe("10", "knäckebrot")
        gericht("10", "zwieback")
        gericht("12", "keks", "kekse")
        gericht("6", "butterkeks", "löffelbiskuit", "löffelbiskuits")
        gericht("25", "lebkuchen")
        gericht("20", "schokokuss", "schokoküsse")
        // Fleisch, Wurst, Fisch
        gericht("150", "hähnchenbrust", "hühnerbrust", "putenbrust", "schnitzel", "schweineschnitzel", "putenschnitzel",
            "kalbsschnitzel", "rinderroulade", "roulade", "kasseler", "kotelett")
        gericht("200", "hähnchenkeule", "hühnerkeule", "rindersteak", "steak")
        gericht("300", "entenkeule", "entenbrust")
        gericht("100", "bratwurst", "bratwürste", "frikadelle", "frikadellen", "leberkäse")
        gericht("50", "wiener", "wiener würstchen", "würstchen", "frankfurter", "wienerle")
        gericht("70", "weißwurst", "weißwürste")
        gericht("125", "lachsfilet", "kabeljaufilet", "fischfilet", "seelachsfilet")
        gericht("500", "schweinefilet")
        gericht("200", "rinderbäckchen")
        gericht("1200", "schweinshaxe", "haxe")
        gericht("1500", "suppenhuhn", "kaninchen")
        gericht("2000", "lammkeule")
        gericht("80", "lammkotelett")
        gericht("15", "garnele", "garnelen")
        scheibe("25", "scheibe schinken", "kochschinken", "schinkenscheibe", "schinken")
        scheibe("10", "speckscheibe", "bacon", "speck")
        scheibe("6", "salamischeibe", "salami")
        // Milchprodukte
        sonst("125", "mozzarella", "camembert", "brie")
        sonst("20", "mini-mozzarella", "minimozzarella")
        scheibe("25", "käsescheibe", "scheibe käse", "gouda", "emmentaler", "edamer", "tilsiter", "butterkäse", "bergkäse")
        becher("150", "joghurt", "jogurt", "skyr", "fruchtjoghurt", "vanillejoghurt")
        becher("200", "becher sahne", "sahne", "schmand")
        sonst("200", "feta", "schafskäse", "frischkäse", "schmelzkäse", "hüttenkäse")
        becher("250", "quark")
        sonst("100", "ziegenkäse")
        // Sonstiges
        sonst("3", "vanilleschote", "zimtstange")
        sonst("0.2", "lorbeerblatt", "lorbeerblätter", "kardamomkapsel")
        sonst("0.1", "nelke", "gewürznelke", "wacholderbeere", "pimentkorn")
        sonst("0.3", "sternanis")
        sonst("1", "zweig", "thymianzweig", "rosmarinzweig")
        sonst("4", "olive", "oliven", "sardellenfilet")
        sonst("8", "vanillezucker", "backpulver")
        sonst("42", "hefewürfel", "würfel hefe")
        sonst("200", "tofu")
        sonst("100", "tafel schokolade", "schokolade")
        sonst("50", "kugel eis")
    }

    private val TRENNER = Regex("""[^\p{L}]+""")

    /** Vorn in einem Wort mit Bindestrich: „Quark-Plunder“ ist kein Quark. */
    private val ERSTGLIED = Regex("""\p{L}+-(?=\p{L})""")
    private val KLAMMERN = Regex("""\([^)]*\)?""")

    /** Ab hier folgt eine Beilage oder Zubereitung, nicht mehr das Lebensmittel selbst. */
    private val BEILAGE = Regex("""\s(?:mit|ohne|in|im|und|von|vom|aus|für|auf|an|am|nach|zu|zum|&|\+)\s.*""")

    /** Alle Stichwörter mit ihrem Gewicht (für Tests). */
    fun alle(): Map<String, BigDecimal> = eintraege.mapValues { it.value.gramm }

    /** Geschätzte Gramm je Stück für [name]; `null`, wenn kein Stichwort passt. */
    fun gramm(name: String): BigDecimal? = treffer(name)?.gramm

    /** Wie ein Stück von [name] heißt; ohne Treffer „Stück“. Vom selben Stichwort wie [gramm], damit beides zusammenpasst. */
    internal fun wort(name: String): StueckWort = treffer(name)?.wort ?: StueckWort.STUECK

    private fun treffer(name: String): Eintrag? {
        val kern = name.lowercase(Locale.GERMAN).replace(KLAMMERN, " ").substringBefore(',').trim().replace(BEILAGE, "")
        val folge = kern.split(TRENNER).joinToString(" ", " ", " ")
        val woerter = kern.replace(ERSTGLIED, "").split(TRENNER).filter { it.isNotEmpty() }
        return eintraege.entries
            .filter { (stichwort, _) -> passt(stichwort, kern, folge, woerter) }
            .minWithOrNull(compareBy({ it.value.rang }, { -it.key.length }))
            ?.value
    }

    private fun passt(stichwort: String, kern: String, folge: String, woerter: List<String>): Boolean = when {
        // Mehrere Wörter („wiener würstchen“): als Wortfolge im Namen
        stichwort.contains(' ') || stichwort.contains('-') -> " ${stichwort.replace('-', ' ')} " in folge || stichwort in kern
        else -> woerter.any { it == stichwort || (stichwort.length >= MIN_ENDUNG && it.endsWith(stichwort)) }
    }
}
