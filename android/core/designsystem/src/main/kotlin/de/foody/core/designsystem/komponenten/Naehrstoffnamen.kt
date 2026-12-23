package de.foody.core.designsystem.komponenten

import de.foody.domain.NaehrstoffEinheit
import de.foody.domain.Nutrient

/** Name eines Nährstoffs in Überblick und Tabelle. */
fun Nutrient.anzeigename(): String = when (this) {
    Nutrient.ENERGY_KJ -> "Energie"
    Nutrient.PROTEIN_G -> "Eiweiß"
    Nutrient.CARBS_G -> "Kohlenhydrate"
    Nutrient.FAT_G -> "Fett"
    Nutrient.FIBER_G -> "Ballaststoffe"
    Nutrient.SUGAR_G -> "Zucker"
    Nutrient.SALT_G -> "Salz"
    Nutrient.SATURATED_FAT_G -> "Gesättigte Fettsäuren"
    Nutrient.ALCOHOL_G -> "Alkohol"
    Nutrient.SODIUM_MG -> "Natrium"
    Nutrient.VITAMIN_A_UG -> "Vitamin A"
    Nutrient.VITAMIN_D_UG -> "Vitamin D"
    Nutrient.VITAMIN_E_MG -> "Vitamin E"
    Nutrient.VITAMIN_K_UG -> "Vitamin K"
    Nutrient.THIAMIN_MG -> "Vitamin B1"
    Nutrient.RIBOFLAVIN_MG -> "Vitamin B2"
    Nutrient.NIACIN_MG -> "Niacin"
    Nutrient.VITAMIN_B6_MG -> "Vitamin B6"
    Nutrient.FOLATE_UG -> "Folat"
    Nutrient.VITAMIN_B12_UG -> "Vitamin B12"
    Nutrient.VITAMIN_C_MG -> "Vitamin C"
    Nutrient.POTASSIUM_MG -> "Kalium"
    Nutrient.CALCIUM_MG -> "Calcium"
    Nutrient.MAGNESIUM_MG -> "Magnesium"
    Nutrient.PHOSPHORUS_MG -> "Phosphor"
    Nutrient.IRON_MG -> "Eisen"
    Nutrient.ZINC_MG -> "Zink"
    Nutrient.IODINE_UG -> "Jod"
}

/** Einheit eines Nährstoffs wie auf der Packung („mg“, „µg“). */
fun NaehrstoffEinheit.kurz(): String = when (this) {
    NaehrstoffEinheit.KJ -> "kJ"
    NaehrstoffEinheit.G -> "g"
    NaehrstoffEinheit.MG -> "mg"
    NaehrstoffEinheit.UG -> "µg"
}
