package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Produkt anlegen (Regel 37): Werte einer Menge auf 100 g bzw. ml und zurück. */
class ProduktwerteTest {
    private fun BigDecimal.klar() = stripTrailingZeros().toPlainString()

    @Test fun werteDerMengeAuf100() {
        assertEquals("17.5", Produktwerte.je100(BigDecimal("7"), BigDecimal("40")).klar())
        assertEquals("25.71", Produktwerte.je100(BigDecimal("9"), BigDecimal("35")).klar(), "25,714… → 0,01")
        assertEquals("0", Produktwerte.je100(BigDecimal.ZERO, BigDecimal("40")).klar())
        assertEquals("1882.8", Produktwerte.kjJe100(180, BigDecimal("40")).klar(), "450 kcal je 100 g × 4,184")
    }

    @Test fun ohneMengeKeineUmrechnung() {
        assertFailsWith<IllegalArgumentException> { Produktwerte.je100(BigDecimal.ONE, BigDecimal.ZERO) }
        assertFailsWith<IllegalArgumentException> { Produktwerte.kjJe100(100, BigDecimal("-1")) }
    }

    /** Zurückgerechnet auf die Menge kommt heraus, was darüber stand: kcal ganz, Makros aufs Zehntel (bis 999 g). */
    @Test fun zurueckAufDieMengeStimmt() {
        for (menge in listOf(1, 3, 7, 35, 40, 99, 150, 333, 999)) {
            val m = BigDecimal(menge)
            for (kcal in listOf(0, 1, 7, 180, 183, 999, 2999)) {
                val zurueck = NutritionResult.kcal(Produktwerte.kjJe100(kcal, m).multiply(m).movePointLeft(2))
                assertEquals(kcal, zurueck, "$kcal kcal in $menge g")
            }
            for (wert in listOf("0", "0.1", "0.3", "9", "9.5", "12.3", "99.9")) {
                val w = BigDecimal(wert)
                val zurueck = Produktwerte.je100(w, m).multiply(m).movePointLeft(2).setScale(1, java.math.RoundingMode.HALF_UP)
                assertEquals(w.setScale(1), zurueck, "$wert g in $menge g")
            }
        }
    }
}
