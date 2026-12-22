package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tagebuch: Werte je Eintrag (Rezept × Portionen, Zutat × Menge) und Summen je Mahlzeit und Tag. */
class TagebuchTest {
    private fun bd(s: String) = BigDecimal(s)
    private fun assertBd(expected: String, actual: BigDecimal?) = assertEquals(0, bd(expected).compareTo(actual!!), "$actual ≠ $expected")
    private fun profil(kj: String, basis: NutrientBasis = NutrientBasis.PER_100_G) =
        NutrientProfile(basis, mapOf(Nutrient.ENERGY_KJ to bd(kj), Nutrient.PROTEIN_G to bd("10")))

    private val reis = Ingredient("reis", "Reis", nutrients = profil("400"))
    private val milch = Ingredient("milch", "Milch", nutrients = profil("250", NutrientBasis.PER_100_ML))
    private val ei = Ingredient("ei", "Ei", ConversionInfo(pieceWeightG = bd("50")), profil("400"))
    private val bier = Ingredient("bier", "Bier")
    private val zutaten = listOf(reis, milch, ei, bier).associateBy { it.id }

    private fun rezept(vararg zeilen: RecipeIngredient) = Recipe("r", "Reisgericht", 2, zeilen.toList())

    @Test fun rezeptPortionenSkalieren() {
        val r = rezept(RecipeIngredient("a", "reis", bd("200"), MeasureUnit.GRAM)) // 800 kJ, 2 Portionen
        assertBd("400", Tagebuch.naehrwerteRezept(r, zutaten, BigDecimal.ONE).energieKj)
        assertBd("200", Tagebuch.naehrwerteRezept(r, zutaten, bd("0.5")).energieKj)
        val zwei = Tagebuch.naehrwerteRezept(r, zutaten, bd("2"))
        assertBd("800", zwei.energieKj)
        assertBd("20", zwei.eiweiss)
        assertTrue(zwei.vollstaendig)
    }

    @Test fun rezeptUnvollstaendig() {
        val r = rezept(
            RecipeIngredient("a", "reis", bd("200"), MeasureUnit.GRAM),
            RecipeIngredient("b", "bier", bd("1"), MeasureUnit.LITER),
        )
        val w = Tagebuch.naehrwerteRezept(r, zutaten, BigDecimal.ONE)
        assertFalse(w.vollstaendig)
        assertBd("400", w.energieKj)
    }

    @Test fun zutatGrammMlUndStueck() {
        assertBd("600", Tagebuch.naehrwerteZutat(reis, bd("150"), MeasureUnit.GRAM)?.energieKj)
        assertBd("500", Tagebuch.naehrwerteZutat(milch, bd("200"), MeasureUnit.MILLILITER)?.energieKj)
        assertBd("400", Tagebuch.naehrwerteZutat(ei, bd("2"), MeasureUnit.PIECE)?.energieKj)
        assertBd("15", Tagebuch.naehrwerteZutat(reis, bd("150"), MeasureUnit.GRAM)?.eiweiss)
    }

    @Test fun zutatNichtUmrechenbar() {
        assertNull(Tagebuch.naehrwerteZutat(reis, bd("2"), MeasureUnit.PIECE), "Stück ohne Stückgewicht")
        assertNull(Tagebuch.naehrwerteZutat(bier, bd("500"), MeasureUnit.MILLILITER), "keine Nährwerte")
    }

    private fun werte(kcal: Int?, vollstaendig: Boolean = true) =
        Naehrwerte(kcal?.let { bd(it.toString()).multiply(bd("4.184")) }, bd("5"), null, null, vollstaendig)

    @Test fun bilanzSummiertUndGibtLueckenWeiter() {
        val b = Tagebuch.bilanz(
            listOf(
                EintragWerte(Mahlzeit.FRUEHSTUECK, werte(100)),
                EintragWerte(Mahlzeit.FRUEHSTUECK, werte(200)),
                EintragWerte(Mahlzeit.ABENDESSEN, werte(300, vollstaendig = false)),
            ),
        )
        assertEquals(600, b.tag.kcal)
        assertEquals(15, b.tag.eiweiss)
        assertFalse(b.tag.vollstaendig)
        assertEquals(300, b.jeMahlzeit.getValue(Mahlzeit.FRUEHSTUECK).kcal)
        assertTrue(b.jeMahlzeit.getValue(Mahlzeit.FRUEHSTUECK).vollstaendig)
        assertFalse(Mahlzeit.MITTAGESSEN in b.jeMahlzeit)
    }

    @Test fun eintragOhneEnergieZaehltNullUndIstUnvollstaendig() {
        val b = Tagebuch.bilanz(listOf(EintragWerte(Mahlzeit.SNACK, werte(null))))
        assertEquals(0, b.tag.kcal)
        assertFalse(b.tag.vollstaendig)
    }

    @Test fun offeneVorschlaegeOhneUebernommene() =
        assertEquals(listOf("a", "c"), Tagebuch.offeneVorschlaege(listOf("a", "b", "c"), { it }, setOf("b")))

    /** Die Summe passt zu den angezeigten Zeilen: 2 × 100,4 kcal → Zeilen 100 + 100, Summe 200 (nicht 201). */
    @Test fun summeAusGerundetenZeilen() {
        val kj = bd("100.4") * bd("4.184") // 420,0736 kJ ≈ 100,4 kcal
        val zeile = Naehrwerte(kj, null, null, null, true)
        assertEquals(100, zeile.kcal)
        val b = Tagebuch.bilanz(listOf(EintragWerte(Mahlzeit.SNACK, zeile), EintragWerte(Mahlzeit.SNACK, zeile)))
        assertEquals(200, b.tag.kcal)
        assertEquals(200, b.jeMahlzeit.getValue(Mahlzeit.SNACK).kcal)
    }

    private val w = Naehrwerte(bd("400"), bd("10"), null, bd("2"), vollstaendig = false)

    @Test fun skaliertImVerhaeltnis() {
        val s = Tagebuch.skaliert(TagebuchArt.REZEPT, w, bd("1"), bd("1.5"))
        assertBd("600", s.energieKj)
        assertBd("15", s.eiweiss)
        assertNull(s.kohlenhydrate)
        assertBd("3", s.fett)
        assertFalse(s.vollstaendig, "vollständig bleibt, wie es war")
    }

    @Test fun skaliertNichtOhneAenderung() {
        assertEquals(w, Tagebuch.skaliert(TagebuchArt.ZUTAT, w, bd("150"), bd("150.0")))
        assertEquals(w, Tagebuch.skaliert(TagebuchArt.ZUTAT, w, null, bd("200")))
        assertEquals(w, Tagebuch.skaliert(TagebuchArt.ZUTAT, w, bd("0"), bd("200")))
        assertEquals(w, Tagebuch.skaliert(TagebuchArt.REZEPT, w, bd("1"), null))
    }

    @Test fun freiWirdNieSkaliert() {
        assertEquals(w, Tagebuch.skaliert(TagebuchArt.FREI, w, bd("1"), bd("2")))
    }

    @Test fun freiWerteKcalInKj() {
        val f = Tagebuch.freiWerte(100, bd("5"), null, null)
        assertBd(bd("100").multiply(NutritionResult.KJ_JE_KCAL).toPlainString(), f.energieKj)
        assertEquals(100, f.kcal)
        assertTrue(f.vollstaendig)
        assertBd("5", f.eiweiss)
    }

    /** Mehrfaches Ändern darf die Nachkommastellen nicht aufblähen (Sync erlaubt höchstens 20). */
    @Test fun mehrfachSkaliertBleibtImRahmen() {
        var werte = Naehrwerte(bd("1464"), bd("2.7"), null, null, vollstaendig = true)
        var portionen = bd("1")
        for (neu in listOf("1.5", "0.75", "3", "1.25", "0.5")) {
            werte = Tagebuch.skaliert(TagebuchArt.REZEPT, werte, portionen, bd(neu))
            portionen = bd(neu)
        }
        assertTrue(werte.energieKj!!.scale() <= 6 && werte.eiweiss!!.scale() <= 6, "${werte.energieKj} / ${werte.eiweiss}")
        assertBd("732", werte.energieKj)
        assertBd("1.35", werte.eiweiss)
    }

    @Test
    fun zielAnteilVonNullBisEins() {
        assertEquals(0.5f, zielAnteil(1000, 2000))
        assertEquals(1f, zielAnteil(2500, 2000), "über dem Ziel bleibt es voll")
        assertEquals(0f, zielAnteil(0, 2000))
    }

    @Test
    fun zielAnteilOhneSinnvollesZiel() {
        assertNull(zielAnteil(800, null))
        assertNull(zielAnteil(800, 0), "kein Teilen durch 0")
        assertNull(zielAnteil(0, 0), "kein NaN")
        assertNull(zielAnteil(800, -5))
    }

    // Zucker (Regel 36): Gesamtzucker wie die Makros festhalten, Lücken weitergeben

    private val apfel = Ingredient(
        "apfel", "Apfel",
        nutrients = NutrientProfile(NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to bd("220"), Nutrient.SUGAR_G to bd("10"))),
    )
    private val mitApfel = zutaten + (apfel.id to apfel)

    @Test fun zuckerAusRezeptJePortion() {
        val r = rezept(RecipeIngredient("a", "apfel", bd("300"), MeasureUnit.GRAM)) // 30 g Zucker, 2 Portionen
        val w = Tagebuch.naehrwerteRezept(r, mitApfel, bd("1"))
        assertBd("15", w.zucker)
        assertTrue(w.zuckerVollstaendig)
        assertBd("30", Tagebuch.naehrwerteZutat(apfel, bd("300"), MeasureUnit.GRAM)?.zucker)
    }

    @Test fun zuckerTeilweiseBekannt() {
        val r = rezept(
            RecipeIngredient("a", "apfel", bd("200"), MeasureUnit.GRAM),
            RecipeIngredient("b", "reis", bd("100"), MeasureUnit.GRAM),
        )
        val w = Tagebuch.naehrwerteRezept(r, mitApfel, bd("2"))
        assertBd("20", w.zucker)
        assertFalse(w.zuckerVollstaendig)
        assertTrue(w.vollstaendig, "Energie ist vollständig")
        assertNull(Tagebuch.naehrwerteRezept(rezept(RecipeIngredient("b", "reis", bd("100"), MeasureUnit.GRAM)), mitApfel, bd("1")).zucker)
    }

    @Test fun zuckerSkaliertMit() {
        val w = Tagebuch.naehrwerteZutat(apfel, bd("100"), MeasureUnit.GRAM)!!
        val neu = Tagebuch.skaliert(TagebuchArt.ZUTAT, w, bd("100"), bd("250"))
        assertBd("25", neu.zucker)
        assertTrue(neu.zuckerVollstaendig)
    }

    @Test fun freiMitUndOhneZucker() {
        val mit = Tagebuch.freiWerte(200, null, null, null, zucker = bd("12.5"))
        assertBd("12.5", mit.zucker)
        assertTrue(mit.zuckerVollstaendig)
        val ohne = Tagebuch.freiWerte(200, null, null, null)
        assertNull(ohne.zucker)
        assertFalse(ohne.zuckerVollstaendig)
    }

    @Test fun zuckerSummeMitLuecken() {
        fun mitZucker(g: String?, ganz: Boolean = true) =
            Naehrwerte(bd("418.4"), null, null, null, true, g?.let(::bd), ganz)
        val voll = Tagebuch.bilanz(listOf(EintragWerte(Mahlzeit.FRUEHSTUECK, mitZucker("12.4")), EintragWerte(Mahlzeit.MITTAGESSEN, mitZucker("20.3"))))
        assertEquals(33, voll.tag.zucker)
        assertTrue(voll.tag.zuckerVollstaendig)
        val unbekannt = Tagebuch.bilanz(listOf(EintragWerte(Mahlzeit.FRUEHSTUECK, mitZucker("12")), EintragWerte(Mahlzeit.MITTAGESSEN, mitZucker(null))))
        assertEquals(12, unbekannt.tag.zucker)
        assertFalse(unbekannt.tag.zuckerVollstaendig)
        val teilweise = Tagebuch.bilanz(listOf(EintragWerte(Mahlzeit.FRUEHSTUECK, mitZucker("12", ganz = false))))
        assertFalse(teilweise.tag.zuckerVollstaendig)
        assertTrue(Tagebuch.bilanz(emptyList()).tag.zuckerVollstaendig)
    }

    @Test fun zuckerRichtwertZehnProzentVomKcalZiel() {
        assertEquals(50, zuckerRichtwert(2000))
        assertEquals(45, zuckerRichtwert(1800))
        assertEquals(63, zuckerRichtwert(2500)) // 62,5 kaufmännisch auf
        assertEquals(50, zuckerRichtwert(null))
        assertEquals(50, zuckerRichtwert(0))
        assertEquals(50, zuckerRichtwert(-5))
    }

    // Regel 43: alle Nährwerte im Tagebuch, Lücken und „mind.“ (V2, V3)
    private fun profilMit(vararg werte: Pair<Nutrient, String>) = NutrientProfile(NutrientBasis.PER_100_G, werte.associate { (n, v) -> n to bd(v) })
    private val hafer = Ingredient(
        "hafer", "Hafer",
        nutrients = profilMit(Nutrient.ENERGY_KJ to "1500", Nutrient.PROTEIN_G to "13", Nutrient.FIBER_G to "10", Nutrient.IRON_MG to "4"),
    )
    private val banane = Ingredient("banane", "Banane", nutrients = profilMit(Nutrient.ENERGY_KJ to "400", Nutrient.FIBER_G to "2"))
    private val obst = mapOf(hafer.id to hafer, banane.id to banane)

    @Test fun eintragHaeltAlleNaehrwerteUndLuecken() {
        val r = rezept(RecipeIngredient("a", "hafer", bd("100"), MeasureUnit.GRAM), RecipeIngredient("b", "banane", bd("100"), MeasureUnit.GRAM))
        val w = Tagebuch.naehrwerteRezept(r, obst, BigDecimal.ONE)
        assertBd("6", w.weitere[Nutrient.FIBER_G])
        assertBd("2", w.weitere[Nutrient.IRON_MG])
        assertEquals(setOf(Nutrient.PROTEIN_G, Nutrient.IRON_MG), w.luecken, "nur für den Hafer bekannt")
        assertBd("6.5", w.eiweiss)
        assertTrue(w.weitere.keys.none { it in Tagebuch.KERN }, "Energie, Makros und Zucker stehen in eigenen Feldern")
        assertNull(w.weitere[Nutrient.VITAMIN_C_MG], "unbekannt bleibt unbekannt")
        val z = Tagebuch.naehrwerteZutat(hafer, bd("50"), MeasureUnit.GRAM)!!
        assertBd("2", z.weitere[Nutrient.IRON_MG])
        assertEquals(emptySet(), z.luecken)
    }

    @Test fun skaliertAuchDieUebrigenWerte() {
        val w = Tagebuch.naehrwerteZutat(hafer, bd("100"), MeasureUnit.GRAM)!!
        val neu = Tagebuch.skaliert(TagebuchArt.ZUTAT, w, bd("100"), bd("150"))
        assertBd("15", neu.weitere[Nutrient.FIBER_G])
        assertBd("6", neu.weitere[Nutrient.IRON_MG])
    }

    @Test fun freiOhneGetippteWerteBehaeltDieUebrigenWerte() {
        val alt = Tagebuch.naehrwerteZutat(hafer, bd("100"), MeasureUnit.GRAM)!!.copy(luecken = setOf(Nutrient.IRON_MG))
        val feld = Tagebuch.freiWerte(717, bd("26"), null, null)
        val neu = Tagebuch.freiGeaendert(alt, feld, bd("100"), bd("200"), getippt = false)
        assertBd("20", neu.weitere[Nutrient.FIBER_G])
        assertBd("8", neu.weitere[Nutrient.IRON_MG])
        assertEquals(setOf(Nutrient.IRON_MG), neu.luecken)
        assertBd("26", neu.eiweiss)
        assertEquals(717, neu.kcal)
        val gleich = Tagebuch.freiGeaendert(alt, feld, bd("100"), null, getippt = false)
        assertBd("10", gleich.weitere[Nutrient.FIBER_G])
    }

    /** Ein frei eingetragenes Rezept aus einer Vorlage kann unvollständig sein; Verschieben oder neue Menge ändert daran nichts. */
    @Test fun freiOhneGetippteWerteBleibtUnvollstaendig() {
        val alt = Naehrwerte(bd("4184"), bd("20"), null, null, vollstaendig = false, zucker = bd("8"), zuckerVollstaendig = false, luecken = setOf(Nutrient.ENERGY_KJ))
        val feld = Tagebuch.freiWerte(1000, bd("20"), null, null, zucker = bd("8"))
        val neu = Tagebuch.freiGeaendert(alt, feld, null, null, getippt = false)
        assertFalse(neu.vollstaendig)
        assertFalse(neu.zuckerVollstaendig)
        val ganz = Tagebuch.freiGeaendert(alt.copy(vollstaendig = true, zuckerVollstaendig = true, luecken = emptySet()), feld, null, null, getippt = false)
        assertTrue(ganz.vollstaendig && ganz.zuckerVollstaendig)
        // Getippt gilt, was dasteht
        val getippt = Tagebuch.freiGeaendert(alt, feld, null, null, getippt = true)
        assertTrue(getippt.vollstaendig && getippt.zuckerVollstaendig)
        // Ohne Zucker ist er weiter unbekannt
        val ohne = Tagebuch.freiGeaendert(alt.copy(zucker = null), Tagebuch.freiWerte(1000, null, null, null), null, null, getippt = false)
        assertFalse(ohne.zuckerVollstaendig)
    }

    @Test fun freiMitGetipptenWertenVerwirftDieUebrigenWerte() {
        val alt = Tagebuch.naehrwerteZutat(hafer, bd("100"), MeasureUnit.GRAM)!!.copy(luecken = setOf(Nutrient.IRON_MG))
        val feld = Tagebuch.freiWerte(300, bd("10"), null, null)
        val neu = Tagebuch.freiGeaendert(alt, feld, bd("100"), bd("200"), getippt = true)
        assertEquals(feld, neu)
        assertEquals(emptyMap(), neu.weitere)
        assertEquals(emptySet(), neu.luecken)
    }

    @Test fun makroSummeMitLuecken() {
        val voll = Naehrwerte(bd("418.4"), bd("5"), bd("10"), bd("2"), true)
        val teilweise = Naehrwerte(bd("418.4"), null, bd("3"), bd("1"), true, luecken = setOf(Nutrient.CARBS_G))
        val tag = Tagebuch.bilanz(listOf(EintragWerte(Mahlzeit.FRUEHSTUECK, voll), EintragWerte(Mahlzeit.MITTAGESSEN, teilweise))).tag
        assertEquals(5, tag.eiweiss)
        assertFalse(tag.eiweissVollstaendig, "Eiweiß fehlt beim zweiten Eintrag")
        assertEquals(13, tag.kohlenhydrate)
        assertFalse(tag.kohlenhydrateVollstaendig, "KH nur teilweise bekannt")
        assertTrue(tag.fettVollstaendig)
        val leer = Tagebuch.bilanz(emptyList()).tag
        assertTrue(leer.eiweissVollstaendig && leer.kohlenhydrateVollstaendig && leer.fettVollstaendig)
        val nurVoll = Tagebuch.bilanz(listOf(EintragWerte(Mahlzeit.FRUEHSTUECK, voll))).jeMahlzeit.getValue(Mahlzeit.FRUEHSTUECK)
        assertTrue(nurVoll.eiweissVollstaendig && nurVoll.kohlenhydrateVollstaendig && nurVoll.fettVollstaendig)
    }
}
