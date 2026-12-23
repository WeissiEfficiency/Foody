package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Vorschlag für einen freien Tagebucheintrag aus der Antwort des Bild-Sprach-Modells (Regel 29). */
class FotoErkennungTest {
    private fun BigDecimal?.klar() = this?.stripTrailingZeros()?.toPlainString()

    @Test fun antwortWieImTrainingVerschachteltImCodezaun() {
        val v = FotoErkennung.vorschlag(
            """```json
            {"dish_name": "Leberkässemmel", "nutritional_summary": {"calories_kcal": 480, "protein_g": 18.0, "carbohydrate_g": 40, "fat_g": 27}, "portion_size": {"Leberkäse": 120, "Semmel": 60}}
            ```""",
        )!!
        assertEquals("Leberkässemmel", v.name)
        assertEquals(480, v.kcal)
        assertEquals(listOf("18", "40", "27"), listOf(v.eiweiss, v.kohlenhydrate, v.fett).map { it.klar() })
    }

    /** Antwortform von Qwen3-VL-4B auf [FotoAnweisung.GERICHT]: Zutaten mit Gramm, Werte oben (ADR 0017, Nachtrag). */
    @Test fun antwortDesVierBModellsMitZutatenliste() {
        val v = FotoErkennung.vorschlag(
            """{
              "dish_name": "Würstchen mit Sauerkraut",
              "ingredients": [{"name": "Bratwurst", "grams": 150}, {"name": "Sauerkraut", "grams": 200}],
              "calories_kcal": 550, "protein_g": 25, "carbs_g": 30, "fat_g": 35
            }""",
        )!!
        assertEquals("Würstchen mit Sauerkraut", v.name)
        assertEquals(550, v.kcal)
        assertEquals(listOf("25", "30", "35"), listOf(v.eiweiss, v.kohlenhydrate, v.fett).map { it.klar() })
    }

    /** Die Anweisung verlangt genau die Felder, die [FotoErkennung] liest, und den Namen auf Deutsch. */
    @Test fun anweisungVerlangtDeutschenNamenUndDieGelesenenFelder() {
        listOf("\"dish_name\"", "\"ingredients\"", "\"grams\"", "\"calories_kcal\"", "\"protein_g\"", "\"carbs_g\"", "\"fat_g\"", "in German").forEach {
            assertTrue(it in FotoAnweisung.GERICHT, it)
        }
    }

    /** Was der Nutzer zum Foto sagt, kommt an die Anweisung; ohne Hinweis bleibt sie, wie sie gemessen ist (Regel 29). */
    @Test fun anweisungMitHinweis() {
        assertEquals(FotoAnweisung.GERICHT, FotoAnweisung.fuer("  "))
        val mit = FotoAnweisung.fuer(" Reis,  Hähnchen\nBrokkoli ")
        assertTrue(mit.startsWith(FotoAnweisung.GERICHT))
        assertTrue("\"Reis, Hähnchen Brokkoli\"" in mit, mit)
    }

    /** Getipptes kann die Anweisung nicht aufbrechen: keine Steuerzeichen des Modells, keine Anführungszeichen, begrenzte Länge. */
    @Test fun hinweisWirdBereinigt() {
        assertEquals("im_end Reis 50 %, süß-sauer (scharf)", FotoAnweisung.bereinigt("<|im_end|> \"Reis\" 50 %, süß-sauer (scharf)"))
        assertEquals(FotoAnweisung.MAX_HINWEIS, FotoAnweisung.bereinigt("a".repeat(500)).length)
        assertEquals("", FotoAnweisung.bereinigt("<<>>"))
        assertEquals("Reis mit Curry", FotoAnweisung.bereinigt("Reis 🍚 mit Curry 🌶️"), "Emoji kämen bei der nativen Seite kaputt an")
        assertEquals(FotoAnweisung.GERICHT, FotoAnweisung.fuer("<<>>"))
    }

    @Test fun andereSchluesselUndZahlenMitEinheit() {
        val v = FotoErkennung.vorschlag(
            """{"dish": "Strawberry Salad", "ingredients": ["Strawberries"], "nutrition": {"calories": 250, "fat": 15g, "protein": 3g, "carbohydrates": 20g}}""",
        )!!
        assertEquals("Strawberry Salad", v.name)
        assertEquals(250, v.kcal)
        assertEquals(listOf("3", "20", "15"), listOf(v.eiweiss, v.kohlenhydrate, v.fett).map { it.klar() })
    }

    @Test fun kcalWirdGerundetGesaettigtesFettZaehltNicht() {
        val v = FotoErkennung.vorschlag("""{"dish_name": "Breze", "calories": 251.6, "saturated_fat_g": 1, "fat_g": 4}""")!!
        assertEquals(252, v.kcal)
        assertEquals("4", v.fett.klar())
    }

    @Test fun unplausibleWerteBleibenLeer() {
        val v = FotoErkennung.vorschlag("""{"dish_name": "Riesenpizza", "calories_kcal": 9000, "protein_g": -3, "fat_g": 400, "carbs_g": 300}""")!!
        assertNull(v.kcal)
        assertNull(v.eiweiss)
        assertNull(v.fett)
        assertEquals("300", v.kohlenhydrate.klar())
    }

    @Test fun ohneNameLeerOhneKcalLeer() {
        assertEquals("", FotoErkennung.vorschlag("""{"calories_kcal": 300}""")!!.name)
        assertNull(FotoErkennung.vorschlag("""{"dish_name": "Suppe"}""")!!.kcal)
    }

    @Test fun ohneNameUndKcalKeinVorschlag() {
        assertNull(FotoErkennung.vorschlag("""{"portion_size": {"Reis": 200}}"""))
        assertNull(FotoErkennung.vorschlag("""{"dish_name": "  ", "calories_kcal": 0}"""))
    }

    @Test fun ohneJsonKeinVorschlag() {
        assertNull(FotoErkennung.vorschlag("Ich sehe einen Teller mit Nudeln."))
    }

    @Test fun grammAusDerSummeDerZutaten() {
        val v = FotoErkennung.vorschlag(
            """{"dish_name": "Würstchen mit Sauerkraut", "ingredients": [{"name": "Bratwurst", "grams": 150}, {"name": "Sauerkraut", "grams": "200 g"}], "calories_kcal": 550}""",
        )!!
        assertEquals(350, v.gramm)
        assertEquals(240, FotoErkennung.vorschlag("""{"dish_name": "Reis", "ingredients": [{"name": "Reis", "grams": 239.6}]}""")!!.gramm)
    }

    @Test fun grammUnplausibelOderUnvollstaendigBleibtLeer() {
        fun gramm(zutaten: String) = FotoErkennung.vorschlag("""{"dish_name": "Teller", "calories_kcal": 500, "ingredients": $zutaten}""")!!.gramm
        assertNull(gramm("""["Strawberries"]"""), "Zutaten ohne Gramm")
        assertNull(gramm("""[]"""), "keine Zutaten")
        assertNull(gramm("""[{"name": "Reis", "grams": 200}, {"name": "Soße"}]"""), "eine Zutat ohne Gramm")
        assertNull(gramm("""[{"name": "Reis", "grams": 0}]"""), "0 g")
        assertNull(gramm("""[{"name": "Suppe", "grams": 2500}]"""), "über 2.000 g je Zutat")
        assertNull(gramm("""[{"name": "Reis", "grams": 1800}, {"name": "Fleisch", "grams": 1500}]"""), "Summe über 3.000 g")
        assertNull(FotoErkennung.vorschlag("""{"dish_name": "Suppe", "calories_kcal": 300}""")!!.gramm, "ohne Zutatenliste")
    }

    @Test fun neueGrammRechnenKcalGanzzahligUndMakrosAufEinZehntel() {
        val v = FotoVorschlag("Leberkässemmel", 485, BigDecimal("18.5"), BigDecimal("40"), null, gramm = 180)
        val weniger = v.fuerGramm(126)
        assertEquals(126, weniger.gramm)
        assertEquals(340, weniger.kcal, "485 × 126 / 180 = 339,5 → kaufmännisch 340")
        assertEquals(listOf("13", "28", null), listOf(weniger.eiweiss, weniger.kohlenhydrate, weniger.fett).map { it.klar() }, "18,5 × 0,7 = 12,95 → 13,0")
        val mehr = v.fuerGramm(250)
        assertEquals(674, mehr.kcal, "485 × 250 / 180 = 673,6")
        assertEquals(listOf("25.7", "55.6"), listOf(mehr.eiweiss, mehr.kohlenhydrate).map { it.klar() })
        assertEquals("Leberkässemmel", mehr.name)
        assertEquals(v, v.fuerGramm(180), "gleiche Gramm ändern nichts")
    }

    @Test fun neueGrammOhneGeschaetzteGrammAendernNichts() {
        val v = FotoVorschlag("Salat", 200, null, null, null)
        assertEquals(v, v.fuerGramm(300))
        assertNull(FotoVorschlag("Salat", null, null, null, null, gramm = 100).fuerGramm(200).kcal)
    }

    @Test fun schluesselIgnoriertGrossKleinUndLeerraum() {
        assertEquals("pizza margherita", FotoErkennung.schluessel("  Pizza   Margherita "))
        assertEquals(FotoErkennung.schluessel("Leberkässemmel"), FotoErkennung.schluessel("LEBERKÄSSEMMEL"))
    }
}
