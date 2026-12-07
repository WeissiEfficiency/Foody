package de.foody.app.navigation

import androidx.lifecycle.Lifecycle
import org.junit.Test
import kotlin.test.assertEquals

/** Kurznamen im Diagnose-Log der Navigation: Ziel ohne Paket und Argumente, Kennung gekürzt, Lebenszyklus. */
class NavProtokollTest {
    @Test
    fun zielOhnePaketUndArgumente() {
        assertEquals(
            "Eintragen[1a2b]=STARTED",
            kurz("de.foody.app.navigation.Eintragen/{datum}/{auftrag}?mahlzeit={mahlzeit}", Lifecycle.State.STARTED, "1a2b3c4d"),
        )
    }

    @Test
    fun zielOhneArgumente() {
        assertEquals("Heute[ab12]=RESUMED", kurz("de.foody.app.navigation.Heute", Lifecycle.State.RESUMED, "ab12cd"))
    }

    @Test
    fun wurzelOhneRoute() {
        assertEquals("Wurzel[x]=CREATED", kurz(null, Lifecycle.State.CREATED, "x"))
    }
}
