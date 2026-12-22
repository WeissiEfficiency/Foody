package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 57: Packungsgröße aus dem Text von Open Food Facts. */
class PackungsgroesseTest {
    private fun lesen(text: String?) = Packungsgroesse.lesen(text)?.let { "${it.menge.toPlainString()} ${it.einheit.symbol} / ${it.teile}" }

    @Test
    fun ueblicheAngaben() {
        assertEquals("450 g / 1", lesen("450 g"))
        assertEquals("500 g / 1", lesen("500g"))
        assertEquals("500 g / 1", lesen("0,5 kg"))
        assertEquals("1500 ml / 1", lesen("1.5 L"))
        assertEquals("330 ml / 1", lesen("33 cl"))
        assertEquals("1000 g / 1", lesen("1.000 g"))
        assertEquals("1000 g / 1", lesen("1,000 g"))
        assertEquals("1000 g / 1", lesen("1.000 kg"))
        assertEquals("1000 g / 1", lesen("1kge"))
        assertEquals("0.5 g / 1", lesen("0,500 g"))
        assertEquals("450 g / 1", lesen("450g (3 x 150 g)"))
        assertEquals("500 g / 1", lesen("Nussmix 500 g"))
        assertEquals("400 g / 1", lesen("Dose 400 g (Abtropfgewicht 240 g)"))
    }

    @Test
    fun mehrereTeile() {
        assertEquals("500 g / 4", lesen("4 x 125 g"))
        assertEquals("9000 ml / 6", lesen("6×1,5 l"))
        val p = Packungsgroesse.lesen("3 x 50 g")!!
        assertEquals(listOf("50", "75"), listOf(p.jeTeil, p.haelfte).map(BigDecimal::toPlainString))
        assertEquals("62.5", Packungsgroesse.lesen("125 g")!!.haelfte.toPlainString())
    }

    /** Lieber keine Knöpfe als eine falsche Menge. */
    @Test
    fun uneindeutigesZaehltNicht() {
        listOf("100 g x 4", "6 Stück à 60 g", "10 Beutel je 1,75 g", "1 500 g", "1/2 l", "2 x 4 x 125 g", "Abtropfgewicht 240 g, Füllmenge 400 g")
            .forEach { assertNull(lesen(it), "„$it“") }
    }

    @Test
    fun unbrauchbares() {
        listOf(null, "", "1 Packung", "16 oz", "0 g", "10 Stück", "5000 kg", "E450 grün").forEach { assertNull(lesen(it), "„$it“") }
    }
}
