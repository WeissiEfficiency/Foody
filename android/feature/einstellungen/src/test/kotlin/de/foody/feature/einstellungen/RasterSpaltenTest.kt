package de.foody.feature.einstellungen

import androidx.compose.ui.unit.dp
import org.junit.Test
import kotlin.test.assertEquals

class RasterSpaltenTest {
    @Test
    fun farbenAufDemHandyInEinerReihe() {
        // 361 dp Handy ohne Seitenränder und Karte: 297 dp
        assertEquals(4, rasterSpalten(4, 64.dp, 297.dp, gleicheReihen = true))
    }

    @Test
    fun stileWieBisher() {
        assertEquals(3, rasterSpalten(7, 88.dp, 297.dp, gleicheReihen = false))
        assertEquals(1, rasterSpalten(7, 88.dp, 50.dp, gleicheReihen = false))
    }
}
