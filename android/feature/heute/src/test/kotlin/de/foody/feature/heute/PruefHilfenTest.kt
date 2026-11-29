package de.foody.feature.heute

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertFailsWith

/** Die Prüfhilfen selbst: Sie müssen anschlagen, wo sie sollen, und sonst still bleiben. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class PruefHilfenTest {
    @get:Rule
    val compose = createComposeRule()

    /** „SCANNEN“ in einem zu schmalen Knopf bricht ohne Silbentrennung mitten im Wort um („SCAN / NEN“). */
    @Test
    fun umbruchMittenImWortFaelltAuf() {
        compose.setContent { Text("SCANNEN", Modifier.width(40.dp), style = TextStyle(fontSize = 16.sp)) }
        assertFailsWith<AssertionError> { compose.pruefeNichtsAbgeschnitten() }
    }

    /** Umbruch zwischen Wörtern und Trennung mit Bindestrich (Szenen mit Silbentrennung) sind in Ordnung. */
    @Test
    fun umbruchZwischenWoertenUndSilbentrennungSindErlaubt() {
        compose.setContent {
            Column {
                Text("Rezept ansehen", Modifier.width(80.dp), style = TextStyle(fontSize = 16.sp))
                Text(
                    "Leberkässemmel",
                    Modifier.width(70.dp),
                    style = TextStyle(fontSize = 16.sp, hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph),
                )
            }
        }
        compose.pruefeNichtsAbgeschnitten()
    }
}
