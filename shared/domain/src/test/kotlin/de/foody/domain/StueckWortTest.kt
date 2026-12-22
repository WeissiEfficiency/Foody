package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Regel 57: Scheibe, Becher oder Stück. */
class StueckWortTest {
    @Test
    fun wortNachDemNamen() {
        listOf("Brot", "Vollkornbrot", "Vollkorntoast", "Kochschinken", "Gouda", "Salami, geräuchert").forEach {
            assertEquals(StueckWort.SCHEIBE, StueckWort.fuer(it), it)
        }
        listOf("Joghurt", "Fruchtjoghurt, Erdbeere", "Skyr", "Magerquark", "Saure Sahne").forEach {
            assertEquals(StueckWort.BECHER, StueckWort.fuer(it), it)
        }
        listOf("Apfel", "Brötchen", "Fladenbrot", "Pitabrot", "Naanbrot", "Schinkenbraten", "Döner, Fladenbrot gefüllt", "").forEach {
            assertEquals(StueckWort.STUECK, StueckWort.fuer(it), it)
        }
    }

    @Test
    fun einzahlUndMehrzahl() {
        fun wort(menge: String) = StueckWort.SCHEIBE.fuer(BigDecimal(menge))
        assertEquals(listOf("Scheibe", "Scheibe", "Scheiben", "Scheiben"), listOf("1", "1.0", "2", "0.5").map(::wort))
    }

    /** Wer in Scheiben oder Bechern wählt, bekommt auch ein Gewicht dafür vorgeschlagen, das zu einer Scheibe bzw. einem Becher passt. */
    @Test
    fun gewichtPasstZumWort() {
        listOf("Brot", "Roggenbrot", "Toast", "Schinken", "Speck", "Bacon", "Salami", "Gouda", "Emmentaler", "Edamer", "Tilsiter", "Butterkäse", "Bergkäse")
            .forEach { assertEquals(true, assertNotNull(StueckSchaetzung.gramm(it), it) in BigDecimal(5)..BigDecimal(60), it) }
        listOf("Joghurt", "Skyr", "Quark", "Schmand", "Sahne")
            .forEach { assertEquals(true, assertNotNull(StueckSchaetzung.gramm(it), it) in BigDecimal(100)..BigDecimal(500), it) }
    }
}
