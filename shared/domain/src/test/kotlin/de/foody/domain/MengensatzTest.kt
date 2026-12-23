package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Menge, Einheit und Name aus einem gesprochenen oder getippten Satz (Regel 60). */
class MengensatzTest {
    private fun pruefe(satz: String, menge: String, einheit: MeasureUnit?, name: String) {
        val m = Mengensatz.lesen(satz)
        assertEquals(Triple(BigDecimal(menge), einheit, name), m?.let { Triple(it.menge.stripTrailingZeros().plain(), it.einheit, it.name) }, satz)
    }

    private fun BigDecimal.plain() = if (scale() < 0) setScale(0) else this

    @Test
    fun mengeVorn() {
        pruefe("200 Gramm Skyr", "200", MeasureUnit.GRAM, "Skyr")
        pruefe("200g skyr natur", "200", MeasureUnit.GRAM, "skyr natur")
        pruefe("1,5 Kilo Kartoffeln", "1.5", MeasureUnit.KILOGRAM, "Kartoffeln")
        pruefe("250 ml Milch 1,5", "250", MeasureUnit.MILLILITER, "Milch 1,5")
        pruefe("200 g 3,5 % Joghurt", "200", MeasureUnit.GRAM, "3,5 % Joghurt")
        pruefe("0,5 l Apfelschorle", "0.5", MeasureUnit.LITER, "Apfelschorle")
        pruefe("2 EL Olivenöl", "2", MeasureUnit.TABLESPOON, "Olivenöl")
        pruefe("1 Teelöffel Honig", "1", MeasureUnit.TEASPOON, "Honig")
        pruefe("  200   Gramm  Skyr. ", "200", MeasureUnit.GRAM, "Skyr")
    }

    @Test
    fun mengeHinten() {
        pruefe("Skyr 200 g", "200", MeasureUnit.GRAM, "Skyr")
        pruefe("Skyr, 200 Gramm", "200", MeasureUnit.GRAM, "Skyr")
        pruefe("Milch 3,5 % 200ml", "200", MeasureUnit.MILLILITER, "Milch 3,5 %")
        pruefe("Vollkornbrot zwei Scheiben", "2", MeasureUnit.PIECE, "Vollkornbrot")
        pruefe("7Up 330 ml", "330", MeasureUnit.MILLILITER, "7Up")
        pruefe("Milch ein halber Liter", "0.5", MeasureUnit.LITER, "Milch")
        pruefe("5 Minuten Terrine 1 Becher", "1", MeasureUnit.PIECE, "5 Minuten Terrine")
    }

    @Test
    fun zahlwoerter() {
        pruefe("zweihundert Gramm Skyr", "200", MeasureUnit.GRAM, "Skyr")
        pruefe("Zweihundertfünfzig Gramm Quark", "250", MeasureUnit.GRAM, "Quark")
        pruefe("fünfundzwanzig Gramm Butter", "25", MeasureUnit.GRAM, "Butter")
        pruefe("hundertdreißig Gramm Nudeln", "130", MeasureUnit.GRAM, "Nudeln")
        pruefe("eintausendzweihundert Gramm Kürbis", "1200", MeasureUnit.GRAM, "Kürbis")
        pruefe("zwölf Gramm Honig", "12", MeasureUnit.GRAM, "Honig")
        pruefe("einen Becher Skyr", "1", MeasureUnit.PIECE, "Skyr")
        pruefe("eine Scheibe Brot", "1", MeasureUnit.PIECE, "Brot")
    }

    @Test
    fun sehrLangesWortIstKeineZahl() = assertNull(Mengensatz.lesen("hundert".repeat(20_000) + " Gramm Skyr"))

    @Test
    fun halbeUndViertel() {
        pruefe("ein halber Liter Milch", "0.5", MeasureUnit.LITER, "Milch")
        pruefe("einen halben Liter Milch", "0.5", MeasureUnit.LITER, "Milch")
        pruefe("eine halbe Avocado", "0.5", MeasureUnit.PIECE, "Avocado")
        pruefe("halbe Gurke", "0.5", MeasureUnit.PIECE, "Gurke")
        pruefe("ein viertel Liter Sahne", "0.25", MeasureUnit.LITER, "Sahne")
        pruefe("drei viertel Liter Milch", "0.75", MeasureUnit.LITER, "Milch")
        pruefe("dreiviertel Liter Milch", "0.75", MeasureUnit.LITER, "Milch")
        pruefe("eineinhalb Liter Wasser", "1.5", MeasureUnit.LITER, "Wasser")
        pruefe("ein einhalb Liter Wasser", "1.5", MeasureUnit.LITER, "Wasser")
        pruefe("anderthalb Scheiben Brot", "1.5", MeasureUnit.PIECE, "Brot")
        pruefe("zweieinhalb Brötchen", "2.5", MeasureUnit.PIECE, "Brötchen")
        pruefe("½ Avocado", "0.5", MeasureUnit.PIECE, "Avocado")
        pruefe("1½ Liter Wasser", "1.5", MeasureUnit.LITER, "Wasser")
        pruefe("1 1/2 Liter Wasser", "1.5", MeasureUnit.LITER, "Wasser")
        pruefe("½l Milch", "0.5", MeasureUnit.LITER, "Milch")
    }

    /** Ohne Einheit zählt die Zahl nur vorn und als Stück. */
    @Test
    fun ohneEinheitStueck() {
        pruefe("zwei Eier", "2", MeasureUnit.PIECE, "Eier")
        pruefe("1 Ei", "1", MeasureUnit.PIECE, "Ei")
        pruefe("ein Apfel", "1", MeasureUnit.PIECE, "Apfel")
        pruefe("1,5 Brötchen", "1.5", MeasureUnit.PIECE, "Brötchen")
        pruefe("2 Stück Kuchen", "2", MeasureUnit.PIECE, "Kuchen")
    }

    @Test
    fun packungDoseUndPortion() {
        pruefe("eine halbe Packung Nudeln", "0.5", MeasureUnit.PACKAGE, "Nudeln")
        pruefe("2 Beutel Reis", "2", MeasureUnit.PACKAGE, "Reis")
        pruefe("eine Dose Thunfisch", "1", MeasureUnit.CAN, "Thunfisch")
        pruefe("zwei Portionen Lasagne", "2", null, "Lasagne")
    }

    /** Übliche Maße, die beim Eintragen nicht zur Wahl stehen, rechnen in g und ml. */
    @Test
    fun umgerechneteEinheiten() {
        pruefe("ein Pfund Hackfleisch", "500", MeasureUnit.GRAM, "Hackfleisch")
        pruefe("33 cl Bier", "330", MeasureUnit.MILLILITER, "Bier")
        pruefe("1.000 g Mehl", "1000", MeasureUnit.GRAM, "Mehl")
        pruefe("1.500 kg Mehl", "1.5", MeasureUnit.KILOGRAM, "Mehl")
    }

    /** Zahlen, die zum Namen gehören, und alles Unklare: der ganze Text bleibt der Name. */
    @Test
    fun namenBleibenGanz() {
        listOf(
            "", "Skyr", "200", "200 g", "Milch 1,5", "Milch 1,5 %", "1,5 % Milch", "1,5% Milch", "3,5 Prozent Milch", "1,5 Milch", "7Up", "7 Up",
            "5-Korn-Brot", "5 Korn Brot", "5 Minuten Terrine", "Eintopf", "Einkornbrot", "Dreikornbrot", "Achtel Lamm", "Cola 2", "Vitamin B 12",
            "ein paar Nüsse", "ein bisschen Käse", "ein Glas Milch", "eine Tasse Kaffee", "eine Prise Salz", "ein Löffel Honig", "0 g Skyr",
            "2 Joghurt 150 g", "4 x 125 g Joghurt", "1000 Island Dressing", "100 Grad Pizza", "Scheibe Brot", "100 % Orangensaft", "Gramm Skyr", "1/0 Liter Milch",
        ).forEach { assertNull(Mengensatz.lesen(it), it) }
    }
}
