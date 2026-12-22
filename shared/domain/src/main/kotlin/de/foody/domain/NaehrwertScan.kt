package de.foody.domain

import java.math.BigDecimal

/**
 * Ein erkanntes Textelement (eine ML-Kit-Zeile) mit Position in Pixeln – ohne Android-Typen. [winkel]: Neigung der
 * Textzeile in Grad (ML Kit `Line.angle`); 0 = waagerecht.
 */
data class OcrElement(val text: String, val links: Int, val oben: Int, val unten: Int, val winkel: Float = 0f) {
    val mitte: Int get() = (oben + unten) / 2
    val hoehe: Int get() = unten - oben
}

/**
 * Erkannte Nährwerte je 100 g bzw. 100 ml; fehlende Nährwerte fehlen in [werte]. [basis] ist `null`, wenn das Bild
 * weder „100 g“ noch „100 ml“ zeigt – dann bleibt die Basis, die der Nutzer schon gewählt hat.
 */
data class ScanErgebnis(val basis: NutrientBasis?, val werte: Map<Nutrient, BigDecimal>)

/**
 * Liest eine Nährwerttabelle aus erkanntem Text. Nährwerttabellen sind Tabellen: Was auf einer Höhe steht, gehört
 * zusammen – auch wenn die Texterkennung Bezeichnung und Wert als getrennte Blöcke liefert. Je Zeile zählt das
 * Stichwort und die erste Zahl mit passender Einheit danach; auf EU-Packungen ist die erste Spalte „je 100 g/ml“.
 * Wie schief „auf einer Höhe“ ist, schätzen zwei Wege (Zeilenwinkel, Brennwert-Zeile); es gilt, wer mehr Werte findet.
 * Lieber leer als falsch: Unplausibles wird verworfen.
 */
object NaehrwertScan {
    private class Regel(val naehrwert: Nutrient, val stichwoerter: List<String>, val ausschluss: List<String> = emptyList())

    // Reihenfolge zählt: spezifischere Stichwörter zuerst („davon Zucker“ steht in derselben Tabelle wie „Kohlenhydrate“)
    private val regeln = listOf(
        Regel(Nutrient.SUGAR_G, listOf("zucker", "sugar")),
        Regel(Nutrient.FIBER_G, listOf("ballaststoff", "fibre", "fiber")),
        Regel(Nutrient.CARBS_G, listOf("kohlenhydrat", "carbohydrate")),
        Regel(Nutrient.FAT_G, listOf("fett", "fat"), ausschluss = listOf("gesättigt", "gesaettigt", "saturated", "fettsäure", "fettsaeure")),
        // „eiwei“ deckt „Eiweiß“, „Eiweiss“ und den häufigen Lesefehler „Eiweis“ ab
        Regel(Nutrient.PROTEIN_G, listOf("eiwei", "protein")),
        Regel(Nutrient.SALT_G, listOf("salz", "salt")),
        Regel(Nutrient.ENERGY_KJ, listOf("brennwert", "energie", "energy")),
    )

    private val MAX_KJ = BigDecimal(4000)
    private val MAX_GRAMM = BigDecimal(100)

    /** 100 g in mg (Natrium). */
    private val MAX_MG = BigDecimal(100_000)

    /** Zahl mit Einheit, z. B. „1.234 kJ“, „3,5 g“, „<0,5 g“, „12mg“. */
    private val zahlMitEinheit = Regex("""(<\s*)?(\d+(?:[.  ]\d{3})*(?:[.,]\d+)?)\s*(kj|kcal|mg|g)\b""", RegexOption.IGNORE_CASE)

    /** Lesefehler „12 9“ statt „12 g“: eine allein stehende 9 hinter der Zahl gilt als Gramm; die erste zählt (je 100 g). */
    private val neunAlsGramm = Regex("""(<\s*)?(\d+(?:[.,]\d+)?)\s+9(?=\s|$)""")
    private val englischeTausender = Regex("""\d{1,3},\d{3}""")
    private val spuren = Regex("""\b(spuren|trace|traces)\b""", RegexOption.IGNORE_CASE)

    fun auswerten(elemente: List<OcrElement>): ScanErgebnis {
        if (elemente.isEmpty()) return ScanErgebnis(null, emptyMap())
        // Erst der mittlere Zeilenwinkel, dann die Brennwert-Zeile als Anker; bei Gleichstand gilt der Winkel.
        val steigungen = listOfNotNull(winkelSteigung(elemente), ankerSteigung(elemente)).distinct()
        return steigungen.map { lesen(zeilen(elemente, it)) }.maxBy { it.werte.size }
    }

    private fun lesen(zeilen: List<String>): ScanErgebnis {
        val gesamt = zeilen.joinToString(" ").lowercase()
        val basis = when {
            Regex("""100\s*g\b""").containsMatchIn(gesamt) -> NutrientBasis.PER_100_G
            Regex("""100\s*ml""").containsMatchIn(gesamt) -> NutrientBasis.PER_100_ML
            else -> null
        }
        val werte = mutableMapOf<Nutrient, BigDecimal>()
        for ((i, zeile) in zeilen.withIndex()) {
            val klein = zeile.lowercase()
            val treffer = regel(klein) ?: continue
            if (treffer.ausschluss.any { it in klein } || treffer.naehrwert in werte) continue
            val ab = treffer.stichwoerter.mapNotNull { s -> klein.indexOf(s).takeIf { it >= 0 } }.min()
            val folge = if (treffer.naehrwert == Nutrient.ENERGY_KJ) kcalZeile(klein, zeilen.getOrNull(i + 1)) else ""
            wert(zeile.substring(ab) + folge, treffer.naehrwert)?.let { werte[treffer.naehrwert] = it }
        }
        return ScanErgebnis(basis, plausibel(werte))
    }

    private fun regel(klein: String): Regel? = regeln.firstOrNull { r -> r.stichwoerter.any { it in klein } }

    /** Viele Packungen drucken die kcal unter die kJ: die [naechste] Zeile, wenn die Energiezeile [klein] nur kJ nennt; sonst leer. */
    private fun kcalZeile(klein: String, naechste: String?): String {
        val folge = naechste?.lowercase() ?: return ""
        val gehoertDazu = "kj" in klein && "kcal" !in klein && "kcal" in folge && "kj" !in folge && regel(folge) == null
        return if (gehoertDazu) " $folge" else ""
    }

    /** Verwirft Unsinniges: Energie über 4000 kJ, mehr als 100 g (Natrium: 100.000 mg), Zucker über Kohlenhydraten. */
    fun plausibel(werte: Map<Nutrient, BigDecimal>): Map<Nutrient, BigDecimal> {
        val ok = werte.filter { (n, v) ->
            v.signum() >= 0 && v <= when (n.einheit) {
                NaehrstoffEinheit.KJ -> MAX_KJ
                NaehrstoffEinheit.MG -> MAX_MG
                else -> MAX_GRAMM
            }
        }.toMutableMap()
        val zucker = ok[Nutrient.SUGAR_G]
        val kh = ok[Nutrient.CARBS_G]
        if (zucker != null && kh != null && zucker > kh) ok.remove(Nutrient.SUGAR_G)
        return ok
    }

    /** Elemente gleicher Höhe (Mitte innerhalb der halben mittleren Zeilenhöhe) bilden eine Zeile, links nach rechts. */
    private fun zeilen(elemente: List<OcrElement>, steigung: Double): List<String> {
        val toleranz = maxOf(1, zeilenhoehe(elemente) / 2)
        fun hoehe(e: OcrElement) = e.mitte - steigung * e.links
        val gruppen = mutableListOf<MutableList<OcrElement>>()
        for (e in elemente.sortedBy(::hoehe)) {
            val g = gruppen.lastOrNull()
            if (g != null && kotlin.math.abs(hoehe(e) - g.map(::hoehe).average()) <= toleranz) g += e else gruppen += mutableListOf(e)
        }
        return gruppen.map { g -> g.sortedBy { it.links }.joinToString(" ") { it.text } }
    }

    private fun zeilenhoehe(elemente: List<OcrElement>) = elemente.map { it.hoehe }.sorted()[elemente.size / 2]

    /**
     * Bei schiefem Foto liegt die Wertspalte höher oder tiefer als ihre Bezeichnung; die Höhen werden deshalb mit dem
     * mittleren Neigungswinkel der Zeilen auf die linke Kante zurückgerechnet.
     */
    private fun winkelSteigung(elemente: List<OcrElement>): Double =
        kotlin.math.tan(Math.toRadians(elemente.map { it.winkel }.sorted()[elemente.size / 2].toDouble()))

    /**
     * Neigung aus der Brennwert-Zeile: Ihr Wert ist der einzige mit kJ/kcal und lässt sich darum sicher zuordnen.
     * Stehen Bezeichnung und Wert als getrennte Elemente nah beieinander, zeigt ihr Höhenunterschied, wie die
     * Wertspalte zu den Bezeichnungen steht – auch auf gewölbten Packungen, wo jede Spalte anders geneigt ist und der
     * mittlere Zeilenwinkel in die Irre führt. Die erste Wertspalte (je 100 g/ml) zählt.
     */
    private fun ankerSteigung(elemente: List<OcrElement>): Double? {
        val stichwoerter = regeln.first { it.naehrwert == Nutrient.ENERGY_KJ }.stichwoerter
        fun energie(e: OcrElement) = stichwoerter.any { it in e.text.lowercase() }
        fun energiewert(e: OcrElement) = zahlMitEinheit.findAll(e.text).any { it.groupValues[3].lowercase() in setOf("kj", "kcal") }
        val bezeichnung = elemente.singleOrNull { energie(it) && !energiewert(it) } ?: return null
        val fenster = 2 * zeilenhoehe(elemente)
        val wert = elemente
            .filter { it.links > bezeichnung.links && energiewert(it) && !energie(it) && kotlin.math.abs(it.mitte - bezeichnung.mitte) <= fenster }
            .minByOrNull { it.links } ?: return null
        return (wert.mitte - bezeichnung.mitte).toDouble() / (wert.links - bezeichnung.links)
    }

    /** Erste Zahl mit passender Einheit; Energie nach der aufgedruckten kcal-Zahl ([NutritionResult.packungsKj]). „Spuren“ = 0. */
    private fun wert(text: String, n: Nutrient): BigDecimal? {
        val zahlen = zahlMitEinheit.findAll(text).map { m ->
            val einheit = m.groupValues[3].lowercase()
            val roh = m.groupValues[2]
            // Englisch „1,046 kJ“: bei Energie ist ein Komma mit genau drei Ziffern danach Tausendertrennung.
            val energieTausender = (einheit == "kj" || einheit == "kcal") && englischeTausender.matches(roh)
            einheit to (if (energieTausender) BigDecimal(roh.replace(",", "")) else zahl(roh))
        }.toList()
        if (n == Nutrient.ENERGY_KJ) {
            fun erste(einheit: String) = zahlen.firstOrNull { it.first == einheit }?.second
            return NutritionResult.packungsKj(kcal = erste("kcal"), kj = erste("kj"))
        }
        zahlen.firstOrNull { it.first == "g" }?.let { return it.second }
        zahlen.firstOrNull { it.first == "mg" }?.let { return it.second.divide(BigDecimal(1000)) }
        neunAlsGramm.find(text)?.let { return zahl(it.groupValues[2]) }
        return if (spuren.containsMatchIn(text)) BigDecimal.ZERO else null
    }

    /** „3,5“ → 3,5; „1.234“ / „1 234“ → 1234; „1.5“ → 1,5 (Punkt mit genau drei Ziffern danach = Tausender). */
    private fun zahl(roh: String): BigDecimal {
        val t = roh.replace(" ", " ")
        return when {
            ',' in t -> BigDecimal(t.replace(".", "").replace(" ", "").replace(',', '.'))
            Regex("""\.\d{3}(\D|$)""").containsMatchIn(t) -> BigDecimal(t.replace(".", "").replace(" ", ""))
            else -> BigDecimal(t.replace(" ", ""))
        }
    }
}
