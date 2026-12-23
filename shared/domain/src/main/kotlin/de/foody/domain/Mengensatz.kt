package de.foody.domain

import java.math.BigDecimal
import java.util.Locale

/** Menge und Lebensmittel aus einem Satz (Regel 60): „200 Gramm Skyr“ → 200 g „Skyr“. [einheit] `null` heißt Portionen. */
data class GesagteMenge(val menge: BigDecimal, val einheit: MeasureUnit?, val name: String)

/**
 * Zerlegt einen gesprochenen oder getippten Satz in Menge, Einheit und Name (Regel 60, ADR 0031). Die Menge steht vorn
 * („200 g Skyr“) oder mit Einheit hinten („Skyr 200 g“); ohne Einheit zählt sie nur vorn und als Stück („zwei Eier“).
 * Im Zweifel `null`: Dann ist der ganze Text der Name („Milch 1,5“, „7 Up“, „ein Glas Milch“).
 */
object Mengensatz {
    private class Zahl(val wert: BigDecimal, val ende: Int, val mitKomma: Boolean = false, val tausender: Boolean = false)

    /** [einheit] zum Eintragen, je [faktor]; `null` für Portionen. */
    private class Mass(val einheit: MeasureUnit?, val faktor: BigDecimal = BigDecimal.ONE)

    /** Was [GermanAmounts.unitWords] nicht kennt, vor allem gesprochene Wörter; Scheibe und Becher sind Stück (Regel 57). */
    private val weitereMasse: Map<String, Mass> = buildMap {
        fun mass(m: Mass, vararg woerter: String) = woerter.forEach { put(it, m) }
        mass(Mass(MeasureUnit.GRAM, BigDecimal(500)), "pfund")
        mass(Mass(MeasureUnit.KILOGRAM), "kilo", "kilos", "kilogramm")
        mass(Mass(MeasureUnit.MILLILITER), "milliliter")
        mass(Mass(MeasureUnit.TABLESPOON), "esslöffel")
        mass(Mass(MeasureUnit.TEASPOON), "teelöffel")
        mass(Mass(MeasureUnit.PIECE), "stücke", "stücken", "scheibe", "scheiben", "becher", "bechern")
        mass(Mass(MeasureUnit.PACKAGE), "packungen", "pck", "pkt")
        mass(Mass(null), "portion", "portionen")
    }

    /** Steht so ein Wort hinter einer Zahl ohne Einheit, zählt sie keine Stücke: „5 Minuten Terrine“, „ein Glas Milch“. */
    private val keinStueck = setOf(
        "%", "prozent", "grad", "korn", "minute", "minuten", "min", "up", "x", "×", "mal", "paar", "bisschen", "wenig",
        "glas", "gläser", "flasche", "flaschen", "teller", "schüssel", "schüsseln", "schale", "schalen", "handvoll", "hand", "kanne", "krug",
    )

    private val einer = listOf("null", "ein", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun")
    private val zehner = listOf("zwanzig", "dreissig", "vierzig", "fünfzig", "sechzig", "siebzig", "achtzig", "neunzig")
    private val zahlen: Map<String, Int> = buildMap {
        einer.forEachIndexed { i, w -> if (i > 0) put(w, i) }
        listOf("eins", "eine", "einen", "einem", "einer", "eines").forEach { put(it, 1) }
        put("zwo", 2)
        listOf("zehn", "elf", "zwölf", "dreizehn", "vierzehn", "fünfzehn", "sechzehn", "siebzehn", "achtzehn", "neunzehn")
            .forEachIndexed { i, w -> put(w, 10 + i) }
        zehner.forEachIndexed { z, w ->
            put(w, 20 + 10 * z)
            for (e in 1..9) put("${einer[e]}und$w", 20 + 10 * z + e)
        }
    }

    /** Länger ist kein Zahlwort bis 999 999; das Zerlegen ruft sich je „hundert“ selbst auf. */
    private const val LAENGSTES_ZAHLWORT = 80

    private val halb = BigDecimal("0.5")

    /** „ein halber“, „drei viertel“: der Bruch mal die Zahl davor, auch allein („halbe Gurke“). */
    private val brueche: Map<String, BigDecimal> = buildMap {
        listOf("halb", "halbe", "halber", "halben", "halbes", "halbem").forEach { put(it, halb) }
        put("viertel", BigDecimal("0.25"))
        put("dreiviertel", BigDecimal("0.75"))
    }

    private val ziffern = Regex(GermanAmounts.NUMBER)
    private val nurBruch = Regex("""\d+/\d+|[½¼¾⅓⅔]""")

    /** „200g“, „½l“: Zahl und Einheit ohne Leerzeichen. */
    private val zusammen = Regex("""(\d+(?:[.,]\d+)?[½¼¾⅓⅔]?|[½¼¾⅓⅔])(\p{L}+)""")

    /** „1.000 g“: bei g und ml ein Tausenderpunkt, bei kg und l ein Komma. */
    private val tausenderpunkt = Regex("""[1-9]\d{0,2}\.\d{3}""")
    private val leerraum = Regex("""\s+""")

    /** Ab hier ist eine Zahl ohne Einheit eher Teil des Namens („1000 Island Dressing“). */
    private val hoechstensStueck = BigDecimal(100)

    /** Menge, Einheit und Name aus [text]; `null`, wenn keine Menge darin steht oder sie nicht eindeutig ist. */
    fun lesen(text: String): GesagteMenge? {
        val woerter = text.trim().trimEnd('.', ',', ';', '!').split(leerraum).filter { it.isNotEmpty() }.flatMap(::getrennt)
        // Zwei Mengen („2 Joghurt 150 g“) meinen vielleicht beides: lieber keine als eine falsche
        vorn(woerter)?.let { return it.takeIf { m -> hinten(m.name.split(' ')) == null } }
        return hinten(woerter)
    }

    private fun getrennt(wort: String): List<String> {
        val (zahl, rest) = zusammen.matchEntire(wort)?.destructured ?: return listOf(wort)
        return if (mass(rest) != null) listOf(zahl, rest) else listOf(wort)
    }

    private fun vorn(woerter: List<String>): GesagteMenge? {
        val zahl = zahl(woerter, 0) ?: return null
        val wort = woerter.getOrNull(zahl.ende) ?: return null
        mass(wort)?.let { return menge(zahl, it, woerter.drop(zahl.ende + 1)) }
        val name = woerter.drop(zahl.ende)
        return if (zaehltStueck(zahl, name)) menge(zahl, Mass(MeasureUnit.PIECE), name) else null
    }

    private fun hinten(woerter: List<String>): GesagteMenge? {
        val ende = woerter.lastIndex
        val mass = woerter.lastOrNull()?.let(::mass) ?: return null
        // Die längste Zahl gewinnt: „1 1/2 l“, „ein halber Liter“
        val start = (ende - 3 until ende).firstOrNull { it >= 1 && zahl(woerter, it)?.ende == ende } ?: return null
        return menge(zahl(woerter, start)!!, mass, woerter.take(start))
    }

    private fun menge(zahl: Zahl, mass: Mass, woerter: List<String>): GesagteMenge? {
        val name = woerter.joinToString(" ").trimEnd(',', ';', ':', ' ')
        val tausend = zahl.tausender && (mass.einheit == MeasureUnit.GRAM || mass.einheit == MeasureUnit.MILLILITER)
        val wert = zahl.wert * mass.faktor * if (tausend) BigDecimal(1000) else BigDecimal.ONE
        return if (wert.signum() > 0 && name.any(Char::isLetter)) GesagteMenge(Packungsinhalt.glatt(wert), mass.einheit, name) else null
    }

    /** Zählt [zahl] ohne Einheit Stücke von [name]? Mit Komma nur, wo ein Stück bekannt ist: „1,5 Brötchen“, nicht „1,5 Milch“. */
    private fun zaehltStueck(zahl: Zahl, name: List<String>): Boolean {
        val wort = name.first().lowercase(Locale.GERMAN)
        return wort.first().isLetter() && zahl.wert < hoechstensStueck && wort !in keinStueck && !wort.endsWith("löffel") &&
            GermanAmounts.unitOf(wort) == null && GermanAmounts.schaetzmenge(wort) == null &&
            (!zahl.mitKomma || StueckSchaetzung.gramm(name.joinToString(" ")) != null)
    }

    private fun mass(wort: String): Mass? {
        val w = wort.lowercase(Locale.GERMAN)
        val ohnePunkt = w.trimEnd('.')
        return weitereMasse[ohnePunkt] ?: when (val u = GermanAmounts.unitOf(w) ?: GermanAmounts.unitOf(ohnePunkt)) {
            null, MeasureUnit.MILLIGRAM -> null
            MeasureUnit.CENTILITER -> Mass(MeasureUnit.MILLILITER, BigDecimal.TEN)
            else -> Mass(u)
        }
    }

    /** Die Zahl ab [start], auch aus mehreren Wörtern: „1 1/2“, „ein halber“, „drei viertel“, „ein einhalb“. */
    private fun zahl(woerter: List<String>, start: Int): Zahl? {
        val wort = woerter.getOrNull(start)?.lowercase(Locale.GERMAN) ?: return null
        brueche[wort]?.let { return Zahl(it, start + 1) }
        val wert = (if (ziffern.matches(wort)) GermanAmounts.parseNumber(wort) else zahlwort(wort)) ?: return null
        val danach = woerter.getOrNull(start + 1)?.lowercase(Locale.GERMAN).orEmpty()
        val ganz = wort.all(Char::isDigit)
        return when {
            danach in brueche -> Zahl(wert * brueche.getValue(danach), start + 2)
            danach == "einhalb" -> Zahl(wert + halb, start + 2)
            ganz && nurBruch.matches(danach) -> GermanAmounts.parseNumber(danach)?.let { Zahl(wert + it, start + 2) }
            else -> Zahl(wert, start + 1, mitKomma = '.' in wort || ',' in wort, tausender = tausenderpunkt.matches(wort))
        }
    }

    /** „zwei“, „zweihundertfünfzig“, „eintausend“, „zweieinhalb“, „anderthalb“; `null` für andere Wörter. */
    private fun zahlwort(wort: String): BigDecimal? {
        if (wort.length > LAENGSTES_ZAHLWORT) return null
        val w = wort.replace("ß", "ss")
        return when {
            w.startsWith("anderthalb") && w.length <= "anderthalb".length + 2 -> BigDecimal("1.5")
            w.endsWith("einhalb") -> ganzeZahl(w.removeSuffix("einhalb"))?.let { BigDecimal(it) + halb }
            else -> ganzeZahl(w)?.let(::BigDecimal)
        }
    }

    private fun ganzeZahl(w: String): Int? = zahlen[w] ?: stellen(w, "tausend", 1000) ?: stellen(w, "hundert", 100)

    /** „zweihundertfünfzig“ an „hundert“ zerlegt: 2 · 100 + 50; ohne Zahl davor einmal, ohne Rest dahinter nichts dazu. */
    private fun stellen(w: String, wort: String, wert: Int): Int? {
        if (wort !in w) return null
        val davor = w.substringBefore(wort).let { if (it.isEmpty()) 1 else ganzeZahl(it) }
        val danach = w.substringAfter(wort).let { if (it.isEmpty()) 0 else ganzeZahl(it) }
        return if (davor == null || danach == null || davor >= 1000 || danach >= wert) null else davor * wert + danach
    }
}
