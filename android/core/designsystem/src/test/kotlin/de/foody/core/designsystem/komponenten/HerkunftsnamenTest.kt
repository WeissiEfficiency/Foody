package de.foody.core.designsystem.komponenten

import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.ZutatArt
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Wörter für Art, Marke und Herkunft, gleich in Eintragen und Zutatenkatalog (Regel 42, 44). */
class HerkunftsnamenTest {
    @Test
    fun markeNurBeimProdukt() {
        assertEquals("Ferrero", markeZurArt(ZutatArt.PRODUKT, " Ferrero "))
        assertNull(markeZurArt(ZutatArt.PRODUKT, " "))
        assertNull(markeZurArt(ZutatArt.PRODUKT, null))
        assertNull(markeZurArt(ZutatArt.ZUTAT, "Ferrero"))
    }

    @Test
    fun markeFehltWennDerNameSieNennt() {
        assertNull(markeNebenName("Kellogg S", "Kellogg's Cornflakes"))
        assertNull(markeNebenName("Coca-Cola", "Coca Cola Zero"))
        assertNull(markeNebenName("Milka", "Schokolade von MILKA"))
        assertNull(markeNebenName("Müller", "Müller Milch"))
        assertEquals("Ferrero", markeNebenName("Ferrero", "Nutella"))
        assertNull(markeNebenName("!", "Nutella"), "nichts Lesbares")
        assertNull(markeNebenName(null, "Nutella"))
    }

    /** Nur Open Food Facts behält nach einer Änderung von Hand seinen Namen (Regel 42). */
    @Test
    fun vonHandGeaendert() {
        assertEquals("Open Food Facts, geändert", NaehrwertHerkunft.OPEN_FOOD_FACTS.anzeigename(vonHand = true))
        assertEquals("Open Food Facts", NaehrwertHerkunft.OPEN_FOOD_FACTS.anzeigename())
    }

    @Test
    fun fehlendeWerteNennenWasFehlt() {
        assertNull(fehlendeWerte(mitKcal = true, mitWerten = true))
        assertEquals("ohne kcal", fehlendeWerte(mitKcal = false, mitWerten = true))
        assertEquals("ohne Nährwerte", fehlendeWerte(mitKcal = false, mitWerten = false))
    }

    /** Eine kurze Marke mitten in einem Wort zählt nicht. */
    @Test
    fun markeImWortZaehltNicht() {
        assertEquals("ja!", markeNebenName("ja!", "Sojajoghurt"))
        assertNull(markeNebenName("ja!", "Ja! Sojajoghurt"))
    }
}
