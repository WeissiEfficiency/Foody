package de.foody.feature.heute.tagebuch

import org.junit.Test
import java.math.BigDecimal
import kotlin.test.assertEquals

/** Ändern eines freien Eintrags mit Menge (Regel 39): Eine neue Menge rechnet die Felder im Verhältnis um. */
class FreiWerteTextTest {
    private val hundert = FreiWerteText(kcal = "300", eiweiss = "6", kh = "", fett = "0,5", zucker = "12,4")

    @Test
    fun halbeMengeHalbeWerte() {
        assertEquals(
            FreiWerteText(kcal = "150", eiweiss = "3", kh = "", fett = "0,3", zucker = "6,2"),
            hundert.fuer(BigDecimal("100"), BigDecimal("50")),
        )
    }

    @Test
    fun kcalGanzMakrosAufsZehntel() {
        val w = FreiWerteText(kcal = "100", eiweiss = "1", kh = "1", fett = "1", zucker = "")
        assertEquals(FreiWerteText(kcal = "33", eiweiss = "0,3", kh = "0,3", fett = "0,3", zucker = ""), w.fuer(BigDecimal("3"), BigDecimal("1")))
    }

    @Test
    fun unlesbaresBleibtStehen() {
        val w = FreiWerteText(kcal = "abc", eiweiss = "2", kh = "", fett = "", zucker = "")
        assertEquals(FreiWerteText(kcal = "abc", eiweiss = "4", kh = "", fett = "", zucker = ""), w.fuer(BigDecimal("50"), BigDecimal("100")))
    }
}
