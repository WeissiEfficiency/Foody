package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Werte prüfen beim Eintragen (Regel 40): passen kcal und Makros zusammen? */
class PlausibilitaetTest {
    private fun d(t: String?) = t?.let(::BigDecimal)

    private fun passtNicht(kcal: Int, e: String?, kh: String?, f: String?) = Plausibilitaet.kcalPasstNicht(kcal, d(e), d(kh), d(f))

    @Test fun kcalAusMakros() {
        assertEquals(0, BigDecimal("355.1").compareTo(Plausibilitaet.kcalAusMakros(d("88"), d("0.1"), d("0.3"))))
        assertNull(Plausibilitaet.kcalAusMakros(d("1"), null, d("1")), "ohne alle drei keine Rechnung")
    }

    /** Der Fall vom 2026-12-06: 300 kcal je 100 g bei 0,88 g Eiweiß. */
    @Test fun proteinshakeMitFalschemEiweiss() = assertTrue(passtNicht(300, "0.88", "0.2", "0.2"))

    @Test fun passendeWerte() {
        assertFalse(passtNicht(355, "88", "0.1", "0.3"), "Proteinpulver")
        assertFalse(passtNicht(741, "0.7", "0.6", "82"), "Butter")
        assertFalse(passtNicht(43, "0.5", "3.6", "0"), "Bier: 27 kcal daneben, unter 30")
        assertFalse(passtNicht(5, "0.3", "0", "0"), "kleine Werte")
    }

    @Test fun ohneAlleMakrosKeinHinweis() {
        assertFalse(passtNicht(300, "0.88", null, "0.2"))
        assertFalse(passtNicht(300, null, null, null))
    }

    @Test fun grenzen() {
        // 100 kcal gegen 63,5 aus den Makros: 36,5 daneben, über 30 und über 35 %
        assertTrue(passtNicht(100, "4", "4", "3.5"))
        // 100 gegen 67,1: 32,9 daneben, über 30, aber unter 35 %
        assertFalse(passtNicht(100, "4", "4", "3.9"))
    }

    @Test fun mehrAlsHundertGramm() {
        assertTrue(Plausibilitaet.mehrAlsHundert(d("60"), d("30"), d("11")))
        assertFalse(Plausibilitaet.mehrAlsHundert(d("60"), d("30"), d("10")))
        assertFalse(Plausibilitaet.mehrAlsHundert(d("60"), null, null))
    }
}
