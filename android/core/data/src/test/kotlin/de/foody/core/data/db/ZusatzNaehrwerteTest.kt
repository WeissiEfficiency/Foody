package de.foody.core.data.db

import de.foody.domain.Nutrient
import org.junit.Test
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZusatzNaehrwerteTest {
    @Test
    fun spaltenSindDieNeuenNaehrstoffeUndHeissenWieIhrSchluessel() {
        assertEquals(Nutrient.entries.drop(7), ZusatzNaehrwerte.NAEHRSTOFFE)
        // Room benennt die Spalten nach den Eigenschaften: Sie müssen die Schlüssel sein (Migration, Sync, Sicherung).
        val eigenschaften = ZusatzNaehrwerte::class.java.declaredFields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
        assertEquals(ZusatzNaehrwerte.NAEHRSTOFFE.map { it.schluessel }.toSet(), eigenschaften.map { it.name }.toSet())
    }

    @Test
    fun hinUndZurueckOhneVerlust() {
        val werte = ZusatzNaehrwerte.NAEHRSTOFFE.withIndex().associate { (i, n) -> n to BigDecimal(i).add(BigDecimal("0.5")) }
        assertEquals(werte, ZusatzNaehrwerte.aus(werte).werte())
        // Energie und Makros haben eigene Spalten und zählen hier nicht
        assertEquals(ZusatzNaehrwerte(), ZusatzNaehrwerte.aus(mapOf(Nutrient.ENERGY_KJ to BigDecimal.ONE)))
    }

    @Test
    fun migrationElfAufZwoelfKenntGenauDieSpaltenVonVersionZwoelf() {
        // Eingefroren: spätere Nährstoffe kommen dazu, keiner der 21 fällt weg oder wird umbenannt
        assertEquals(21, SPALTEN_V12.size)
        assertTrue(ZusatzNaehrwerte.NAEHRSTOFFE.map { it.schluessel }.containsAll(SPALTEN_V12))
    }
}
