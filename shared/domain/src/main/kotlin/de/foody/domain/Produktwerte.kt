package de.foody.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Produkt anlegen (Regel 37): Was in Bestätigen für eine Menge steht, speichert die Zutat je 100 g bzw. ml. Gerundet
 * auf 0,01, damit die Werte zurück auf die Menge (bis 999 g) wieder genau das ergeben, was dastand: kcal ganz, Makros
 * und Zucker aufs Zehntel.
 */
object Produktwerte {
    private const val STELLEN = 2

    /** [wert] der [menge] auf 100 g bzw. ml, 0,01 kaufmännisch gerundet. [menge] muss > 0 sein. */
    fun je100(wert: BigDecimal, menge: BigDecimal): BigDecimal {
        require(menge.signum() > 0) { "Menge muss größer als 0 sein" }
        return wert.movePointRight(2).divide(menge, STELLEN, RoundingMode.HALF_UP)
    }

    /** kJ je 100 g bzw. ml aus den [kcal] der [menge]: erst kcal je 100 (0,01), dann × 4,184. */
    fun kjJe100(kcal: Int, menge: BigDecimal): BigDecimal = NutritionResult.kcalToKj(je100(BigDecimal(kcal), menge))
}
