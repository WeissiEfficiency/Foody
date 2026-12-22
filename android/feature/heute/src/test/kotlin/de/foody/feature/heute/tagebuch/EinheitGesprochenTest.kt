package de.foody.feature.heute.tagebuch

import de.foody.domain.MeasureUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/** V15: Jede angebotene Einheit hat ein ausgeschriebenes Wort für TalkBack; eine neue fällt hier auf. */
class EinheitGesprochenTest {
    @Test
    fun alleAngebotenen() {
        val erwartet = mapOf(
            MeasureUnit.GRAM to "Gramm", MeasureUnit.MILLILITER to "Milliliter", MeasureUnit.PIECE to "Stück",
            MeasureUnit.TABLESPOON to "Esslöffel", MeasureUnit.TEASPOON to "Teelöffel",
        )
        assertEquals<Map<MeasureUnit, String?>>(erwartet, EINTRAGEN_EINHEITEN.associateWith { it.gesprochen() })
    }
}
