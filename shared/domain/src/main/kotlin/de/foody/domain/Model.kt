package de.foody.domain

import java.math.BigDecimal
import java.time.LocalDate

enum class NutrientBasis { PER_100_G, PER_100_ML }

/** Einheit eines Nährwerts je 100 g bzw. 100 ml. */
enum class NaehrstoffEinheit { KJ, G, MG, UG }

/**
 * Nährstoffe (Regel 41, ADR 0026), jeweils je 100 g bzw. 100 ml in fester [einheit]; der Name endet auf die Einheit.
 * [schluessel] ist der stabile Name in BLS-Auszug, Sicherung, Sync und Listen wie „unvollständig“ – nie umbenennen.
 */
enum class Nutrient(val schluessel: String, val einheit: NaehrstoffEinheit) {
    ENERGY_KJ("kj", NaehrstoffEinheit.KJ),
    PROTEIN_G("eiweiss", NaehrstoffEinheit.G),
    CARBS_G("kohlenhydrate", NaehrstoffEinheit.G),
    FAT_G("fett", NaehrstoffEinheit.G),
    FIBER_G("ballaststoffe", NaehrstoffEinheit.G),
    SUGAR_G("zucker", NaehrstoffEinheit.G),
    SALT_G("salz", NaehrstoffEinheit.G),
    SATURATED_FAT_G("gesaettigteFettsaeuren", NaehrstoffEinheit.G),
    ALCOHOL_G("alkohol", NaehrstoffEinheit.G),
    SODIUM_MG("natrium", NaehrstoffEinheit.MG),

    /** Retinol-Aktivitäts-Äquivalent. */
    VITAMIN_A_UG("vitaminA", NaehrstoffEinheit.UG),
    VITAMIN_D_UG("vitaminD", NaehrstoffEinheit.UG),

    /** Alpha-Tocopherol. */
    VITAMIN_E_MG("vitaminE", NaehrstoffEinheit.MG),
    VITAMIN_K_UG("vitaminK", NaehrstoffEinheit.UG),
    THIAMIN_MG("vitaminB1", NaehrstoffEinheit.MG),
    RIBOFLAVIN_MG("vitaminB2", NaehrstoffEinheit.MG),

    /** Niacin-Äquivalent. */
    NIACIN_MG("niacin", NaehrstoffEinheit.MG),

    /** Im BLS in µg, hier in mg. */
    VITAMIN_B6_MG("vitaminB6", NaehrstoffEinheit.MG),

    /** Folat-Äquivalent. */
    FOLATE_UG("folat", NaehrstoffEinheit.UG),
    VITAMIN_B12_UG("vitaminB12", NaehrstoffEinheit.UG),
    VITAMIN_C_MG("vitaminC", NaehrstoffEinheit.MG),
    POTASSIUM_MG("kalium", NaehrstoffEinheit.MG),
    CALCIUM_MG("calcium", NaehrstoffEinheit.MG),
    MAGNESIUM_MG("magnesium", NaehrstoffEinheit.MG),
    PHOSPHORUS_MG("phosphor", NaehrstoffEinheit.MG),
    IRON_MG("eisen", NaehrstoffEinheit.MG),
    ZINC_MG("zink", NaehrstoffEinheit.MG),
    IODINE_UG("jod", NaehrstoffEinheit.UG),
    ;

    companion object {
        private val nachSchluessel = entries.associateBy { it.schluessel }

        /** Der Nährstoff zu [schluessel]; `null`, wenn Foody ihn nicht kennt. */
        fun ausSchluessel(schluessel: String): Nutrient? = nachSchluessel[schluessel]
    }
}

/** Nährwerte je Basis. Ein fehlender Eintrag (null) bedeutet „unbekannt“, nicht 0. */
data class NutrientProfile(
    val basis: NutrientBasis,
    val values: Map<Nutrient, BigDecimal?>,
    val source: String = "manuell",
)

data class Ingredient(
    val id: String,
    val name: String,
    val conversion: ConversionInfo = ConversionInfo(),
    val nutrients: NutrientProfile? = null,
    val category: String? = null,
)

data class RecipeIngredient(
    val id: String,
    val ingredientId: String,
    val amount: BigDecimal,
    val unit: MeasureUnit,
    val optional: Boolean = false,
    val note: String? = null,
) {
    val quantity: Quantity get() = Quantity.of(amount, unit)
}

data class Recipe(
    val id: String,
    val name: String,
    val defaultServings: Int,
    val ingredients: List<RecipeIngredient>,
)

data class MealSlot(
    val id: String,
    val date: LocalDate,
    val slotType: String,
    val recipeId: String,
    val servings: Int,
)

data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    init {
        require(!endInclusive.isBefore(start)) { "Ende liegt vor Start" }
    }

    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(endInclusive)

    companion object {
        fun ofDays(start: LocalDate, count: Int): DateRange {
            require(count >= 1)
            return DateRange(start, start.plusDays(count.toLong() - 1))
        }
    }
}
