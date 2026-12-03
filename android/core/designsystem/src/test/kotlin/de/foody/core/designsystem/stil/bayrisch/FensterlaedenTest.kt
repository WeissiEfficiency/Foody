package de.foody.core.designsystem.stil.bayrisch

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Die Fensterläden im Bayrischen (Schritt 7): wie weit sie beim Wechsel offen stehen. */
class FensterlaedenTest {
    /** In Ruhe offen, auf halbem Weg zu, dazwischen gleichmäßig: erst klappen sie zu, dann wieder auf. */
    @Test
    fun ladenKlappenZuUndAuf() {
        assertEquals(1f, ladenOffen(0f))
        assertEquals(0f, ladenOffen(0.5f))
        assertEquals(1f, ladenOffen(1f))
        assertEquals(0.5f, ladenOffen(0.25f), 1e-4f)
        assertEquals(0.5f, ladenOffen(0.75f), 1e-4f)
        assertTrue(ladenOffen(0.1f) > ladenOffen(0.3f))
        assertTrue(ladenOffen(0.7f) < ladenOffen(0.9f))
    }
}
