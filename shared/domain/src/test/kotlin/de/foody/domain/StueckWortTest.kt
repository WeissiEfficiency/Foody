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

    /** Der Belag bestimmt weder Wort noch Gewicht, wenn der Name ein Gericht nennt oder ihn nur als Beilage. */
    @Test
    fun belagMachtNochKeineScheibe() {
        for ((name, gramm) in listOf(
            "Pizza Salami" to "350", "Steinofenpizza Schinken" to "350", "Wrap Schinken" to "250", "Burger Emmentaler" to "250",
            "Semmel Schinken" to "60", "Eier Speck" to "52", "Müsliriegel Joghurt" to "25", "Thunfischsteak gebraten mit Schinken" to "200",
            "Weizenbrötchen mit Schinkenspeck" to "60", "Linsen-Eintopf mit Speck" to null, "Hering in Sahne" to null,
            "Apfelkuchen (Quark-Öl-Teig)" to null, "Quark-Plunder" to null, "Käse-Schinken-Hörnchen" to null,
        )) {
            assertEquals(StueckWort.STUECK to gramm, StueckWort.fuer(name) to StueckSchaetzung.gramm(name)?.toPlainString(), name)
        }
    }

    /** Sorte, Belag und Zusatz ändern nichts an Scheibe und Becher. */
    @Test
    fun sorteBleibtScheibeOderBecher() {
        for ((name, erwartet) in listOf(
            "Joghurt Erdbeere" to (StueckWort.BECHER to "150"), "Quark (Magerstufe) mit Konfitüre" to (StueckWort.BECHER to "250"),
            "Roggenmischbrot mit Zwiebeln" to (StueckWort.SCHEIBE to "50"), "Brot und Butter" to (StueckWort.SCHEIBE to "50"),
            "Bio-Salami" to (StueckWort.SCHEIBE to "6"), "(Bio) Vollkorntoast" to (StueckWort.SCHEIBE to "25"),
        )) {
            assertEquals(erwartet, StueckWort.fuer(name) to StueckSchaetzung.gramm(name)?.toPlainString(), name)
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
