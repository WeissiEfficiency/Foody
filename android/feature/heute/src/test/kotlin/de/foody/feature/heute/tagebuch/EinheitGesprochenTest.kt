package de.foody.feature.heute.tagebuch

import de.foody.domain.MeasureUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/** V15: Jede angebotene Einheit hat ein ausgeschriebenes Wort für TalkBack (Stück steht schon ausgeschrieben da); eine neue fällt hier auf. */
class EinheitGesprochenTest {
    @Test
    fun alleAngebotenen() {
        val erwartet = mapOf(
            MeasureUnit.GRAM to "Gramm", MeasureUnit.KILOGRAM to "Kilogramm", MeasureUnit.MILLILITER to "Milliliter",
            MeasureUnit.LITER to "Liter", MeasureUnit.PIECE to null,
            MeasureUnit.TABLESPOON to "Esslöffel", MeasureUnit.TEASPOON to "Teelöffel",
        )
        assertEquals<Map<MeasureUnit, String?>>(erwartet, EINTRAGEN_EINHEITEN.associateWith { it.gesprochen() })
    }
}
