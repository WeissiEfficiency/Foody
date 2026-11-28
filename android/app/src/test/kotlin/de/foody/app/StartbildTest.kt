package de.foody.app

import de.foody.core.data.Darstellung
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Welches Start-Theme der nächste Kaltstart bekommt (S4): fester Grund des Stils, sonst das System. */
class StartbildTest {
    @Test
    fun milchglasMitSystemFolgtDemSystem() {
        assertNull(startDunkel(FoodyStil.MILCHGLAS, StilVariante.IMMERSIV, Darstellung.SYSTEM))
    }

    @Test
    fun milchglasMitFesterDarstellung() {
        assertEquals(true, startDunkel(FoodyStil.MILCHGLAS, StilVariante.IMMERSIV, Darstellung.DUNKEL))
        assertEquals(false, startDunkel(FoodyStil.MILCHGLAS, StilVariante.IMMERSIV, Darstellung.HELL))
    }

    @Test
    fun stileMitDunklemGrundStartenDunkel() {
        for (d in Darstellung.entries) {
            assertEquals(true, startDunkel(FoodyStil.SAGE, StilVariante.IMMERSIV, d), "Sage bei $d")
            assertEquals(true, startDunkel(FoodyStil.KREUZER, StilVariante.RUHIG, d), "Kreuzer bei $d")
            assertEquals(true, startDunkel(FoodyStil.GRAUEN, StilVariante.RUHIG, d), "Grauen Ominös bei $d")
        }
    }

    @Test
    fun stileMitHellemGrundStartenHell() {
        for (d in Darstellung.entries) {
            assertEquals(false, startDunkel(FoodyStil.ANIME, StilVariante.IMMERSIV, d), "Anime bei $d")
            assertEquals(false, startDunkel(FoodyStil.EDO, StilVariante.RUHIG, d), "Edo bei $d")
            assertEquals(false, startDunkel(FoodyStil.BAYRISCH, StilVariante.IMMERSIV, d), "Bayrisch bei $d")
            assertEquals(false, startDunkel(FoodyStil.GRAUEN, StilVariante.IMMERSIV, d), "Grauen Necronomicon bei $d")
        }
    }
}
