package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regel 41: die Nährstoffe von V4 (ADR 0026). */
class NaehrstoffeTest {
    private fun bd(s: String) = BigDecimal(s)

    @Test fun achtundzwanzigNaehrstoffeMitEindeutigemSchluessel() {
        assertEquals(28, Nutrient.entries.size)
        assertEquals(Nutrient.entries.size, Nutrient.entries.map { it.schluessel }.toSet().size)
        // Die Schlüssel der bisherigen sieben sind die Spaltenköpfe des BLS-Auszugs
        assertEquals(
            listOf("kj", "eiweiss", "kohlenhydrate", "fett", "ballaststoffe", "zucker", "salz"),
            listOf(
                Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G, Nutrient.FIBER_G, Nutrient.SUGAR_G,
                Nutrient.SALT_G,
            ).map { it.schluessel },
        )
    }

    @Test fun schluesselFindetDenNaehrstoff() {
        assertEquals(Nutrient.SODIUM_MG, Nutrient.ausSchluessel("natrium"))
        assertEquals(Nutrient.VITAMIN_B12_UG, Nutrient.ausSchluessel("vitaminB12"))
        assertNull(Nutrient.ausSchluessel("kupfer"))
    }

    @Test fun festeEinheitJeNaehrstoff() {
        assertEquals(NaehrstoffEinheit.KJ, Nutrient.ENERGY_KJ.einheit)
        assertEquals(NaehrstoffEinheit.G, Nutrient.SATURATED_FAT_G.einheit)
        assertEquals(NaehrstoffEinheit.G, Nutrient.ALCOHOL_G.einheit)
        assertEquals(NaehrstoffEinheit.MG, Nutrient.SODIUM_MG.einheit)
        assertEquals(NaehrstoffEinheit.MG, Nutrient.VITAMIN_B6_MG.einheit)
        assertEquals(NaehrstoffEinheit.UG, Nutrient.VITAMIN_D_UG.einheit)
        assertEquals(NaehrstoffEinheit.UG, Nutrient.IODINE_UG.einheit)
        // Der Name endet auf die Einheit
        Nutrient.entries.forEach { assertTrue(it.name.endsWith("_" + it.einheit.name), it.name) }
    }

    @Test fun mikrosRechnenWieMakrosUndBleibenBeiLueckenUnvollstaendig() {
        val hafer = Ingredient("h", "Haferflocken", nutrients = NutrientProfile(NutrientBasis.PER_100_G, mapOf(
            Nutrient.ENERGY_KJ to bd("1500"), Nutrient.IRON_MG to bd("4.2"), Nutrient.MAGNESIUM_MG to bd("130"),
        )))
        val milch = Ingredient("m", "Milch", nutrients = NutrientProfile(NutrientBasis.PER_100_G, mapOf(
            Nutrient.ENERGY_KJ to bd("270"), Nutrient.CALCIUM_MG to bd("120"), Nutrient.MAGNESIUM_MG to bd("12"),
        )))
        val rezept = Recipe("r", "Porridge", 1, listOf(
            RecipeIngredient("1", "h", bd("50"), MeasureUnit.GRAM), RecipeIngredient("2", "m", bd("200"), MeasureUnit.GRAM),
        ))
        val n = NutritionCalculator.calculate(rezept, mapOf("h" to hafer, "m" to milch))
        assertEquals(0, bd("2.1").compareTo(n.perServing(Nutrient.IRON_MG)))
        assertEquals(0, bd("89").compareTo(n.perServing(Nutrient.MAGNESIUM_MG)))
        assertTrue(n.isComplete(Nutrient.MAGNESIUM_MG))
        assertFalse(n.isComplete(Nutrient.IRON_MG))
        assertNull(n.perServing(Nutrient.VITAMIN_C_MG))
    }
}
