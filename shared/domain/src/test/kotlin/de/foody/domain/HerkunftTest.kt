package de.foody.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 42: Herkunft der Nährwerte aus dem bisherigen Freitext (ADR 0026). */
class HerkunftTest {
    @Test fun freitextWirdZurHerkunft() {
        assertEquals(NaehrwertHerkunft.BLS, NaehrwertHerkunft.ausQuelle("BLS 4.0 (MRI): Vollkornbrot"))
        assertEquals(NaehrwertHerkunft.STARTDATEN, NaehrwertHerkunft.ausQuelle("Näherungswert (Startdaten)"))
        assertEquals(NaehrwertHerkunft.OPEN_FOOD_FACTS, NaehrwertHerkunft.ausQuelle("Open Food Facts"))
        assertEquals(NaehrwertHerkunft.NAEHRWERTTABELLE, NaehrwertHerkunft.ausQuelle("Packung (Foto)"))
        assertEquals(NaehrwertHerkunft.EIGENE_ANGABE, NaehrwertHerkunft.ausQuelle("Eigene Angabe"))
        assertEquals(NaehrwertHerkunft.EIGENE_ANGABE, NaehrwertHerkunft.ausQuelle("Oma"))
    }

    @Test fun ohneQuelleKeineHerkunft() {
        assertNull(NaehrwertHerkunft.ausQuelle(null))
        assertNull(NaehrwertHerkunft.ausQuelle("  "))
    }

    @Test fun startdatenMitBlsQuelleSindBls() {
        // Einige Startzutaten nennen schon ihr BLS-Lebensmittel
        assertEquals(NaehrwertHerkunft.BLS, NaehrwertHerkunft.ausQuelle("BLS 4.0 (MRI): Speisesalz"))
    }

    @Test fun mitgelieferteFremdquellenSindStartdaten() {
        // Startzutaten aus USDA oder aus BLS-Lebensmitteln gemischt: mitgeliefert, keine eigene Angabe
        assertEquals(NaehrwertHerkunft.STARTDATEN, NaehrwertHerkunft.ausQuelle("USDA FoodData Central 174531: Fischsauce"))
        assertEquals(
            NaehrwertHerkunft.STARTDATEN,
            NaehrwertHerkunft.ausQuelle("berechnet aus BLS 4.0 (MRI): Butter + Weizenmehl Type 405 (1:1)"),
        )
    }

    @Test fun schweizerNaehrwertdatenbankIstStartdaten() {
        // v12: Lammkeule aus der Schweizer Nährwertdatenbank, weil der BLS keine Keule führt
        assertEquals(
            NaehrwertHerkunft.STARTDATEN,
            NaehrwertHerkunft.ausQuelle("Schweizer Nährwertdatenbank (BLV) 351178: Lamm, Gigot, roh"),
        )
    }
}
