package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regel 54: DGE/ÖGE-Referenzwerte für Erwachsene je Geschlecht und Altersgruppe. */
class ReferenzwerteTest {
    private fun wert(geschlecht: Geschlecht, gruppe: Altersgruppe, n: Nutrient): Referenzwert =
        Referenzwerte.fuer(Profil(geschlecht, gruppe))!!.getValue(n)

    @Test
    fun ohneGeschlechtOderAltersgruppeKeineWerte() {
        assertNull(Referenzwerte.fuer(Profil()))
        assertNull(Referenzwerte.fuer(Profil(geschlecht = Geschlecht.FRAU)))
        assertNull(Referenzwerte.fuer(Profil(altersgruppe = Altersgruppe.AB_25)))
        assertFalse(Profil(geschlecht = Geschlecht.MANN).vollstaendig)
        assertTrue(Profil(Geschlecht.MANN, Altersgruppe.AB_65).vollstaendig)
    }

    /**
     * Die ganze Tabelle als eigene Abschrift der DGE-Werte, nicht aus dem Code erzeugt: je Nährstoff vier Werte für Männer
     * und vier für Frauen, jeweils ab 19, 25, 51 und 65.
     */
    private val erwartet: Map<Nutrient, Pair<String, String>> = mapOf(
        Nutrient.VITAMIN_A_UG to ("850 850 850 800" to "700 700 700 700"),
        Nutrient.VITAMIN_D_UG to ("20 20 20 20" to "20 20 20 20"),
        Nutrient.VITAMIN_E_MG to ("8 8 8 8" to "8 8 8 8"),
        Nutrient.VITAMIN_K_UG to ("70 70 80 80" to "60 60 65 65"),
        Nutrient.THIAMIN_MG to ("1.3 1.2 1.2 1.1" to "1.0 1.0 1.0 1.0"),
        Nutrient.RIBOFLAVIN_MG to ("1.4 1.4 1.3 1.3" to "1.1 1.1 1.0 1.0"),
        Nutrient.NIACIN_MG to ("16 15 15 14" to "13 12 11 11"),
        Nutrient.VITAMIN_B6_MG to ("1.6 1.6 1.6 1.6" to "1.4 1.4 1.4 1.4"),
        Nutrient.FOLATE_UG to ("300 300 300 300" to "300 300 300 300"),
        Nutrient.VITAMIN_B12_UG to ("4 4 4 4" to "4 4 4 4"),
        Nutrient.VITAMIN_C_MG to ("110 110 110 110" to "95 95 95 95"),
        Nutrient.POTASSIUM_MG to ("4000 4000 4000 4000" to "4000 4000 4000 4000"),
        Nutrient.CALCIUM_MG to ("1000 1000 1000 1000" to "1000 1000 1000 1000"),
        Nutrient.MAGNESIUM_MG to ("350 350 350 350" to "300 300 300 300"),
        Nutrient.PHOSPHORUS_MG to ("550 550 550 550" to "550 550 550 550"),
        // Frauen bis 64 prämenopausal 16 mg, ab 65 nur noch 14
        Nutrient.IRON_MG to ("11 11 11 11" to "16 16 16 14"),
        Nutrient.ZINC_MG to ("14 14 14 14" to "8 8 8 8"),
        Nutrient.IODINE_UG to ("150 150 150 150" to "150 150 150 150"),
        Nutrient.FIBER_G to ("30 30 30 30" to "30 30 30 30"),
        Nutrient.SALT_G to ("6 6 6 6" to "6 6 6 6"),
    )

    /** Alle 20 Nährstoffe in allen acht Spalten, und keiner mehr. */
    @Test
    fun ganzeTabelle() {
        fun text(menge: BigDecimal) = menge.stripTrailingZeros().toPlainString()
        assertEquals(20, erwartet.size)
        for (g in Geschlecht.entries) {
            for ((spalte, a) in listOf(Altersgruppe.AB_19, Altersgruppe.AB_25, Altersgruppe.AB_51, Altersgruppe.AB_65).withIndex()) {
                val soll = erwartet.mapValues { (_, zeile) ->
                    text(BigDecimal((if (g == Geschlecht.MANN) zeile.first else zeile.second).split(" ")[spalte]))
                }
                val werte = Referenzwerte.fuer(Profil(g, a))!!
                assertEquals(soll, werte.mapValues { text(it.value.menge) }, "$g $a")
                werte.forEach { (n, w) -> assertEquals(n, w.naehrstoff) }
            }
        }
    }

    @Test
    fun artJeWert() {
        val m = Geschlecht.MANN
        val a = Altersgruppe.AB_25
        assertEquals(ReferenzArt.EMPFEHLUNG, wert(m, a, Nutrient.VITAMIN_A_UG).art)
        assertEquals(ReferenzArt.EMPFEHLUNG, wert(m, a, Nutrient.IRON_MG).art)
        assertEquals(ReferenzArt.EMPFEHLUNG, wert(m, a, Nutrient.IODINE_UG).art)
        assertEquals(ReferenzArt.SCHAETZWERT, wert(m, a, Nutrient.VITAMIN_D_UG).art)
        assertEquals(ReferenzArt.SCHAETZWERT, wert(m, a, Nutrient.VITAMIN_E_MG).art)
        assertEquals(ReferenzArt.SCHAETZWERT, wert(m, a, Nutrient.MAGNESIUM_MG).art)
        assertEquals(ReferenzArt.SCHAETZWERT, wert(m, a, Nutrient.VITAMIN_B12_UG).art)
        assertEquals(ReferenzArt.RICHTWERT, wert(m, a, Nutrient.FIBER_G).art)
        assertFalse(ReferenzArt.RICHTWERT.hoechstens)
        assertFalse(ReferenzArt.EMPFEHLUNG.hoechstens)
    }

    /** Natrium bekommt keinen Prozentvergleich (mehr ist nicht besser), Salz einen Orientierungswert von höchstens 6 g. */
    @Test
    fun salzHoechstensSechsGrammNatriumOhneWert() {
        for (g in Geschlecht.entries) {
            for (a in Altersgruppe.entries) {
                val werte = Referenzwerte.fuer(Profil(g, a))!!
                assertFalse(Nutrient.SODIUM_MG in werte)
                val salz = werte.getValue(Nutrient.SALT_G)
                assertEquals(0, BigDecimal("6").compareTo(salz.menge))
                assertEquals(ReferenzArt.HOECHSTENS, salz.art)
                assertTrue(salz.art.hoechstens)
            }
        }
        // Weder Energie noch Makros noch Alkohol haben einen Referenzwert
        val werte = Referenzwerte.fuer(Profil(Geschlecht.FRAU, Altersgruppe.AB_51))!!
        for (n in listOf(Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.FAT_G, Nutrient.SUGAR_G, Nutrient.ALCOHOL_G)) assertFalse(n in werte, n.name)
    }
}
