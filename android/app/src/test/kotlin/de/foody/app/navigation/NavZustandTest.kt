package de.foody.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.KAPITELMARKE_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** R-W6: Der Zustand der Bildschirme übersteht Breitenwechsel, Kochen-Vollbild und Blättern zwischen den Seiten. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w1280dp-h800dp", application = android.app.Application::class)
class NavZustandTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var nav: NavHostController
    private var breite by mutableStateOf(411.dp)

    /** „Heute“ mit einem Zähler in `rememberSaveable`, sonst die Platzhalter. */
    private val bildschirme = Bildschirme.platzhalter.mitHeute {
        var n by rememberSaveable { mutableStateOf(0) }
        Button(onClick = { n++ }) { Text("Gezählt: $n") }
    }

    private fun starten() {
        compose.setContent {
            nav = rememberNavController()
            FoodyTheme { Box(Modifier.width(breite).fillMaxHeight()) { Hauptgeruest(nav, bildschirme) } }
        }
        compose.onNodeWithText("Gezählt: 0").performClick()
        compose.onNodeWithText("Gezählt: 1").assertExists()
    }

    @Test
    fun ueberstehtBreitenwechsel() {
        starten()
        breite = 900.dp
        compose.onNodeWithText("Gezählt: 1").assertExists()
    }

    @Test
    fun ueberstehtKochenVollbild() {
        starten()
        compose.runOnIdle { nav.navigate(Kochen("r1")) }
        compose.onNodeWithTag(KAPITELMARKE_TAG).assertDoesNotExist()
        compose.runOnIdle { nav.popBackStack() }
        compose.onNodeWithText("Gezählt: 1").assertExists()
    }

    /** Zur Woche und zurück geblättert: Heute behält seinen Zustand. */
    @Test
    fun ueberstehtBlaettern() {
        starten()
        compose.onNode(hasText("Woche") and isSelectable()).performClick()
        compose.onNodeWithText("Wochenplan").assertExists()
        compose.onNode(hasText("Heute") and isSelectable()).performClick()
        compose.onNodeWithText("Gezählt: 1").assertExists()
    }

    /** Die gezeigte Seite übersteht Drehen und Prozessende (gesichert wie der Zustand der Activity). */
    @Test
    fun seiteUeberstehtNeuaufbau() {
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent {
            nav = rememberNavController()
            FoodyTheme { Hauptgeruest(nav, bildschirme) }
        }
        compose.onNode(hasText("Woche") and isSelectable()).performClick()
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.onNode(hasText("Woche") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("Wochenplan").assertExists()
    }
}
