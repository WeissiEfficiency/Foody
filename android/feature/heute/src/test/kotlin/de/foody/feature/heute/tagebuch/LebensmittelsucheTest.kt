package de.foody.feature.heute.tagebuch

import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.zutaten.Packungswerte
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.ZutatArt
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 46: Produkte aus Open Food Facts in der Suche – Doppelte, eigene Strichcodes, frühere Antworten, Nebenzeile. */
class LebensmittelsucheTest {
    private fun produkt(code: String, name: String, marke: String? = null) =
        Packungswerte(name, NutrientBasis.PER_100_G, mapOf(Nutrient.ENERGY_KJ to BigDecimal(2000)), code, Packungswerte.QUELLE_OFF, marke = marke)

    private val leer = KatalogSicht(emptyList(), emptyMap())

    @Test fun doppelteUndEigeneStrichcodesFallenWeg() {
        val eigene = ZutatEntity(id = "z", canonicalName = "Meine Cola", barcode = "9", createdAt = 1, updatedAt = 1)
        val k = KatalogSicht(listOf(ZutatKurz("z", "Meine Cola")), mapOf("z" to eigene))
        val gemerkt = listOf(produkt("1", "Cola Zero", "Coca-Cola"))
        val online = listOf(
            produkt("1", "Cola Zero (online)", "Coca-Cola"), // gleicher Strichcode wie gemerkt
            produkt("2", "cola zero", "coca-cola"), // gleicher Name mit Marke
            produkt("3", "Cola Zero", "Pepsi"), // andere Marke: bleibt
            produkt("9", "Cola light", "Coca-Cola"), // Strichcode einer eigenen Zutat
        )
        val p = offProdukte(k, OffSicht(gemerkt, OffSuchergebnis("cola", online)))
        assertEquals(listOf("1", "3"), p.map { it.strichcode })
        assertEquals("Cola Zero", p.first().name)
    }

    /** Regel 44: Bei gleichem Rang kommt zuerst, was öfter eingetragen wurde. */
    @Test fun oefterEingetragenesZuerst() {
        val z = listOf(ZutatKurz("z-a", "Kornmix A"), ZutatKurz("z-b", "Kornmix B"))
        fun namen(k: KatalogSicht) = suchtreffer("Kornmix", emptyList(), k, BlsSuchergebnis.LEER).lebensmittel.map { it.name }
        assertEquals(listOf("Kornmix A", "Kornmix B"), namen(KatalogSicht(z, emptyMap())))
        assertEquals(listOf("Kornmix B", "Kornmix A"), namen(KatalogSicht(z, emptyMap(), oft = mapOf("z-b" to 2))))
    }

    @Test fun fruehereAntwortZaehltNurWoSiePasst() {
        val off = OffSicht(emptyList(), OffSuchergebnis("Milka", listOf(produkt("1", "Milka Alpenmilch"), produkt("2", "Milka Oreo"))))
        val t = suchtreffer("Milka Alpen", emptyList(), leer, BlsSuchergebnis.LEER, off)
        assertEquals(listOf("Milka Alpenmilch"), t.lebensmittel.map { it.name })
        // Der Hinweis gilt nur der Suche, zu der er kam
        val offline = off.copy(online = off.online.copy(hinweis = OFF_OFFLINE))
        assertNull(suchtreffer("Milka Alpen", emptyList(), leer, BlsSuchergebnis.LEER, offline).offHinweis)
        assertEquals(OFF_OFFLINE, suchtreffer("Milka", emptyList(), leer, BlsSuchergebnis.LEER, offline).offHinweis)
    }

    @Test fun markeZaehltBeimRangUndFehltInDerZeileWennDerNameSieNennt() {
        val off = OffSicht(listOf(produkt("1", "Kellogg's Cornflakes", "Kellogg S"), produkt("2", "Goldbären", "Haribo")), OffSuchergebnis.LEER)
        assertEquals(listOf("Goldbären"), suchtreffer("Haribo Goldbären", emptyList(), leer, BlsSuchergebnis.LEER, off).lebensmittel.map { it.name })
        val zeilen = suchtreffer("Cornflakes", emptyList(), leer, BlsSuchergebnis.LEER, off).lebensmittel
        assertEquals(listOf("Open Food Facts · je 100 g" to 478), zeilen.map { it.info to it.kcal })
        assertEquals("Open Food Facts · Haribo · je 100 g", offInfo(produkt("2", "Goldbären", "Haribo")))
    }

    /** Katalogtreffer nennen die Marke wie der Zutatenkatalog: nur, wenn sie nicht schon im Namen steht. */
    @Test fun katalogtrefferNenntArtUndMarke() {
        val z = ZutatEntity(id = "z", canonicalName = "Goldbären", energyKj = BigDecimal(2000), createdAt = 1, updatedAt = 1)
        assertEquals("Zutat · je 100 g" to 478, katalogInfo(z) to katalogKcal(z))
        assertEquals("Zutat · je 100 ml", katalogInfo(z.copy(nutrientBasis = NutrientBasis.PER_100_ML)))
        val p = z.copy(art = ZutatArt.PRODUKT, marke = "Haribo")
        assertEquals("Produkt · Haribo · je 100 g", katalogInfo(p))
        assertEquals("Produkt · je 100 g", katalogInfo(p.copy(canonicalName = "Haribo Goldbären")))
        assertEquals("Produkt · Haribo · ohne Nährwerte", katalogInfo(p.copy(energyKj = null)))
        assertEquals("Produkt · Haribo · ohne kcal", katalogInfo(p.copy(energyKj = null, fat = BigDecimal.ONE)))
    }

    /** ADR 0026, Punkt 7: Auch als eigenes Produkt im Katalog nennt ein Treffer Open Food Facts; andere Quellen nicht. */
    @Test fun katalogtrefferNenntOpenFoodFacts() {
        val p = ZutatEntity(
            id = "z", canonicalName = "Goldbären", energyKj = BigDecimal(2000), art = ZutatArt.PRODUKT, marke = "Haribo",
            nutrientSource = "Open Food Facts", naehrwertHerkunft = NaehrwertHerkunft.OPEN_FOOD_FACTS, createdAt = 1, updatedAt = 1,
        )
        assertEquals("Produkt · Haribo · Open Food Facts · je 100 g", katalogInfo(p))
        assertEquals("Produkt · Haribo · Open Food Facts, geändert · je 100 g", katalogInfo(p.copy(nutrientSource = "Open Food Facts, von Hand geändert")))
        assertEquals("Produkt · Haribo · je 100 g", katalogInfo(p.copy(naehrwertHerkunft = NaehrwertHerkunft.NAEHRWERTTABELLE, nutrientSource = "Packung (Foto)")))
    }
}
