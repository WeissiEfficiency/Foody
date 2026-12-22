package de.foody.core.designsystem.komponenten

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

    /** Eine kurze Marke mitten in einem Wort zählt nicht. */
    @Test
    fun markeImWortZaehltNicht() {
        assertEquals("ja!", markeNebenName("ja!", "Sojajoghurt"))
        assertNull(markeNebenName("ja!", "Ja! Sojajoghurt"))
    }
}
