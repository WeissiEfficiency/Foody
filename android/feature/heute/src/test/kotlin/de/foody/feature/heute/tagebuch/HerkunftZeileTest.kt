package de.foody.feature.heute.tagebuch

import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.TagebuchArt
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 43: Die Zeile unter dem Namen nennt Herkunft, „geschätzt“ und Menge. */
class HerkunftZeileTest {
    private fun eintrag(art: TagebuchArt) = TagebuchEintragEntity(
        id = "e", datum = LocalDate.of(2026, 12, 16), mahlzeit = "SNACK", art = art, name = "x",
        energieKj = BigDecimal("100"), eiweiss = null, kohlenhydrate = null, fett = null, vollstaendig = true, createdAt = 1, updatedAt = 1,
    )

    @Test
    fun herkunftUndMenge() {
        val zutat = eintrag(TagebuchArt.ZUTAT).copy(menge = BigDecimal("80"), einheit = MeasureUnit.GRAM, herkunft = NaehrwertHerkunft.BLS)
        assertEquals("BLS · 80 g", herkunftZeile(zutat))
        val rezept = eintrag(TagebuchArt.REZEPT).copy(portionen = BigDecimal(2), herkunft = NaehrwertHerkunft.REZEPT)
        assertEquals("Rezept · 2 Portionen", herkunftZeile(rezept))
        val packung = eintrag(TagebuchArt.FREI).copy(menge = BigDecimal("250"), einheit = MeasureUnit.MILLILITER, herkunft = NaehrwertHerkunft.OPEN_FOOD_FACTS)
        assertEquals("Open Food Facts · 250 ml", herkunftZeile(packung))
    }

    /** Regel 57: Scheibe, Becher und Stück ausgeschrieben. */
    @Test
    fun stueckHeisstWieDasLebensmittel() {
        fun zeile(name: String, menge: String) =
            herkunftZeile(eintrag(TagebuchArt.ZUTAT).copy(name = name, menge = BigDecimal(menge), einheit = MeasureUnit.PIECE))
        assertEquals(listOf("2 Scheiben", "1 Becher", "0,5 Stück"), listOf(zeile("Vollkornbrot", "2"), zeile("Joghurt", "1"), zeile("Apfel", "0.5")))
    }

    /** Regel 57: kg und Liter auf ein Gramm bzw. einen Milliliter genau. */
    @Test
    fun kiloUndLiterAufDreiStellen() {
        fun zeile(menge: String, einheit: MeasureUnit) = herkunftZeile(eintrag(TagebuchArt.ZUTAT).copy(menge = BigDecimal(menge), einheit = einheit))
        assertEquals(
            listOf("0,125 kg", "0,004 kg", "1,5 kg", "0,075 l"),
            listOf(
                zeile("0.125", MeasureUnit.KILOGRAM), zeile("0.004", MeasureUnit.KILOGRAM), zeile("1.500", MeasureUnit.KILOGRAM),
                zeile("0.075", MeasureUnit.LITER),
            ),
        )
    }

    @Test
    fun geschaetzt() {
        val stueck = eintrag(TagebuchArt.ZUTAT)
            .copy(menge = BigDecimal.ONE, einheit = MeasureUnit.PIECE, herkunft = NaehrwertHerkunft.STARTDATEN, geschaetzt = true)
        assertEquals("Startdaten · geschätzt · 1 Stück", herkunftZeile(stueck))
        val foto = eintrag(TagebuchArt.FREI).copy(herkunft = NaehrwertHerkunft.KI_SCHAETZUNG, geschaetzt = true)
        assertEquals("Foto-Schätzung", herkunftZeile(foto), "die Herkunft sagt schon, dass es geschätzt ist")
    }

    @Test
    fun eintragVorV4() {
        assertEquals("150 g", herkunftZeile(eintrag(TagebuchArt.ZUTAT).copy(menge = BigDecimal("150"), einheit = MeasureUnit.GRAM)))
        assertNull(herkunftZeile(eintrag(TagebuchArt.FREI)))
    }
}
