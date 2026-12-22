package de.foody.feature.zutaten

import de.foody.core.data.zutaten.Angleichung
import de.foody.core.data.zutaten.ZutatAngaben
import de.foody.core.data.zutaten.ZutatKurz
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.ZutatArt
import org.junit.Test
import kotlin.test.assertEquals

/** Texte des Zutatenkatalogs, mit Einzahl und Mehrzahl. */
class ZutatenTexteTest {
    private fun kurz(kcal: Int?) = ZutatKurz("x", "X", null, kcal, 0, null, false)

    @Test
    fun verwendung() {
        assertEquals("unbenutzt", verwendungText(0))
        assertEquals("in 1 Rezept", verwendungText(1))
        assertEquals("in 3 Rezepten", verwendungText(3))
    }

    /** ADR 0026, Punkte 3, 4 und 7: Art, Marke, Herkunft und Verwendung in einer Nebenzeile. */
    @Test
    fun nebenzeileImKatalog() {
        val z = kurz(100)
        fun text(z: ZutatKurz) = katalogZeile(z).text
        assertEquals("Zutat · BLS · unbenutzt", text(z.copy(herkunft = NaehrwertHerkunft.BLS)))
        assertEquals("Zutat · Startdaten · in 2 Rezepten", text(z.copy(herkunft = NaehrwertHerkunft.STARTDATEN, rezepte = 2)))
        assertEquals("Zutat · unbenutzt", text(z), "Werte ohne Quelle")
        assertEquals("Zutat · ohne Nährwerte · unbenutzt", text(kurz(null)))
        val produkt = z.copy(name = "Goldbären", art = ZutatArt.PRODUKT, marke = "Haribo", herkunft = NaehrwertHerkunft.OPEN_FOOD_FACTS)
        assertEquals("Produkt · Haribo · Open Food Facts · unbenutzt", text(produkt))
        assertEquals("Produkt · Open Food Facts · unbenutzt", text(produkt.copy(name = "Haribo Goldbären")), "Marke steht im Namen")
        assertEquals("Produkt · Open Food Facts · unbenutzt", text(produkt.copy(marke = null)))
        assertEquals("Produkt · Haribo · Open Food Facts · ohne Nährwerte · unbenutzt", text(produkt.copy(kcal = null, mitWerten = false)))
        assertEquals("Produkt · Haribo · Nährwerttabelle · unbenutzt", text(produkt.copy(herkunft = NaehrwertHerkunft.NAEHRWERTTABELLE)))
        assertEquals("Produkt · Haribo · Open Food Facts, geändert · unbenutzt", text(produkt.copy(vonHand = true)))
        assertEquals("Zutat · BLS · ohne kcal · unbenutzt", text(kurz(null).copy(herkunft = NaehrwertHerkunft.BLS, mitWerten = true)), "nur die kcal fehlen")
    }

    @Test
    fun artImEditor() {
        val a = ZutatAngaben(ZutatArt.ZUTAT, "Haribo", NaehrwertHerkunft.BLS, NaehrwertHerkunft.BLS, mitWerten = true)
        assertEquals("Art: Zutat", artText(a))
        assertEquals("Art: Produkt · Haribo", artText(a.copy(art = ZutatArt.PRODUKT)))
        assertEquals("Art: Produkt", artText(a.copy(art = ZutatArt.PRODUKT, marke = null)))
    }

    @Test
    fun herkunftImEditor() {
        fun text(jetzt: NaehrwertHerkunft?, bisher: NaehrwertHerkunft? = jetzt, mitWerten: Boolean = true) =
            herkunftText(ZutatAngaben(ZutatArt.ZUTAT, null, jetzt, bisher, mitWerten))
        val eigen = NaehrwertHerkunft.EIGENE_ANGABE
        val off = NaehrwertHerkunft.OPEN_FOOD_FACTS
        assertEquals("Herkunft: Startdaten", text(NaehrwertHerkunft.STARTDATEN))
        assertEquals("Herkunft: Open Food Facts (openfoodfacts.org), Lizenz ODbL", text(off))
        assertEquals("Herkunft: nicht angegeben", text(null))
        assertEquals("Herkunft: ohne Nährwerte", text(null, mitWerten = false))
        assertEquals("Herkunft: Eigene Angabe · ohne Nährwerte", text(eigen, mitWerten = false))
        assertEquals("Herkunft: Eigene Angabe", text(eigen, bisher = null), "bisher ohne Herkunft")
        assertEquals("Herkunft nach dem Speichern: Eigene Angabe (bisher Open Food Facts)", text(eigen, bisher = off))
        val produkt = ZutatAngaben(ZutatArt.PRODUKT, null, off, off, mitWerten = true)
        assertEquals(
            "Herkunft nach dem Speichern: Open Food Facts (openfoodfacts.org), Lizenz ODbL, von Hand geändert (bisher Open Food Facts)",
            herkunftText(produkt.copy(vonHand = true)),
        )
        assertEquals("Herkunft: Open Food Facts (openfoodfacts.org), Lizenz ODbL, von Hand geändert", herkunftText(produkt.copy(vonHand = true, bisherVonHand = true)))
        assertEquals(
            "Herkunft nach dem Speichern: Open Food Facts (openfoodfacts.org), Lizenz ODbL (bisher Open Food Facts, geändert)",
            herkunftText(produkt.copy(bisherVonHand = true)), "neu gescannt",
        )
        assertEquals("Herkunft nach dem Speichern: ohne Nährwerte (bisher BLS)", text(null, bisher = NaehrwertHerkunft.BLS, mitWerten = false))
    }

    @Test
    fun zaehlzeile() {
        assertEquals("1 Zutat", zaehlzeile(listOf(kurz(100))))
        assertEquals("3 Zutaten · 2 ohne Nährwerte", zaehlzeile(listOf(kurz(100), kurz(null), kurz(null))))
        assertEquals("1 Zutat", zaehlzeile(listOf(kurz(null).copy(mitWerten = true))), "nur ohne kcal")
        assertEquals("0 Zutaten", zaehlzeile(emptyList()))
    }

    @Test
    fun kcal() {
        assertEquals("359 kcal", kcalText(359))
        assertEquals("– kcal", kcalText(null))
        // Wie im Tagebuch, mit Tausenderpunkt
        assertEquals("1.234 kcal", kcalText(1234))
    }

    @Test
    fun vorschau() {
        val schritte = listOf(
            Angleichung.Umbenennen("a", "Zwiebeln", "Zwiebel"),
            Angleichung.KategorieErgaenzen("a", "Zwiebel", "Obst & Gemüse"),
            Angleichung.Zusammenfuehren("b", "Tomaten", "c", "Tomate"),
        )
        assertEquals(listOf("Zwiebeln → Zwiebel", "Tomaten → Tomate (zusammenführen)"), vorschauZeilen(schritte))
        val viele = (1..10).map { Angleichung.Umbenennen("$it", "A$it", "B$it") }
        val zeilen = vorschauZeilen(viele)
        assertEquals(9, zeilen.size)
        assertEquals("A8 → B8", zeilen[7])
        assertEquals("und 2 weitere", zeilen[8])
    }

    @Test
    fun kategorienUndAngepasst() {
        assertEquals("1 Kategorie ergänzt", kategorienText(1))
        assertEquals("4 Kategorien ergänzt", kategorienText(4))
        assertEquals("1 Zutat angepasst", angepasstText(1))
        assertEquals("12 Zutaten angepasst", angepasstText(12))
    }

    @Test
    fun verwendetIn() {
        assertEquals("Noch in keinem Rezept", verwendetInText(emptyList()))
        assertEquals("Verwendet in: A", verwendetInText(listOf("A")))
        assertEquals("Verwendet in: A, B", verwendetInText(listOf("A", "B")))
        assertEquals("Verwendet in: A, B und 1 weiteres", verwendetInText(listOf("A", "B", "C")))
        assertEquals("Verwendet in: A, B und 3 weitere", verwendetInText(listOf("A", "B", "C", "D", "E")))
    }

    @Test
    fun zusammenfuehrenFrageText() {
        assertEquals("„Zwiebeln“ in „Zwiebel“ zusammenführen? „Zwiebeln“ wird gelöscht.", zusammenfuehrenFrage("Zwiebeln", "Zwiebel", 0))
        assertEquals(
            "„Zwiebeln“ in „Zwiebel“ zusammenführen? 1 Rezept wird umgestellt, „Zwiebeln“ wird gelöscht.",
            zusammenfuehrenFrage("Zwiebeln", "Zwiebel", 1),
        )
        assertEquals(
            "„Zwiebeln“ in „Zwiebel“ zusammenführen? 3 Rezepte werden umgestellt, „Zwiebeln“ wird gelöscht.",
            zusammenfuehrenFrage("Zwiebeln", "Zwiebel", 3),
        )
    }

    @Test
    fun inVerwendung() {
        assertEquals("In 1 Rezept verwendet. Zum Entfernen mit einer anderen Zutat zusammenführen.", inVerwendungText(1))
        assertEquals("In 3 Rezepten verwendet. Zum Entfernen mit einer anderen Zutat zusammenführen.", inVerwendungText(3))
    }
}
