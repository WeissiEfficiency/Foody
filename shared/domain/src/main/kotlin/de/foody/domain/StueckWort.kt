package de.foody.domain

import java.math.BigDecimal

/**
 * Wie ein Stück eines Lebensmittels heißt (Regel 57). Nur ein Wort für die Anzeige: Gerechnet und gespeichert wird
 * [MeasureUnit.PIECE]. Es richtet sich allein nach dem Namen ([StueckSchaetzung]), damit Auswahl und Tagebuch dasselbe Wort
 * zeigen; auch die Stückgewichte der Startdaten meinen bei diesen Namen genau die Scheibe bzw. den Becher.
 */
enum class StueckWort(val einzahl: String, val mehrzahl: String) {
    STUECK("Stück", "Stück"),
    SCHEIBE("Scheibe", "Scheiben"),
    BECHER("Becher", "Becher"),
    ;

    /** „1 Scheibe“, „0,5 Scheiben“, „2 Scheiben“ – ohne die Zahl. */
    fun fuer(menge: BigDecimal): String = if (menge.compareTo(BigDecimal.ONE) == 0) einzahl else mehrzahl

    companion object {
        /** Wort für [name], nach demselben Stichwort wie das geschätzte Gewicht. */
        fun fuer(name: String): StueckWort = StueckSchaetzung.wort(name)
    }
}
