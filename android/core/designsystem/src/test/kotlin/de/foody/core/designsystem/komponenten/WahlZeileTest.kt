package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class WahlZeileTest {
    @get:Rule
    val compose = createComposeRule()

    /**
     * Bayrisch und Grauen zeichnen rechts einen Punkt, der die Auswahl zeigt. Eine Knopf-Zeile (etwa ein Treffer in
     * Erfassen) wählt nichts aus; dort sah der leere Punkt wie ein Optionsfeld aus und fehlt deshalb.
     */
    @Test
    fun punktNurBeiAuswahlNichtBeiKnoepfen() {
        var stil by mutableStateOf(FoodyStil.BAYRISCH)
        compose.setContent {
            FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                Column {
                    WahlZeile("Auswahl", gewaehlt = false, onWahl = {})
                    WahlZeile("Haken", gewaehlt = true, onWahl = {}, haken = true)
                    WahlZeile("Knopf", gewaehlt = false, onWahl = {}, knopf = true)
                }
            }
        }
        compose.onAllNodesWithTag(WAHL_PUNKT, useUnmergedTree = true).assertCountEquals(2)
        stil = FoodyStil.GRAUEN
        compose.onAllNodesWithTag(WAHL_PUNKT, useUnmergedTree = true).assertCountEquals(2)
    }
}
