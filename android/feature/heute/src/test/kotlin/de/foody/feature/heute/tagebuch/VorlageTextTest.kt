package de.foody.feature.heute.tagebuch

import de.foody.core.data.vorlagen.VorlageEingetragen
import org.junit.Test
import kotlin.test.assertEquals

/** Texte nach dem Eintragen einer Vorlage (Regel 52). */
class VorlageTextTest {
    @Test
    fun unterscheidetGeloeschtNichtsTeilweiseUndAlles() {
        assertEquals("Die Vorlage gibt es nicht mehr", vorlageEingetragenText("Mein Frühstück", null))
        assertEquals(
            "„Mein Frühstück“: nichts eingetragen, Lebensmittel fehlen oder lassen sich nicht rechnen",
            vorlageEingetragenText("Mein Frühstück", VorlageEingetragen(emptyList(), 3)),
        )
        assertEquals("„Mein Frühstück“ eingetragen · 2 ausgelassen", vorlageEingetragenText("Mein Frühstück", VorlageEingetragen(listOf("a"), 2)))
        assertEquals("„Mein Frühstück“ eingetragen", vorlageEingetragenText("Mein Frühstück", VorlageEingetragen(listOf("a", "b"), 0)))
    }
}
