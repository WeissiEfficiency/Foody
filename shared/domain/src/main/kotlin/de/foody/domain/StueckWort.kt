package de.foody.domain

import java.math.BigDecimal
import java.util.Locale

/**
 * Wie ein Stück eines Lebensmittels heißt (Regel 57). Nur ein Wort für die Anzeige: Gerechnet und gespeichert wird
 * [MeasureUnit.PIECE]. Es richtet sich allein nach dem Namen, damit Auswahl und Tagebuch dasselbe Wort zeigen; die
 * Stückgewichte in den Startdaten und in [StueckSchaetzung] meinen bei diesen Namen genau die Scheibe bzw. den Becher.
 */
enum class StueckWort(val einzahl: String, val mehrzahl: String) {
    STUECK("Stück", "Stück"),
    SCHEIBE("Scheibe", "Scheiben"),
    BECHER("Becher", "Becher"),
    ;

    /** „1 Scheibe“, „0,5 Scheiben“, „2 Scheiben“ – ohne die Zahl. */
    fun fuer(menge: BigDecimal): String = if (menge.compareTo(BigDecimal.ONE) == 0) einzahl else mehrzahl

    companion object {
        private val SCHEIBEN = listOf(
            "brot", "toast", "schinken", "speck", "bacon", "salami", "gouda", "emmentaler", "edamer", "tilsiter", "butterkäse", "bergkäse",
        )

        /** Brote, die man im Ganzen isst. */
        private val GANZE = listOf("fladenbrot", "pitabrot", "naanbrot")
        private val BECHERWARE = listOf("joghurt", "jogurt", "skyr", "quark", "schmand", "sahne")

        /** Wort für [name]; verglichen wird das Ende jedes Worts vor dem ersten Komma („Vollkorntoast“ → „toast“). */
        fun fuer(name: String): StueckWort {
            val woerter = name.substringBefore(',').lowercase(Locale.GERMAN).split(Regex("[^\\p{L}]+"))
            fun endet(auf: List<String>) = woerter.any { w -> auf.any(w::endsWith) }
            return when {
                endet(GANZE) -> STUECK
                endet(SCHEIBEN) -> SCHEIBE
                endet(BECHERWARE) -> BECHER
                else -> STUECK
            }
        }
    }
}
