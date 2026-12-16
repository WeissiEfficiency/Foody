package de.foody.core.data.db

import de.foody.domain.Nutrient
import java.math.BigDecimal

/**
 * Die Nährwerte seit Datenbank 12 (ADR 0026, Regel 41), eingebettet in `ingredient`, `tagebuch_eintrag` und
 * `off_produkt`: gesättigte Fettsäuren, Alkohol, Natrium, Vitamine und Mineralstoffe. Die Spalten heißen wie
 * `Nutrient.schluessel`; `null` = unbekannt. Die sieben älteren Werte haben je Tabelle eigene Spalten.
 */
data class ZusatzNaehrwerte(
    val gesaettigteFettsaeuren: BigDecimal? = null,
    val alkohol: BigDecimal? = null,
    val natrium: BigDecimal? = null,
    val vitaminA: BigDecimal? = null,
    val vitaminD: BigDecimal? = null,
    val vitaminE: BigDecimal? = null,
    val vitaminK: BigDecimal? = null,
    val vitaminB1: BigDecimal? = null,
    val vitaminB2: BigDecimal? = null,
    val niacin: BigDecimal? = null,
    val vitaminB6: BigDecimal? = null,
    val folat: BigDecimal? = null,
    val vitaminB12: BigDecimal? = null,
    val vitaminC: BigDecimal? = null,
    val kalium: BigDecimal? = null,
    val calcium: BigDecimal? = null,
    val magnesium: BigDecimal? = null,
    val phosphor: BigDecimal? = null,
    val eisen: BigDecimal? = null,
    val zink: BigDecimal? = null,
    val jod: BigDecimal? = null,
) {
    /** Alle Werte nach Nährstoff, auch die unbekannten (`null`). */
    fun werte(): Map<Nutrient, BigDecimal?> = mapOf(
        Nutrient.SATURATED_FAT_G to gesaettigteFettsaeuren,
        Nutrient.ALCOHOL_G to alkohol,
        Nutrient.SODIUM_MG to natrium,
        Nutrient.VITAMIN_A_UG to vitaminA,
        Nutrient.VITAMIN_D_UG to vitaminD,
        Nutrient.VITAMIN_E_MG to vitaminE,
        Nutrient.VITAMIN_K_UG to vitaminK,
        Nutrient.THIAMIN_MG to vitaminB1,
        Nutrient.RIBOFLAVIN_MG to vitaminB2,
        Nutrient.NIACIN_MG to niacin,
        Nutrient.VITAMIN_B6_MG to vitaminB6,
        Nutrient.FOLATE_UG to folat,
        Nutrient.VITAMIN_B12_UG to vitaminB12,
        Nutrient.VITAMIN_C_MG to vitaminC,
        Nutrient.POTASSIUM_MG to kalium,
        Nutrient.CALCIUM_MG to calcium,
        Nutrient.MAGNESIUM_MG to magnesium,
        Nutrient.PHOSPHORUS_MG to phosphor,
        Nutrient.IRON_MG to eisen,
        Nutrient.ZINC_MG to zink,
        Nutrient.IODINE_UG to jod,
    )

    companion object {
        /** Die Nährstoffe dieser Spalten, in Spaltenreihenfolge. */
        val NAEHRSTOFFE: List<Nutrient> = ZusatzNaehrwerte().werte().keys.toList()

        /** Aus [werte]; Nährstoffe mit eigenen Spalten (Energie, Makros …) zählen hier nicht. */
        fun aus(werte: Map<Nutrient, BigDecimal?>): ZusatzNaehrwerte = ZusatzNaehrwerte(
            gesaettigteFettsaeuren = werte[Nutrient.SATURATED_FAT_G],
            alkohol = werte[Nutrient.ALCOHOL_G],
            natrium = werte[Nutrient.SODIUM_MG],
            vitaminA = werte[Nutrient.VITAMIN_A_UG],
            vitaminD = werte[Nutrient.VITAMIN_D_UG],
            vitaminE = werte[Nutrient.VITAMIN_E_MG],
            vitaminK = werte[Nutrient.VITAMIN_K_UG],
            vitaminB1 = werte[Nutrient.THIAMIN_MG],
            vitaminB2 = werte[Nutrient.RIBOFLAVIN_MG],
            niacin = werte[Nutrient.NIACIN_MG],
            vitaminB6 = werte[Nutrient.VITAMIN_B6_MG],
            folat = werte[Nutrient.FOLATE_UG],
            vitaminB12 = werte[Nutrient.VITAMIN_B12_UG],
            vitaminC = werte[Nutrient.VITAMIN_C_MG],
            kalium = werte[Nutrient.POTASSIUM_MG],
            calcium = werte[Nutrient.CALCIUM_MG],
            magnesium = werte[Nutrient.MAGNESIUM_MG],
            phosphor = werte[Nutrient.PHOSPHORUS_MG],
            eisen = werte[Nutrient.IRON_MG],
            zink = werte[Nutrient.ZINC_MG],
            jod = werte[Nutrient.IODINE_UG],
        )

        /** Spaltennamen für die Migration (Text, wie [Converters] Zahlen speichert). */
        val SPALTEN: List<String> = NAEHRSTOFFE.map { it.schluessel }
    }
}

/** Bekannte Werte als Text nach `Nutrient.schluessel` (Sicherung, Sync); ohne bekannten Wert `null`. */
fun Map<Nutrient, BigDecimal?>.alsText(): Map<String, String>? =
    entries.mapNotNull { (n, w) -> w?.let { n.schluessel to it.toPlainString() } }.toMap().ifEmpty { null }

/**
 * Umkehrung von [alsText]: Unbekannte Schlüssel (von einer neueren App) fallen weg; [zahl] liest und prüft jeden Wert
 * (wirft bei einer ungültigen Zahl).
 */
fun Map<String, String>?.alsNaehrwerte(zahl: (String) -> BigDecimal): Map<Nutrient, BigDecimal> =
    orEmpty().entries.mapNotNull { (k, v) -> Nutrient.ausSchluessel(k)?.let { it to zahl(v) } }.toMap()
