package de.foody.core.scan

import de.foody.core.data.zutaten.Packungswerte
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** Antworten von `world.openfoodfacts.org/api/v2/product/{code}.json` (gekürzt auf die angefragten Felder). */
class OpenFoodFactsTest {
    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject
    private fun Packungswerte.wert(n: Nutrient) = werte[n]?.stripTrailingZeros()?.toPlainString()

    @Test fun vollstaendigeAntwort() {
        val p = OpenFoodFacts.auswerten(
            json(
                """{"code":"4006040002031","status":1,"product":{"product_name":"Natural Yoghurt","product_name_de":"Naturjoghurt 3,5 %",
                "nutrition_data_per":"100g","nutriments":{"energy-kj_100g":276,"energy-kcal_100g":66,"fat_100g":3.5,
                "carbohydrates_100g":4.6,"sugars_100g":4.6,"fiber_100g":0,"proteins_100g":4.1,"salt_100g":0.13}}}""",
            ),
            "4006040002031",
        )!!
        assertEquals("Naturjoghurt 3,5 %", p.name)
        assertEquals(NutrientBasis.PER_100_G, p.basis)
        assertEquals("276.144", p.wert(Nutrient.ENERGY_KJ), "66 kcal wie aufgedruckt (Regel 56)")
        assertEquals("3.5", p.wert(Nutrient.FAT_G))
        assertEquals("4.6", p.wert(Nutrient.SUGAR_G))
        assertEquals("4.1", p.wert(Nutrient.PROTEIN_G))
        assertEquals("0.13", p.wert(Nutrient.SALT_G))
        assertEquals("4006040002031", p.strichcode)
        assertEquals(OpenFoodFacts.QUELLE, p.quelle)
    }

    @Test fun nurKcalWirdUmgerechnet() {
        val p = OpenFoodFacts.auswerten(
            json("""{"status":1,"product":{"product_name":"Saft","nutrition_data_per":"100ml","nutriments":{"energy-kcal_100g":45}}}"""),
            "123",
        )!!
        assertEquals("188.28", p.wert(Nutrient.ENERGY_KJ))
        assertEquals(NutrientBasis.PER_100_ML, p.basis)
        assertEquals("Saft", p.name)
    }

    /** Regel 56: Es gelten die aufgedruckten kcal; widersprechen sich die Zahlen, ist eine vertippt, dann die kJ. */
    @Test fun kcalWieAufDerPackung() {
        fun kcal(kj: String, kcal: String) = OpenFoodFacts.auswerten(
            json("""{"status":1,"product":{"product_name":"X","nutriments":{"energy-kj_100g":$kj,"energy-kcal_100g":$kcal}}}"""), "1",
        )!!.kcal
        assertEquals(350, kcal("1486", "350"), "aus den kJ wären es 355")
        assertEquals(355, kcal("1486", "1486"), "kJ im kcal-Feld")
    }

    /**
     * V9: Alkohol (Open Food Facts in % vol, × 0,789 in g), gesättigte Fettsäuren und Natrium (in g, gespeichert in mg)
     * kommen mit – sonst fiele jedes Bier bei der Werteprüfung auf.
     */
    @Test fun alkoholGesaettigteUndNatrium() {
        val p = OpenFoodFacts.auswerten(
            json(
                """{"status":1,"product":{"product_name":"Pils","nutrition_data_per":"100ml","nutriments":{"energy-kj_100g":180,
                "alcohol_100g":4.9,"saturated-fat_100g":0.1,"sodium_100g":0.004}}}""",
            ),
            "123",
        )!!
        assertEquals("3.8661", p.wert(Nutrient.ALCOHOL_G))
        assertEquals("0.1", p.wert(Nutrient.SATURATED_FAT_G))
        assertEquals("4", p.wert(Nutrient.SODIUM_MG))
    }

    /** V5: Antwort der Namenssuche (search.openfoodfacts.org); Marke ohne Sprachpräfix, ohne Energie kein Treffer. */
    @Test fun trefferDerNamenssuche() {
        val t = OpenFoodFacts.treffer(
            json(
                """{"hits":[
                {"code":"3017620422003","product_name":"Nutella","product_name_de":"Nutella","brands":["xx:Ferrero","xx:Nutella"],
                 "quantity":"450 g","nutrition_data_per":"100g","nutriments":{"energy-kj_100g":2252,"fat_100g":30.9,"proteins_100g":6.3}},
                {"code":"1","product_name":"Ohne Werte","nutriments":{}},
                {"code":"","product_name":"Ohne Code","nutriments":{"energy-kj_100g":100}},
                {"code":"2","nutriments":{"energy-kj_100g":100}},
                {"code":"3","product_name":"Cola","brands":"Coca-Cola, The Coca-Cola Company","nutrition_data_per":"100ml","nutriments":{"energy-kcal_100g":0.2}}
                ,{"code":"4006040A","product_name":"Code mit Buchstaben","nutriments":{"energy-kj_100g":100}},
                {"code":"123456789012345","product_name":"Code zu lang","nutriments":{"energy-kj_100g":100}},
                {"code":"5","product_name":"Kaputter Wert","nutriments":{"energy-kj_100g":100,"fat_100g":{"x":1}}},
                {"code":"6","product_name":"Riegel","brands":["xx:ritter-sport"],"nutriments":{"energy-kj_100g":2200}},
                {"code":"7","product_name":"${"N".repeat(300)}","nutriments":{"energy-kj_100g":100}}
                ],"count":5}""",
            ),
        )
        assertEquals(listOf("3017620422003", "3", "5", "6", "7"), t.map { it.strichcode })
        assertEquals("Ferrero", t[0].marke)
        assertEquals("Ritter Sport", t[3].marke)
        assertEquals(200, t[4].name!!.length)
        assertEquals("450 g", t[0].packungsgroesse)
        assertEquals("2252", t[0].wert(Nutrient.ENERGY_KJ))
        assertEquals(OpenFoodFacts.QUELLE, t[0].quelle)
        assertEquals("Coca-Cola", t[1].marke)
        assertEquals(NutrientBasis.PER_100_ML, t[1].basis)
    }

    @Test fun ohneEnergieGiltAlsNichtGefunden() =
        assertNull(OpenFoodFacts.auswerten(json("""{"status":1,"product":{"product_name":"X","nutriments":{"fat_100g":3}}}"""), "1"))

    @Test fun unbekanntesProdukt() =
        assertNull(OpenFoodFacts.auswerten(json("""{"status":0,"status_verbose":"product not found"}"""), "1"))

    @Test fun unplausiblesWirdVerworfen() {
        val p = OpenFoodFacts.auswerten(
            json("""{"status":1,"product":{"product_name":"","nutriments":{"energy-kj_100g":1000,"fat_100g":250,"carbohydrates_100g":10,"sugars_100g":20}}}"""),
            "1",
        )!!
        assertFalse(Nutrient.FAT_G in p.werte)
        assertFalse(Nutrient.SUGAR_G in p.werte)
        assertNull(p.name, "leerer Name zählt nicht")
    }
}
