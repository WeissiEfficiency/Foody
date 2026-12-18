package de.foody.core.scan

import de.foody.core.data.zutaten.OffProdukte
import de.foody.core.data.zutaten.Packungswerte
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.NaehrwertScan
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.NutritionResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Wertet Antworten der Produktdatenbank Open Food Facts aus: ein Produkt (`/api/v2/product/{code}.json`) und die
 * Namenssuche (`search.openfoodfacts.org/search`, V5).
 */
object OpenFoodFacts {
    const val QUELLE = NaehrwertHerkunft.OFF_TEXT

    private val felder = mapOf(
        Nutrient.FAT_G to "fat_100g",
        Nutrient.CARBS_G to "carbohydrates_100g",
        Nutrient.SUGAR_G to "sugars_100g",
        Nutrient.FIBER_G to "fiber_100g",
        Nutrient.PROTEIN_G to "proteins_100g",
        Nutrient.SALT_G to "salt_100g",
        Nutrient.SATURATED_FAT_G to "saturated-fat_100g",
    )

    /** Alkohol: Open Food Facts nennt % vol; × Dichte von Alkohol (0,789 g/ml) ergibt g je 100 ml. */
    private val ALKOHOL_G_JE_VOL = BigDecimal("0.789")

    /** Natrium: Open Food Facts in g, Foody in mg. */
    private val MG_JE_G = BigDecimal(1000)

    /** Felder, die beide Anfragen holen. */
    const val FELDER = "code,product_name,product_name_de,brands,quantity,nutrition_data_per,nutriments"

    /** `null`, wenn das Produkt unbekannt ist oder keinen Energiewert hat (dann hilft nur das Foto). */
    fun auswerten(json: JsonObject, strichcode: String): Packungswerte? {
        if (json["status"]?.jsonPrimitive?.intOrNull != 1) return null
        return produkt(json["product"] as? JsonObject ?: return null, strichcode)
    }

    /**
     * Treffer der Namenssuche, in ihrer Reihenfolge: nur mit gültigem Strichcode ([OffProdukte.STRICHCODE]), Namen und
     * Energie (sonst nicht eintragbar). Fremde Eingabe: Ein kaputter Treffer fällt allein weg.
     */
    fun treffer(json: JsonObject): List<Packungswerte> = (json["hits"] as? JsonArray).orEmpty().mapNotNull { h ->
        val produkt = h as? JsonObject ?: return@mapNotNull null
        val code = (produkt["code"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(OffProdukte.STRICHCODE::matches)
            ?: return@mapNotNull null
        produkt(produkt, code)?.takeIf { it.name != null }
    }

    /** Ein Produkt aus [produkt] mit [strichcode]; `null` ohne Energiewert. */
    private fun produkt(produkt: JsonObject, strichcode: String): Packungswerte? {
        val n = produkt["nutriments"] as? JsonObject ?: return null
        fun zahl(key: String) = (n[key] as? JsonPrimitive)?.contentOrNull?.toBigDecimalOrNull()
        // energy_100g liefert Open Food Facts in kJ
        val kj = zahl("energy-kj_100g")
            ?: zahl("energy-kcal_100g")?.let(NutritionResult::kcalToKj)?.setScale(0, RoundingMode.HALF_UP)
            ?: zahl("energy_100g")
        val roh = buildMap {
            kj?.let { put(Nutrient.ENERGY_KJ, it) }
            felder.forEach { (nutrient, key) -> zahl(key)?.let { put(nutrient, it) } }
            zahl("alcohol_100g")?.let { put(Nutrient.ALCOHOL_G, it.multiply(ALKOHOL_G_JE_VOL)) }
            zahl("sodium_100g")?.let { put(Nutrient.SODIUM_MG, it.multiply(MG_JE_G)) }
        }
        val werte = NaehrwertScan.plausibel(roh)
        if (Nutrient.ENERGY_KJ !in werte) return null
        fun text(key: String) = (produkt[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.take(OffProdukte.MAX_TEXT)
        val basis = if (text("nutrition_data_per") == "100ml") NutrientBasis.PER_100_ML else NutrientBasis.PER_100_G
        return Packungswerte(
            text("product_name_de") ?: text("product_name"), basis, werte, strichcode, QUELLE,
            marke = marke(produkt["brands"]), packungsgroesse = text("quantity"),
        )
    }

    /**
     * Erste Marke: als Text „Kölln, Peter Kölln“ (Produkt-API) oder als Liste mit Sprachpräfix „xx:Kölln“ (Suche). Die
     * Suche liefert oft die Kurzform („xx:dr-oetker“); die wird lesbar („Dr Oetker“).
     */
    private fun marke(feld: JsonElement?): String? {
        val erste = when (feld) {
            is JsonArray -> (feld.firstOrNull() as? JsonPrimitive)?.contentOrNull?.replace(SPRACHPRAEFIX, "")?.let(::lesbar)
            is JsonPrimitive -> feld.contentOrNull?.substringBefore(',')
            else -> null
        } ?: return null
        return erste.trim().takeIf { it.isNotEmpty() }?.take(OffProdukte.MAX_TEXT)
    }

    /** Kurzform einer Marke („ritter-sport“) als Wörter mit großem Anfang; Geschriebenes („Ferrero“) bleibt. */
    private fun lesbar(marke: String): String = if (marke.any(Char::isUpperCase)) {
        marke
    } else {
        marke.split('-', ' ').filter { it.isNotEmpty() }.joinToString(" ") { w -> w.replaceFirstChar(Char::uppercaseChar) }
    }

    private val SPRACHPRAEFIX = Regex("""^[a-z]{2}:""")
}
