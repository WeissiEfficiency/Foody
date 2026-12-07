package de.foody.domain

import java.math.BigDecimal

/**
 * Werte prüfen beim Eintragen (Regel 40): ein Hinweis, kein Verbot. kcal aus den Makros nach Atwater (Eiweiß und
 * Kohlenhydrate 4, Fett 9 kcal je g); Ballaststoffe und Alkohol bleiben außen vor, deshalb die großzügige Toleranz.
 */
object Plausibilitaet {
    private val VIER = BigDecimal(4)
    private val NEUN = BigDecimal(9)
    private val HUNDERT = BigDecimal(100)

    /** Höchstens so viele kcal daneben gilt immer als passend (kleine Mengen, Bier, Ballaststoffe). */
    const val TOLERANZ_KCAL = 30

    /** Anteil am größeren Wert, ab dem die Abweichung zählt. */
    private val TOLERANZ_ANTEIL = BigDecimal("0.35")

    /** kcal aus Eiweiß, Kohlenhydraten und Fett; `null`, wenn einer fehlt. */
    fun kcalAusMakros(eiweiss: BigDecimal?, kohlenhydrate: BigDecimal?, fett: BigDecimal?): BigDecimal? {
        if (eiweiss == null || kohlenhydrate == null || fett == null) return null
        return eiweiss.multiply(VIER) + kohlenhydrate.multiply(VIER) + fett.multiply(NEUN)
    }

    /**
     * Passen [kcal] und die kcal aus den Makros nicht zusammen: mehr als [TOLERANZ_KCAL] und mehr als 35 % des größeren
     * Werts daneben? Ohne alle drei Makros nie.
     */
    fun kcalPasstNicht(kcal: Int, eiweiss: BigDecimal?, kohlenhydrate: BigDecimal?, fett: BigDecimal?): Boolean {
        val makros = kcalAusMakros(eiweiss, kohlenhydrate, fett) ?: return false
        val angabe = BigDecimal(kcal)
        val abstand = (angabe - makros).abs()
        return abstand > BigDecimal(TOLERANZ_KCAL) && abstand > angabe.max(makros).multiply(TOLERANZ_ANTEIL)
    }

    /** Eiweiß, Kohlenhydrate und Fett zusammen über 100 g (je 100 g bzw. ml); Fehlendes zählt als 0. */
    fun mehrAlsHundert(eiweiss: BigDecimal?, kohlenhydrate: BigDecimal?, fett: BigDecimal?): Boolean =
        listOfNotNull(eiweiss, kohlenhydrate, fett).fold(BigDecimal.ZERO, BigDecimal::add) > HUNDERT
}
