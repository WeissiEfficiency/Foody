package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Werte prüfen beim Eintragen (Regel 40): passen kcal und Makros zusammen, stimmen Teil und Ganzes? */
class PlausibilitaetTest {
    private fun d(t: String?) = t?.let(::BigDecimal)

    private fun passtNicht(kcal: Int, e: String?, kh: String?, f: String?, bal: String? = null, alk: String? = null) =
        Plausibilitaet.kcalPasstNicht(kcal, d(e), d(kh), d(f), d(bal), d(alk))

    @Test fun kcalAusMakros() {
        assertEquals(0, BigDecimal("355.1").compareTo(Plausibilitaet.kcalAusMakros(d("88"), d("0.1"), d("0.3"))))
        assertNull(Plausibilitaet.kcalAusMakros(d("1"), null, d("1")), "ohne alle drei keine Rechnung")
        // Ballaststoffe 2, Alkohol 7 kcal je g: 1,5 g und 3 g → 3 + 21
        assertEquals(0, BigDecimal(24).compareTo(Plausibilitaet.kcalAusMakros(d("0"), d("0"), d("0"), d("1.5"), d("3"))))
    }

    /** Der Fall vom 2026-12-06: 300 kcal je 100 g bei 0,88 g Eiweiß. */
    @Test fun proteinshakeMitFalschemEiweiss() = assertTrue(passtNicht(300, "0.88", "0.2", "0.2"))

    @Test fun passendeWerte() {
        assertFalse(passtNicht(355, "88", "0.1", "0.3"), "Proteinpulver")
        assertFalse(passtNicht(741, "0.7", "0.6", "82"), "Butter")
        assertFalse(passtNicht(1, "0.1", "0.2", "0"), "Tee: 1,2 kcal aus den Makros sind gerundet 1")
        assertFalse(passtNicht(0, "0", "0", "0"), "Wasser")
    }

    /** 1 kcal daneben passt immer (Rundung des Felds): Zero-Limo, Espresso. */
    @Test fun einKcalIstRundung() {
        assertFalse(passtNicht(1, "0", "0", "0"), "Limonade mit Süßungsmitteln")
        assertFalse(passtNicht(3, "0", "0.6", "0"), "Zero-Getränk: 3 gegen 2")
        assertTrue(passtNicht(5, "0", "0.5", "0"), "5 gegen 2")
    }

    /** V9: 15 % des größeren Werts (vorher 35 % und mehr als 30 kcal). */
    @Test fun fuenfzehnProzent() {
        // 400 kcal gegen 325 aus 10/60/5 g: 75 daneben, 18,75 %
        assertTrue(passtNicht(400, "10", "60", "5"))
        // 100 gegen 86 (4/4/6): 14 %
        assertFalse(passtNicht(100, "4", "4", "6"))
        // 100 gegen 84 (4/4/5,8 = 84,2): 16 %
        assertTrue(passtNicht(100, "4", "4", "5.8"))
        assertTrue(passtNicht(43, "0.5", "3.6", "0"), "Bier ohne Alkohol: 43 gegen 16")
    }

    /** V9: Ballaststoffe und Alkohol zählen mit, wenn bekannt. */
    @Test fun ballaststoffeUndAlkohol() {
        // Bier: 0,5/3,6/0 und 3,9 g Alkohol → 16,4 + 27,3 = 43,7
        assertFalse(passtNicht(43, "0.5", "3.6", "0", alk = "3.9"))
        // Haferflocken BLS: 350 kcal, 13,2/53,3/6,65 + 11 g Ballaststoffe → 325,9 + 22 = 347,9
        assertFalse(passtNicht(350, "13.22", "53.3", "6.65", bal = "10.983"))
        assertTrue(passtNicht(290, "13.22", "53.3", "6.65", bal = "10.983"))
    }

    @Test fun ohneAlleMakrosKeinHinweis() {
        assertFalse(passtNicht(300, "0.88", null, "0.2"))
        assertFalse(passtNicht(300, null, null, null))
    }

    @Test fun mehrAlsHundertGramm() {
        assertTrue(Plausibilitaet.mehrAlsHundert(d("60"), d("30"), d("11")))
        assertFalse(Plausibilitaet.mehrAlsHundert(d("60"), d("30"), d("10")))
        assertFalse(Plausibilitaet.mehrAlsHundert(d("60"), null, null))
    }

    private fun pruefen(w: Pruefwerte) = Plausibilitaet.pruefen(w)

    /** V9: Ballaststoffe, Salz und Alkohol zählen zum Gewicht, Zucker und gesättigte Fette nicht (sie sind Teil). */
    @Test fun gewichtMitBallaststoffenUndSalz() {
        val w = Pruefwerte(kcal = null, eiweiss = d("60"), kohlenhydrate = d("30"), fett = d("5"), ballaststoffe = d("4"), salz = d("3.5"))
        assertEquals(listOf(Auffaelligkeit.MehrAlsMenge(BigDecimal(100))), pruefen(w))
        assertEquals(emptyList(), pruefen(w.copy(salz = d("1"), zucker = d("30"), gesaettigte = d("5"))))
        // Rundung der Angaben: Öl mit 100 g Fett und je „< 0,5 g“ Eiweiß und Kohlenhydraten, Brühwürfel mit 100,08 g
        assertEquals(emptyList(), pruefen(Pruefwerte(null, d("0.5"), d("0.5"), d("100"), salz = d("0.01"))))
        assertEquals(emptyList(), pruefen(Pruefwerte(null, d("13"), d("20"), d("20"), salz = d("47.078"))))
        // Auf dem freien Weg gelten die Werte für die Menge: 20 g Eiweiß in 15 g
        assertEquals(listOf(Auffaelligkeit.MehrAlsMenge(BigDecimal(15))), pruefen(Pruefwerte(null, d("20"), null, null, menge = d("15"))))
        assertEquals(emptyList(), pruefen(Pruefwerte(null, d("20"), null, null, menge = null)), "ohne Menge kein Vergleich")
    }

    @Test fun teilImGanzen() {
        assertEquals(listOf(Auffaelligkeit.ZuckerUeberKohlenhydrate), pruefen(Pruefwerte(null, null, d("10"), null, zucker = d("12"))))
        assertEquals(listOf(Auffaelligkeit.GesaettigteUeberFett), pruefen(Pruefwerte(null, null, null, d("3"), gesaettigte = d("3.5"))))
        assertEquals(emptyList(), pruefen(Pruefwerte(null, null, d("10"), d("3"), zucker = d("10"), gesaettigte = d("3"))))
        // Rundung: Kochbanane im BLS mit 0,07 g Fett und 0,116 g gesättigten
        assertEquals(emptyList(), pruefen(Pruefwerte(null, null, null, d("0.07"), gesaettigte = d("0.116"))))
    }

    /** Salz = Natrium × 2,5: 400 mg Natrium sind 1 g Salz. */
    @Test fun salzUndNatrium() {
        assertEquals(emptyList(), pruefen(Pruefwerte(null, null, null, null, salz = d("1"), natriumMg = d("400"))))
        assertEquals(emptyList(), pruefen(Pruefwerte(null, null, null, null, salz = d("0.1"), natriumMg = d("30"))), "Rundung auf 0,1 g")
        assertEquals(
            listOf(Auffaelligkeit.SalzPasstNicht(BigDecimal("2.5"))),
            pruefen(Pruefwerte(null, null, null, null, salz = d("1"), natriumMg = d("1000"))),
        )
        assertEquals(emptyList(), pruefen(Pruefwerte(null, null, null, null, salz = d("1"))), "ohne Natrium nichts zu vergleichen")
    }

    @Test fun betroffeneNaehrstoffe() {
        assertEquals(setOf(Nutrient.SUGAR_G, Nutrient.CARBS_G), Auffaelligkeit.ZuckerUeberKohlenhydrate.betrifft)
        assertTrue(Nutrient.ENERGY_KJ in Auffaelligkeit.KcalPasstNicht(1).betrifft)
        assertFalse(Nutrient.SUGAR_G in Auffaelligkeit.MehrAlsMenge(BigDecimal(100)).betrifft, "Zucker ist Teil der Kohlenhydrate")
    }

    @Test fun reihenfolge() {
        val w = Pruefwerte(kcal = d("900"), eiweiss = d("80"), kohlenhydrate = d("30"), fett = d("1"), zucker = d("31"))
        assertEquals(
            listOf(Auffaelligkeit.MehrAlsMenge(BigDecimal(100)), Auffaelligkeit.KcalPasstNicht(449), Auffaelligkeit.ZuckerUeberKohlenhydrate),
            pruefen(w),
        )
    }
}
