package de.foody.core.data.bls

import de.foody.core.data.startdaten.Startdaten
import de.foody.domain.BlsDichte
import de.foody.domain.Mengensatz
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlsNachschlagTest {
    /** Der eingecheckte Auszug (Arbeitsverzeichnis der Tests ist der Modulordner). */
    private val asset = File("src/main/assets/${BlsNachschlag.ASSET}")

    @Test
    fun liestDenEchtenAuszug() = runTest {
        val alle = blsAuszugLesen(asset.readLines(Charsets.UTF_8).asSequence())
        assertTrue(alle.size > 7000, "gut 7.000 Lebensmittel, nicht ${alle.size}")
        assertEquals(alle.size, alle.map { it.code }.toSet().size, "Codes eindeutig")
        val breze = alle.single { it.code == "B723000" }
        assertEquals("Laugengebäck mit Hagelsalz", breze.name)
        assertEquals(0, BigDecimal("1191").compareTo(breze.werte[Nutrient.ENERGY_KJ]))
        assertEquals(0, BigDecimal("2.81").compareTo(breze.werte[Nutrient.SALT_G]))
    }

    @Test
    fun liestDieNeuenNaehrstoffeAusDemEchtenAuszug() {
        val alle = blsAuszugLesen(asset.readLines(Charsets.UTF_8).asSequence())
        val brot = alle.single { it.code == "B101000" }
        assertEquals(Nutrient.entries.toSet(), brot.werte.keys)
        assertEquals(0, BigDecimal("479").compareTo(brot.werte[Nutrient.SODIUM_MG]))
        assertEquals(0, BigDecimal("1.843").compareTo(brot.werte[Nutrient.IRON_MG]))
        assertEquals(0, BigDecimal("0.12").compareTo(brot.werte[Nutrient.SATURATED_FAT_G]))
        // Vitamin B6 steht im BLS in µg (168), in der App in mg
        assertEquals(0, BigDecimal("0.168").compareTo(brot.werte[Nutrient.VITAMIN_B6_MG]))
        // Jeder neue Nährstoff ist bei mindestens 80 % der Lebensmittel bekannt (Stand BLS 4.0: Jod 87 %, sonst ≥ 94 %)
        Nutrient.entries.drop(7).forEach { n ->
            val anteil = alle.count { n in it.werte }.toDouble() / alle.size
            assertTrue(anteil >= 0.8, "$n nur bei ${"%.1f".format(anteil * 100)} %")
        }
    }

    /** Regel 60: Kein Name aus BLS oder Startdaten darf als Satz mit Menge gelten, sonst sucht Foody nur noch einen Teil davon. */
    @Test
    fun namenSindKeineMengensaetze() {
        val namen = blsAuszugLesen(asset.readLines(Charsets.UTF_8).asSequence()).map { it.name } + Startdaten.zutaten(1).map { it.canonicalName }
        assertEquals(emptyList(), namen.filter { Mengensatz.lesen(it) != null })
    }

    @Test
    fun dieKopfzeileBestimmtDieSpalten() {
        val zeilen = sequenceOf("code\tname\tjod\tkj\tunbekannt\tvitaminB6", "X1\tTest\t12\t100\t7\t0.2")
        val l = blsAuszugLesen(zeilen).single()
        assertEquals(
            mapOf(Nutrient.IODINE_UG to BigDecimal("12"), Nutrient.ENERGY_KJ to BigDecimal("100"), Nutrient.VITAMIN_B6_MG to BigDecimal("0.2")),
            l.werte,
        )
    }

    @Test
    fun ohneKopfzeileGiltDieReihenfolgeDesAuszugs() {
        val l = blsAuszugLesen(sequenceOf("X1\tTest\t100\t1\t2\t3\t4\t5\t6\t7\t8\t9")).single()
        assertEquals(0, BigDecimal("3").compareTo(l.werte[Nutrient.SUGAR_G]))
        assertEquals(0, BigDecimal("4").compareTo(l.werte[Nutrient.FAT_G]))
        assertEquals(0, BigDecimal("7").compareTo(l.werte[Nutrient.SATURATED_FAT_G]))
        assertEquals(0, BigDecimal("9").compareTo(l.werte[Nutrient.SODIUM_MG]))
    }

    @Test
    fun fluessigesImEchtenAuszugHatEineDichte() {
        val alle = blsAuszugLesen(asset.readLines(Charsets.UTF_8).asSequence())
        val mitDichte = alle.filter { BlsDichte.gProMl(it) != null }
        // Stand BLS 4.0: 591 von 7.140 (Getränke, Säfte, Milch, Öle, Brühen, Suppen …), von Rum 80 % vol (0,90) bis Glukosesirup (1,43)
        assertEquals(591, mitDichte.size)
        assertTrue(mitDichte.all { BlsDichte.gProMl(it)!! in BigDecimal("0.90")..BigDecimal("1.45") })
        assertEquals(BigDecimal("1.03"), BlsDichte.gProMl(alle.single { it.code == "M111300" }))
        assertNull(BlsDichte.gProMl(alle.single { it.code == "B723000" }))
    }

    @Test
    fun suchtImEchtenAuszug() = runTest {
        val bls = BlsNachschlag({ asset.readLines(Charsets.UTF_8).asSequence() }, EmptyCoroutineContext)
        assertEquals("Breze", bls.treffer("Breze").first().vorschlagName)
        assertEquals("Leberkäse", bls.treffer("Leberkas").first().vorschlagName)
        assertEquals("Fleischpflanzerl", bls.treffer("Fleischpflanzerl").first().vorschlagName)
        assertEquals("Weizenbrötchen", bls.treffer("Semmel").first().vorschlagName)
        val leberkassemmel = bls.treffer("Leberkassemmel").map { it.vorschlagName }
        assertTrue("Leberkäse" in leberkassemmel && "Weizenbrötchen" in leberkassemmel, leberkassemmel.toString())
        assertTrue(bls.treffer("").isEmpty())
    }

    @Test
    fun leereWerteSindUnbekanntUndKommentareFallenWeg() {
        val zeilen = sequenceOf("# Kopf", "code\tname\tkj\teiweiss\tkohlenhydrate\tzucker\tfett\tballaststoffe\tsalz", "X1\tTest\t100\t\t5\t\t\t\t")
        val l = blsAuszugLesen(zeilen).single()
        assertEquals(0, BigDecimal("100").compareTo(l.werte[Nutrient.ENERGY_KJ]))
        assertNull(l.werte[Nutrient.PROTEIN_G])
        assertEquals(setOf(Nutrient.ENERGY_KJ, Nutrient.CARBS_G), l.werte.keys)
    }

    @Test
    fun trefferAlsPackungMitQuelle() = runTest {
        val bls = BlsNachschlag({ sequenceOf("B723000\tLaugengebäck mit Hagelsalz\t1191\t9.132\t50\t1.4\t4.113\t3.746\t2.81") }, EmptyCoroutineContext)
        val p = bls.treffer("Brezn").single().alsPackung()
        assertEquals("Breze", p.name)
        assertEquals(NutrientBasis.PER_100_G, p.basis)
        assertEquals("BLS 4.0 (MRI): Laugengebäck mit Hagelsalz", p.quelle)
        assertNull(p.strichcode)
        assertEquals(285, p.kcal)
    }

    private suspend fun BlsNachschlag.treffer(eingabe: String) = gerankt(eingabe).map { it.wert }
}
