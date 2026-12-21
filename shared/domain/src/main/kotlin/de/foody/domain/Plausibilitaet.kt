package de.foody.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Was beim Prüfen der Werte auffällt (Regel 40), in der Reihenfolge von [Plausibilitaet.pruefen]; [betrifft]: die
 * Nährstoffe, aus denen es folgt (der Editor meldet nur, woran sich etwas geändert hat).
 */
sealed interface Auffaelligkeit {
    val betrifft: Set<Nutrient>

    /** Die Nährstoffe wiegen zusammen mehr als die [menge] in g, auf die sie sich beziehen (je 100 g also 100). */
    data class MehrAlsMenge(val menge: BigDecimal) : Auffaelligkeit {
        override val betrifft get() = GEWOGEN
    }

    /** Die kcal passen nicht zu den Makros; [ausMakros]: kcal aus den Makros, auf ganze kcal gerundet. */
    data class KcalPasstNicht(val ausMakros: Int) : Auffaelligkeit {
        override val betrifft get() = ENERGIE
    }

    /** Mehr Zucker als Kohlenhydrate. */
    data object ZuckerUeberKohlenhydrate : Auffaelligkeit {
        override val betrifft = setOf(Nutrient.SUGAR_G, Nutrient.CARBS_G)
    }

    /** Mehr gesättigte Fettsäuren als Fett. */
    data object GesaettigteUeberFett : Auffaelligkeit {
        override val betrifft = setOf(Nutrient.SATURATED_FAT_G, Nutrient.FAT_G)
    }

    /** Salz passt nicht zum Natrium; [ausNatrium]: Salz in g aus dem Natrium. */
    data class SalzPasstNicht(val ausNatrium: BigDecimal) : Auffaelligkeit {
        override val betrifft get() = setOf(Nutrient.SALT_G, Nutrient.SODIUM_MG)
    }

    private companion object {
        val GEWOGEN = setOf(Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G, Nutrient.FIBER_G, Nutrient.SALT_G, Nutrient.ALCOHOL_G)
        val ENERGIE = setOf(Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G, Nutrient.FIBER_G, Nutrient.ALCOHOL_G)
    }
}

/**
 * Werte zum Prüfen, alle für dieselbe [menge] in g (je 100 g bzw. ml also 100; `null`, wenn die Menge unbekannt ist).
 * Fehlendes ist `null`; [natriumMg] in mg, alles andere in g bzw. kcal.
 */
data class Pruefwerte(
    val kcal: BigDecimal?,
    val eiweiss: BigDecimal?,
    val kohlenhydrate: BigDecimal?,
    val fett: BigDecimal?,
    val ballaststoffe: BigDecimal? = null,
    val zucker: BigDecimal? = null,
    val salz: BigDecimal? = null,
    val gesaettigte: BigDecimal? = null,
    val alkohol: BigDecimal? = null,
    val natriumMg: BigDecimal? = null,
    val menge: BigDecimal? = BigDecimal(100),
)

/**
 * Werte prüfen beim Eintragen (Regel 40, V9): ein Hinweis, gespeichert wird nach einer Rückfrage trotzdem. kcal aus den
 * Makros nach Atwater (Eiweiß und Kohlenhydrate 4, Fett 9, Ballaststoffe 2, Alkohol 7 kcal je g).
 */
object Plausibilitaet {
    private val ZWEI = BigDecimal(2)
    private val VIER = BigDecimal(4)
    private val SIEBEN = BigDecimal(7)
    private val NEUN = BigDecimal(9)
    private val HUNDERT = BigDecimal(100)

    /** Anteil am größeren Wert, ab dem eine Abweichung zählt. */
    private val TOLERANZ_ANTEIL = BigDecimal("0.15")

    /** Salz = Natrium × 2,5 (Natrium in mg → Salz in g: × 0,0025). */
    private val SALZ_JE_MG_NATRIUM = BigDecimal("0.0025")

    /** Halbe Rundungsstufe einer Salzangabe auf 0,1 g: Kleinere Unterschiede zum Natrium zählen nie. */
    private val SALZ_RUNDUNG = BigDecimal("0.05")

    /** So viele kcal daneben passen immer: Rundung des ganzzahligen kcal-Felds (Zero-Getränke, Espresso). */
    private val KCAL_RUNDUNG = BigDecimal.ONE

    /** Anteil der Menge, um den die Nährstoffe sie übersteigen dürfen: Rundung, bis zu vier Angaben „< 0,5 g“. */
    private val GEWICHT_RUNDUNG = BigDecimal("1.02")

    /** Um so viel dürfen gesättigte Fettsäuren das Fett übersteigen (Rundung kleiner Werte, Kochbanane im BLS). */
    private val GESAETTIGTE_RUNDUNG = BigDecimal("0.05")

    /** Natrium in mg aus Salz in g (Salz ÷ 2,5, also × 400); dieselbe Rechnung wie die Prüfung Salz gegen Natrium. */
    fun natriumAusSalz(salzG: BigDecimal): BigDecimal = salzG.divide(SALZ_JE_MG_NATRIUM)

    /**
     * kcal aus den Makros; `null`, wenn Eiweiß, Kohlenhydrate oder Fett fehlen. Ballaststoffe und Alkohol zählen, wenn
     * bekannt.
     */
    fun kcalAusMakros(
        eiweiss: BigDecimal?,
        kohlenhydrate: BigDecimal?,
        fett: BigDecimal?,
        ballaststoffe: BigDecimal? = null,
        alkohol: BigDecimal? = null,
    ): BigDecimal? {
        if (eiweiss == null || kohlenhydrate == null || fett == null) return null
        return eiweiss.multiply(VIER) + kohlenhydrate.multiply(VIER) + fett.multiply(NEUN) +
            (ballaststoffe ?: BigDecimal.ZERO).multiply(ZWEI) + (alkohol ?: BigDecimal.ZERO).multiply(SIEBEN)
    }

    /** [kcalAusMakros] auf ganze kcal, wie das kcal-Feld. */
    private fun ganzeKcal(wert: BigDecimal): Int = wert.setScale(0, RoundingMode.HALF_UP).toInt()

    /**
     * Passen [kcal] und die kcal aus den Makros (auf ganze kcal gerundet) nicht zusammen: mehr als 15 % des größeren
     * Werts und mehr als 1 kcal daneben? Ohne Eiweiß, Kohlenhydrate und Fett nie.
     */
    fun kcalPasstNicht(
        kcal: Int,
        eiweiss: BigDecimal?,
        kohlenhydrate: BigDecimal?,
        fett: BigDecimal?,
        ballaststoffe: BigDecimal? = null,
        alkohol: BigDecimal? = null,
    ): Boolean {
        val makros = kcalAusMakros(eiweiss, kohlenhydrate, fett, ballaststoffe, alkohol) ?: return false
        return kcalWeichtAb(BigDecimal(kcal), makros)
    }

    /** kcal-Angabe [kcal] gegen [makros] (auf ganze kcal gerundet): mehr als 15 % des größeren Werts und 1 kcal daneben. */
    private fun kcalWeichtAb(kcal: BigDecimal, makros: BigDecimal): Boolean {
        val gerundet = BigDecimal(ganzeKcal(makros))
        return weichtAb(kcal.setScale(0, RoundingMode.HALF_UP), gerundet) &&
            (kcal.setScale(0, RoundingMode.HALF_UP) - gerundet).abs() > KCAL_RUNDUNG
    }

    /** Mehr als 15 % des größeren Werts daneben (beide 0: nie). */
    private fun weichtAb(a: BigDecimal, b: BigDecimal): Boolean = (a - b).abs() > a.max(b).multiply(TOLERANZ_ANTEIL)

    /** Eiweiß, Kohlenhydrate und Fett zusammen über 100 g (je 100 g bzw. ml); Fehlendes zählt als 0. */
    fun mehrAlsHundert(eiweiss: BigDecimal?, kohlenhydrate: BigDecimal?, fett: BigDecimal?): Boolean =
        gewicht(Pruefwerte(null, eiweiss, kohlenhydrate, fett)) > HUNDERT

    /** Gramm der Nährstoffe, die nebeneinander stehen; Zucker und gesättigte Fettsäuren sind Teil davon und zählen nicht. */
    private fun gewicht(w: Pruefwerte): BigDecimal =
        listOfNotNull(w.eiweiss, w.kohlenhydrate, w.fett, w.ballaststoffe, w.salz, w.alkohol).fold(BigDecimal.ZERO, BigDecimal::add)

    /**
     * Alle Auffälligkeiten von [w], leer, wenn alles passt: zusammen mehr als 2 % schwerer als die Menge, kcal gegen
     * Makros wie [kcalPasstNicht], Zucker über Kohlenhydraten, gesättigte mehr als 0,05 g über Fett, Salz ≠ Natrium × 2,5
     * (mehr als 15 % und mehr als 0,05 g daneben). Die kleinen Zugaben fangen die Rundung der Angaben ab. Geprüft wird
     * nur, wozu die Werte da sind.
     */
    fun pruefen(w: Pruefwerte): List<Auffaelligkeit> = buildList {
        if (w.menge != null && gewicht(w) > w.menge.multiply(GEWICHT_RUNDUNG)) add(Auffaelligkeit.MehrAlsMenge(w.menge))
        val makros = kcalAusMakros(w.eiweiss, w.kohlenhydrate, w.fett, w.ballaststoffe, w.alkohol)
        if (w.kcal != null && makros != null && kcalWeichtAb(w.kcal, makros)) add(Auffaelligkeit.KcalPasstNicht(ganzeKcal(makros)))
        if (w.zucker != null && w.kohlenhydrate != null && w.zucker > w.kohlenhydrate) add(Auffaelligkeit.ZuckerUeberKohlenhydrate)
        if (w.gesaettigte != null && w.fett != null && w.gesaettigte > w.fett + GESAETTIGTE_RUNDUNG) add(Auffaelligkeit.GesaettigteUeberFett)
        if (w.salz != null && w.natriumMg != null) {
            val ausNatrium = w.natriumMg.multiply(SALZ_JE_MG_NATRIUM)
            if (weichtAb(w.salz, ausNatrium) && (w.salz - ausNatrium).abs() > SALZ_RUNDUNG) {
                add(Auffaelligkeit.SalzPasstNicht(ausNatrium.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()))
            }
        }
    }
}
