package de.foody.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 43: Nachtrag der übrigen Werte alter Einträge, sobald die Zutaten sie kennen (Startdaten 12). */
class WeitereErgaenztTest {
    private fun heute(weitere: Map<Nutrient, String>, luecken: Set<Nutrient> = emptySet()) =
        Naehrwerte(BigDecimal("999"), BigDecimal("9"), BigDecimal("9"), BigDecimal("9"), true, weitere = weitere.mapValues { BigDecimal(it.value) }, luecken = luecken)

    @Test fun fehlendeWerteKommenDazu() {
        val e = Tagebuch.weitereErgaenzt(
            weitere = mapOf(Nutrient.FIBER_G to BigDecimal("2")),
            luecken = emptySet(),
            heute = heute(mapOf(Nutrient.FIBER_G to "3", Nutrient.IRON_MG to "1.5", Nutrient.IODINE_UG to "4"), luecken = setOf(Nutrient.IODINE_UG)),
        )
        // Ballaststoffe waren bekannt und bleiben; Eisen und Jod fehlten, Jod nur teilweise bekannt
        assertEquals(mapOf(Nutrient.FIBER_G to BigDecimal("2"), Nutrient.IRON_MG to BigDecimal("1.5"), Nutrient.IODINE_UG to BigDecimal("4")), e?.weitere)
        assertEquals(setOf(Nutrient.IODINE_UG), e?.luecken)
    }

    @Test fun teilweiseBekannteWerteNehmenDenHeutigen() {
        val e = Tagebuch.weitereErgaenzt(
            weitere = mapOf(Nutrient.IRON_MG to BigDecimal("0.5")),
            luecken = setOf(Nutrient.IRON_MG, Nutrient.PROTEIN_G),
            heute = heute(mapOf(Nutrient.IRON_MG to "1.5")),
        )
        assertEquals(mapOf(Nutrient.IRON_MG to BigDecimal("1.5")), e?.weitere)
        // Die Lücke beim Eiweiß gehört zu den festgehaltenen Makros und bleibt
        assertEquals(setOf(Nutrient.PROTEIN_G), e?.luecken)
    }

    @Test fun ohneNeueWerteAendertSichNichts() {
        assertNull(Tagebuch.weitereErgaenzt(mapOf(Nutrient.IRON_MG to BigDecimal("1")), emptySet(), heute(mapOf(Nutrient.IRON_MG to "2"))))
        assertNull(Tagebuch.weitereErgaenzt(emptyMap(), emptySet(), heute(emptyMap())))
    }

    @Test fun energieUndMakrosZaehlenNicht() {
        val e = Tagebuch.weitereErgaenzt(emptyMap(), emptySet(), heute(mapOf(Nutrient.ZINC_MG to "1")))
        assertEquals(setOf(Nutrient.ZINC_MG), e?.weitere?.keys)
    }
}
