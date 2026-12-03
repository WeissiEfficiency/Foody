package de.foody.core.designsystem.komponenten

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Seiten, die beim Wechsel liegen bleiben (Edo, Bayrisch). */
class SeitenUebergangTest {
    /** Bis zur Mitte ist die alte Seite zu sehen, ab der Mitte die neue; in Ruhe immer die eigene. */
    @Test
    fun alteSeiteBisZurMitteDannDieNeue() {
        assertTrue(liegtSichtbar(0f))
        assertTrue(liegtSichtbar(0.3f))
        assertFalse(liegtSichtbar(0.5f))
        assertFalse(liegtSichtbar(-0.7f))
        assertTrue(liegtSichtbar(-0.5f))
        assertTrue(liegtSichtbar(-0.2f))
        assertFalse(liegtSichtbar(1f))
    }
}
