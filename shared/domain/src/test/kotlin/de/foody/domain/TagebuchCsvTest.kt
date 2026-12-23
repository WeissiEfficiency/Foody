package de.foody.domain

import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Das Tagebuch als CSV-Tabelle (Regel 59). */
class TagebuchCsvTest {
    private val werte = Naehrwerte(
        energieKj = BigDecimal("272.50"), eiweiss = BigDecimal("11"), kohlenhydrate = BigDecimal("4.0"), fett = BigDecimal("0"),
        vollstaendig = true, zucker = BigDecimal("4"), weitere = mapOf(Nutrient.CALCIUM_MG to BigDecimal("0.0004")),
    )

    private fun eintrag(name: String = "Skyr", w: Naehrwerte = werte, geschaetzt: Boolean = false) =
        CsvEintrag(LocalDate.of(2026, 12, 3), "Frühstück", name, BigDecimal("1200.500"), "g", w, "BLS", geschaetzt)

    /** Kopf und Zeilen ohne BOM, an Semikolons geteilt (nur für Namen ohne Semikolon). */
    private fun tabelle(vararg e: CsvEintrag): List<List<String>> =
        TagebuchCsv.text(e.toList()) { it.schluessel }.removePrefix("\uFEFF").removeSuffix("\r\n").split("\r\n").map { it.split(";") }

    private fun zelle(e: CsvEintrag, spalte: String): String = tabelle(e).let { (kopf, zeile) -> zeile[kopf.indexOf(spalte)] }

    @Test
    fun aufbauFuerDeutschesExcel() {
        val text = TagebuchCsv.text(listOf(eintrag())) { it.schluessel }
        assertTrue(text.startsWith("\uFEFFDatum;Mahlzeit;Name;Menge;Einheit;Energie (kcal);kj;eiweiss;"), text)
        assertTrue(text.contains("\r\n03.12.2026;Frühstück;Skyr;1200,5;g;65;272,5;11;4;0;"), text)
        assertTrue(text.endsWith(";BLS;nein\r\n"), text)
    }

    @Test
    fun jedeZeileHatAlleSpalten() {
        val zeilen = tabelle(eintrag(), eintrag(geschaetzt = true))
        assertEquals(listOf(6 + Nutrient.entries.size + 3), zeilen.map { it.size }.distinct())
        assertEquals(listOf("Geschätzt", "nein", "ja"), zeilen.map { it.last() })
    }

    @Test
    fun fehlendesBleibtLeerUndNullIstNull() {
        val leer = Naehrwerte(null, null, null, null, vollstaendig = false)
        val e = eintrag(w = leer).copy(menge = null, einheit = null, herkunft = null)
        val zeile = tabelle(e)[1]
        assertEquals(listOf("03.12.2026", "Frühstück", "Skyr") + List(3 + Nutrient.entries.size + 2) { "" } + "nein", zeile)
        assertEquals("0", zelle(eintrag(), "fett"))
        assertEquals("", zelle(eintrag(), "eisen"))
    }

    @Test
    fun kleinstwerteWerdenNichtZuNull() {
        assertEquals("0,0004", zelle(eintrag(), "calcium"))
        assertEquals("0,0000001", zelle(eintrag(w = werte.copy(eiweiss = BigDecimal("1E-7"))), "eiweiss"))
    }

    @Test
    fun teilweiseBekanntesWirdGenannt() {
        val w = werte.copy(vollstaendig = false, zuckerVollstaendig = false, luecken = setOf(Nutrient.PROTEIN_G, Nutrient.IRON_MG))
        val text = TagebuchCsv.text(listOf(eintrag(w = w))) { it.schluessel }
        // Eisen fehlt ganz: Die leere Zelle sagt es schon
        assertTrue(text.contains(";kj, eiweiss, zucker;BLS;"), text)
    }

    @Test
    fun namenLaufenNichtAlsFormel() {
        for (boese in listOf("=1+1", "+1", "-1+cmd|' /C calc'!A0", "@SUM(A1)", "\t=1+1", "\r\n=1+1", "  =1+1", "\u200B=1+1", "＝1+1", "\u00A0@x")) {
            assertTrue(TagebuchCsv.feld(boese).startsWith("'"), "„$boese“ → ${TagebuchCsv.feld(boese)}")
        }
        // Mitten im Text nach einem Trennzeichen: Ein Excel mit Komma teilt dort
        assertEquals("Skyr,'=1+1", TagebuchCsv.feld("Skyr,=1+1"))
        assertEquals("\"Skyr; '=1+1\"", TagebuchCsv.feld("Skyr; =1+1"))
        // Auch hinter Anführungszeichen: Dort wäre das verdoppelte "" für dieses Excel ein leeres, geschlossenes Feld
        assertEquals("\"Skyr,\"\"'=1+1,x\"", TagebuchCsv.feld("Skyr,\"=1+1,x"))
        assertEquals("\"\"\"'=1+1\"", TagebuchCsv.feld("\"=1+1"))
        assertEquals("\"'=HYPERLINK(\"\"http://x\"\")\"", TagebuchCsv.feld("=HYPERLINK(\"http://x\")"))
    }

    @Test
    fun gewoehnlicheNamenBleiben() {
        for (name in listOf("Coca-Cola", "7Up", "Käse 45 % Fett", "Müsli (Nüsse + Beeren)", "a@b", "Joghurt mild, 3,5 % Fett")) assertEquals(name, TagebuchCsv.feld(name))
        assertEquals("\"Riegel \"\"Extra\"\"\"", TagebuchCsv.feld("Riegel \"Extra\""))
    }

    @Test
    fun umbruchImNamenMachtKeineNeueZeile() {
        val text = TagebuchCsv.text(listOf(eintrag("Suppe\nmit\r\nNudeln"))) { it.schluessel }
        assertEquals(2, text.removeSuffix("\r\n").split("\r\n").size)
        assertFalse(text.replace("\r\n", "").contains('\n'))
        assertTrue(text.contains(";Suppe mit  Nudeln;"), text)
    }
}
