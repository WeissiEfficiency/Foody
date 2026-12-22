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
        """(?<![\p{L}\d.,])(?:(\d{1,3})\s*[x×*]\s*)?(\d+(?:[.,]\d+)?)\s*(kg|g|gr|gramm|ml|cl|dl|l|liter)(?![\p{L}\d])""",
        RegexOption.IGNORE_CASE,
    )
    private val FAKTOR = mapOf(
        "kg" to ("1000" to MeasureUnit.GRAM), "g" to ("1" to MeasureUnit.GRAM), "gr" to ("1" to MeasureUnit.GRAM),
        "gramm" to ("1" to MeasureUnit.GRAM), "ml" to ("1" to MeasureUnit.MILLILITER), "cl" to ("10" to MeasureUnit.MILLILITER),
        "dl" to ("100" to MeasureUnit.MILLILITER), "l" to ("1000" to MeasureUnit.MILLILITER), "liter" to ("1000" to MeasureUnit.MILLILITER),
    )

    /** „1.000 g“: Punkt mit genau drei Ziffern ist bei g und ml der Tausenderpunkt; „1.000 kg“ bleibt 1. */
    private val TAUSENDER = Regex("""\d{1,3}\.\d{3}""")

    /** Mehr trägt niemand heim; darüber ist die Angabe ein Tippfehler. */
    private val HOECHSTENS = BigDecimal(25_000)

    /** Die erste Mengenangabe in [text]; `null` ohne brauchbare. */
    fun lesen(text: String?): Packungsinhalt? {
        val (anzahl, zahl, name) = MUSTER.find(text ?: return null)?.destructured ?: return null
        val (faktor, einheit) = FAKTOR.getValue(name.lowercase())
        val roh = if (faktor == "1" && TAUSENDER.matches(zahl)) zahl.replace(".", "") else zahl.replace(',', '.')
        val teile = anzahl.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val menge = BigDecimal(roh).multiply(BigDecimal(faktor)).multiply(BigDecimal(teile))
        return if (menge.signum() <= 0 || menge > HOECHSTENS) null else Packungsinhalt(Packungsinhalt.glatt(menge), einheit, teile)
    }
}
