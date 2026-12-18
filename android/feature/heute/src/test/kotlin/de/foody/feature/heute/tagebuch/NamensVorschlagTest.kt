package de.foody.feature.heute.tagebuch

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Regel 48 (V8): Namensvorschlag einer Packung ohne Namen. */
class NamensVorschlagTest {
    private val tag = LocalDate.of(2026, 12, 18)

    private fun vorschlag(getippt: String, vergeben: Set<String> = emptySet()) =
        namensVorschlag(getippt, tag, 200) { n -> vergeben.any { it.equals(n, ignoreCase = true) } }

    @Test fun suchtextSonstDatum() {
        assertEquals("Bergkäse würzig", vorschlag("  Bergkäse   würzig "))
        assertEquals("Packung vom 18.12.", vorschlag(""))
        assertEquals("Packung vom 18.12.", vorschlag("   "))
    }

    /** Nie der Name einer Zutat: „Als Produkt anlegen“ überschriebe sie sonst ohne bewusstes Tippen. */
    @Test fun nieDerNameEinerZutat() {
        assertEquals("Packung vom 18.12.", vorschlag("joghurt", setOf("Joghurt")))
        assertEquals("Packung vom 18.12. (2)", vorschlag("", setOf("Packung vom 18.12.")))
        assertEquals("Packung vom 18.12. (3)", vorschlag("", setOf("packung vom 18.12.", "Packung vom 18.12. (2)")))
    }

    @Test fun hoechstensMaxZeichen() {
        assertEquals(5, namensVorschlag("Haferflocken", tag, 5) { false }.length)
    }
}
