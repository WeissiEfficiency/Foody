package de.foody.core.data.startdaten

import de.foody.core.data.bls.BlsNachschlag
import de.foody.core.data.bls.blsAuszugLesen
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Regel 50 / ADR 0026, Punkt 8: Die Startdaten nehmen die Werte des BLS 4.0, Makros und Mikros. */
class StartdatenTest {
    /** Der eingecheckte Auszug (Arbeitsverzeichnis der Tests ist der Modulordner). */
    private val auszug = blsAuszugLesen(File("src/main/assets/${BlsNachschlag.ASSET}").readLines(Charsets.UTF_8).asSequence())
        .associateBy { it.code }

    @Test
    fun jedeBlsZeileGleichtDemAuszug() {
        for (code in StartdatenBls.codes) {
            val l = StartdatenBls.lebensmittel(code)
            val imAuszug = requireNotNull(auszug[code]) { "$code fehlt im Auszug" }
            assertEquals(imAuszug.name, l.name, code)
            assertEquals(imAuszug.werte.keys, l.werte.keys, code)
            imAuszug.werte.forEach { (n, v) -> assertEquals(0, v.compareTo(l.werte.getValue(n)), "$code $n") }
        }
    }

    @Test
    fun blsZutatenTragenAlleWerteUndIhrenCode() {
        val zutaten = Startdaten.zutaten(0)
        val ausBls = zutaten.filter { it.herkunftCode != null }
        assertEquals<Set<String?>>(StartdatenBls.codes, ausBls.mapTo(HashSet()) { it.herkunftCode }, "jede BLS-Zeile wird gebraucht")
        for (z in ausBls) {
            val l = auszug.getValue(z.herkunftCode!!)
            assertEquals(NaehrwertHerkunft.BLS_PRAEFIX + l.name, z.nutrientSource, z.id)
            assertEquals(NaehrwertHerkunft.BLS, z.naehrwertHerkunft, z.id)
            assertEquals(l.werte[Nutrient.ENERGY_KJ], z.energyKj, z.id)
            assertEquals(l.werte[Nutrient.IRON_MG], z.zusatz.eisen, z.id)
        }
        // 305 von 386: Ausnahmen sind Gewürze, Mischungen und Fertigprodukte, die der BLS nicht führt
        assertTrue(ausBls.size >= 300, "${ausBls.size} Startzutaten aus dem BLS")
        assertEquals(zutaten.size, zutaten.mapTo(HashSet()) { it.id }.size, "IDs eindeutig")
        assertEquals(zutaten.size, zutaten.mapTo(HashSet()) { it.canonicalName.lowercase() }.size, "Namen eindeutig")
    }

    @Test
    fun blsZutatenKennenAlleGrundwerte() {
        // Spuren, die der BLS leer lässt, gelten als 0 (Startdaten.SPUREN); nur beim Gerstenmalzextrakt fehlen Ballaststoffe
        val grund = listOf(Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G, Nutrient.FIBER_G, Nutrient.SUGAR_G, Nutrient.SALT_G)
        val luecken = Startdaten.zutaten(0).filter { it.herkunftCode != null }.flatMap { z ->
            val w = listOf(z.energyKj, z.protein, z.carbs, z.fat, z.fiber, z.sugar, z.salt)
            grund.filterIndexed { i, _ -> w[i] == null }.map { z.id to it }
        }
        assertEquals(listOf("seed-backmalz" to Nutrient.FIBER_G), luecken)
    }

    @Test
    fun keulenAusAnderenAmtlichenDatenbanken() {
        val z = Startdaten.zutaten(0).associateBy { it.id }
        for (id in listOf("seed-lammkeule", "seed-haehnchenkeule")) {
            val k = z.getValue(id)
            assertEquals(NaehrwertHerkunft.STARTDATEN, k.naehrwertHerkunft, id)
            assertTrue(k.zusatz.werte().values.count { it != null } >= 18, "$id hat Mikros")
        }
    }
}
