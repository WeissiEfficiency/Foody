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

    private fun menge(geschlecht: Geschlecht, gruppe: Altersgruppe, n: Nutrient): BigDecimal = wert(geschlecht, gruppe, n).menge

    private fun assertMenge(erwartet: String, geschlecht: Geschlecht, gruppe: Altersgruppe, n: Nutrient) =
        assertEquals(0, BigDecimal(erwartet).compareTo(menge(geschlecht, gruppe, n)), "$n $geschlecht $gruppe")

    @Test
    fun ohneGeschlechtOderAltersgruppeKeineWerte() {
        assertNull(Referenzwerte.fuer(Profil()))
        assertNull(Referenzwerte.fuer(Profil(geschlecht = Geschlecht.FRAU)))
        assertNull(Referenzwerte.fuer(Profil(altersgruppe = Altersgruppe.AB_25)))
        assertFalse(Profil(geschlecht = Geschlecht.MANN).vollstaendig)
        assertTrue(Profil(Geschlecht.MANN, Altersgruppe.AB_65).vollstaendig)
    }

    @Test
    fun jedeSpalteHatAlleNaehrstoffe() {
        val erwartet = setOf(
            Nutrient.VITAMIN_A_UG, Nutrient.VITAMIN_D_UG, Nutrient.VITAMIN_E_MG, Nutrient.VITAMIN_K_UG, Nutrient.THIAMIN_MG,
            Nutrient.RIBOFLAVIN_MG, Nutrient.NIACIN_MG, Nutrient.VITAMIN_B6_MG, Nutrient.FOLATE_UG, Nutrient.VITAMIN_B12_UG,
            Nutrient.VITAMIN_C_MG, Nutrient.POTASSIUM_MG, Nutrient.CALCIUM_MG, Nutrient.MAGNESIUM_MG, Nutrient.PHOSPHORUS_MG,
            Nutrient.IRON_MG, Nutrient.ZINC_MG, Nutrient.IODINE_UG, Nutrient.FIBER_G, Nutrient.SALT_G,
        )
        for (g in Geschlecht.entries) {
            for (a in Altersgruppe.entries) {
                val werte = Referenzwerte.fuer(Profil(g, a))!!
                assertEquals(erwartet, werte.keys, "$g $a")
                werte.forEach { (n, w) ->
                    assertEquals(n, w.naehrstoff)
                    assertTrue(w.menge.signum() > 0, "$n $g $a")
                }
            }
        }
    }

    @Test
    fun maennerStichprobenJeSpalte() {
        assertMenge("850", Geschlecht.MANN, Altersgruppe.AB_19, Nutrient.VITAMIN_A_UG)
        assertMenge("800", Geschlecht.MANN, Altersgruppe.AB_65, Nutrient.VITAMIN_A_UG)
        assertMenge("1.3", Geschlecht.MANN, Altersgruppe.AB_19, Nutrient.THIAMIN_MG)
        assertMenge("1.2", Geschlecht.MANN, Altersgruppe.AB_25, Nutrient.THIAMIN_MG)
        assertMenge("1.2", Geschlecht.MANN, Altersgruppe.AB_51, Nutrient.THIAMIN_MG)
        assertMenge("1.1", Geschlecht.MANN, Altersgruppe.AB_65, Nutrient.THIAMIN_MG)
        assertMenge("16", Geschlecht.MANN, Altersgruppe.AB_19, Nutrient.NIACIN_MG)
        assertMenge("15", Geschlecht.MANN, Altersgruppe.AB_51, Nutrient.NIACIN_MG)
        assertMenge("14", Geschlecht.MANN, Altersgruppe.AB_65, Nutrient.NIACIN_MG)
        assertMenge("70", Geschlecht.MANN, Altersgruppe.AB_25, Nutrient.VITAMIN_K_UG)
        assertMenge("80", Geschlecht.MANN, Altersgruppe.AB_51, Nutrient.VITAMIN_K_UG)
        assertMenge("1.3", Geschlecht.MANN, Altersgruppe.AB_51, Nutrient.RIBOFLAVIN_MG)
        assertMenge("11", Geschlecht.MANN, Altersgruppe.AB_25, Nutrient.IRON_MG)
        assertMenge("14", Geschlecht.MANN, Altersgruppe.AB_65, Nutrient.ZINC_MG)
        assertMenge("350", Geschlecht.MANN, Altersgruppe.AB_19, Nutrient.MAGNESIUM_MG)
        assertMenge("110", Geschlecht.MANN, Altersgruppe.AB_51, Nutrient.VITAMIN_C_MG)
        assertMenge("1.6", Geschlecht.MANN, Altersgruppe.AB_65, Nutrient.VITAMIN_B6_MG)
    }

    @Test
    fun frauenStichprobenJeSpalte() {
        assertMenge("700", Geschlecht.FRAU, Altersgruppe.AB_65, Nutrient.VITAMIN_A_UG)
        assertMenge("1.0", Geschlecht.FRAU, Altersgruppe.AB_19, Nutrient.THIAMIN_MG)
        assertMenge("1.1", Geschlecht.FRAU, Altersgruppe.AB_25, Nutrient.RIBOFLAVIN_MG)
        assertMenge("1.0", Geschlecht.FRAU, Altersgruppe.AB_51, Nutrient.RIBOFLAVIN_MG)
        assertMenge("13", Geschlecht.FRAU, Altersgruppe.AB_19, Nutrient.NIACIN_MG)
        assertMenge("12", Geschlecht.FRAU, Altersgruppe.AB_25, Nutrient.NIACIN_MG)
        assertMenge("11", Geschlecht.FRAU, Altersgruppe.AB_65, Nutrient.NIACIN_MG)
        assertMenge("60", Geschlecht.FRAU, Altersgruppe.AB_25, Nutrient.VITAMIN_K_UG)
        assertMenge("65", Geschlecht.FRAU, Altersgruppe.AB_65, Nutrient.VITAMIN_K_UG)
        // Eisen: prämenopausal 16 bis 64 (Foody nimmt 16), ab 65 nur noch 14
        assertMenge("16", Geschlecht.FRAU, Altersgruppe.AB_19, Nutrient.IRON_MG)
        assertMenge("16", Geschlecht.FRAU, Altersgruppe.AB_51, Nutrient.IRON_MG)
        assertMenge("14", Geschlecht.FRAU, Altersgruppe.AB_65, Nutrient.IRON_MG)
        assertMenge("8", Geschlecht.FRAU, Altersgruppe.AB_25, Nutrient.ZINC_MG)
        assertMenge("300", Geschlecht.FRAU, Altersgruppe.AB_51, Nutrient.MAGNESIUM_MG)
        assertMenge("95", Geschlecht.FRAU, Altersgruppe.AB_19, Nutrient.VITAMIN_C_MG)
        assertMenge("1.4", Geschlecht.FRAU, Altersgruppe.AB_25, Nutrient.VITAMIN_B6_MG)
    }

    @Test
    fun gleicheWerteFuerAlle() {
        for (g in Geschlecht.entries) {
            for (a in Altersgruppe.entries) {
                assertMenge("20", g, a, Nutrient.VITAMIN_D_UG)
                assertMenge("8", g, a, Nutrient.VITAMIN_E_MG)
                assertMenge("300", g, a, Nutrient.FOLATE_UG)
                assertMenge("4", g, a, Nutrient.VITAMIN_B12_UG)
                assertMenge("4000", g, a, Nutrient.POTASSIUM_MG)
                assertMenge("1000", g, a, Nutrient.CALCIUM_MG)
                assertMenge("550", g, a, Nutrient.PHOSPHORUS_MG)
                assertMenge("150", g, a, Nutrient.IODINE_UG)
                assertMenge("30", g, a, Nutrient.FIBER_G)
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
