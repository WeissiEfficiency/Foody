package de.foody.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Inhalt einer Packung in der Basiseinheit von [einheit] (g oder ml); bei „4 x 125 g“ [menge] 500 und [teile] 4. */
data class Packungsinhalt(val menge: BigDecimal, val einheit: MeasureUnit, val teile: Int = 1) {
    /** Inhalt eines der [teile], auf 0,1 gerundet. */
    val jeTeil: BigDecimal get() = geteilt(teile)

    /** Die halbe Packung, auf 0,1 gerundet. */
    val haelfte: BigDecimal get() = geteilt(2)

    private fun geteilt(durch: Int): BigDecimal = glatt(menge.divide(BigDecimal(durch), 1, RoundingMode.HALF_UP))

    internal companion object {
        /** Ohne überflüssige Nullen, aber nie in Zehnerpotenzen (`5E+2`). */
        fun glatt(w: BigDecimal): BigDecimal = w.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
    }
}

/** Liest die Packungsgröße, wie Open Food Facts sie als Text führt („450 g“, „1,5 l“, „4 x 125 g“; Regel 57). */
object Packungsgroesse {
    private val MUSTER = Regex(
        """(?<![\p{L}\d.,])(?:(\d{1,3})\s*[x×*]\s*)?(\d+(?:[.,]\d+)?)\s*(kg|g|gr|gramm|ml|cl|dl|l|liter)e?(?![\p{L}\d])""",
        RegexOption.IGNORE_CASE,
    )
    private val FAKTOR = mapOf(
        "kg" to ("1000" to MeasureUnit.GRAM), "g" to ("1" to MeasureUnit.GRAM), "gr" to ("1" to MeasureUnit.GRAM),
        "gramm" to ("1" to MeasureUnit.GRAM), "ml" to ("1" to MeasureUnit.MILLILITER), "cl" to ("10" to MeasureUnit.MILLILITER),
        "dl" to ("100" to MeasureUnit.MILLILITER), "l" to ("1000" to MeasureUnit.MILLILITER), "liter" to ("1000" to MeasureUnit.MILLILITER),
    )

    /** „1.000 g“, englisch „1,000 g“: Mit genau drei Ziffern dahinter trennt das Zeichen bei g und ml Tausender; „1.000 kg“ bleibt 1. */
    private val TAUSENDER = Regex("""[1-9]\d{0,2}[.,]\d{3}""")

    /**
     * Steht so etwas vor oder hinter der Angabe, ist sie nur ein Teil davon („6 Stück à 60 g“, „1/2 l“, „1 500 g“,
     * „100 g x 4“) oder nicht der Inhalt („Abtropfgewicht 240 g“). Lieber keine Größe als eine falsche.
     */
    private val DAVOR = Regex("""(?:[\d×*/@]|(?<!\p{L})(?:x|à|je|abtropfgewicht:?))\s*$""", RegexOption.IGNORE_CASE)
    private val DANACH = Regex("""^\s*[x×*]\s*\d""", RegexOption.IGNORE_CASE)

    /** Mehr trägt niemand heim; darüber ist die Angabe ein Tippfehler. */
    private val HOECHSTENS = BigDecimal(25_000)

    /** Die erste Mengenangabe in [text]; `null` ohne brauchbare oder wenn sie nicht eindeutig der Inhalt ist. */
    fun lesen(text: String?): Packungsinhalt? {
        val treffer = MUSTER.find(text ?: return null) ?: return null
        if (DAVOR.containsMatchIn(text.take(treffer.range.first)) || DANACH.containsMatchIn(text.drop(treffer.range.last + 1))) return null
        val (anzahl, zahl, name) = treffer.destructured
        val (faktor, einheit) = FAKTOR.getValue(name.lowercase())
        val roh = if (faktor == "1" && TAUSENDER.matches(zahl)) zahl.filter(Char::isDigit) else zahl.replace(',', '.')
        val teile = anzahl.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val menge = BigDecimal(roh).multiply(BigDecimal(faktor)).multiply(BigDecimal(teile))
        return if (menge.signum() <= 0 || menge > HOECHSTENS) null else Packungsinhalt(Packungsinhalt.glatt(menge), einheit, teile)
    }
}
