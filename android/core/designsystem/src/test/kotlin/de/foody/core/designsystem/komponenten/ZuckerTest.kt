package de.foody.core.designsystem.komponenten

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class ZuckerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun imRahmen() {
        val z = Zuckerstand(32, 50)
        assertEquals(0.64f, z.anteil, 0.001f)
        assertFalse(z.ueber)
        assertEquals("32 / 50 g", z.stand)
        assertEquals("Zucker 32 von 50 Gramm Richtwert", z.satz)
    }

    @Test
    fun mitLueckenMindestens() {
        val z = Zuckerstand(32, 50, vollstaendig = false)
        assertEquals("mind. 32", z.zahl)
        assertEquals("mind. 32 / 50 g", z.stand)
        assertEquals("Zucker mindestens 32 von 50 Gramm Richtwert", z.satz)
    }

    @Test
    fun ueberDemRichtwertVoll() {
        val z = Zuckerstand(64, 50)
        assertEquals(1f, z.anteil)
        assertTrue(z.ueber)
        assertEquals("Zucker 64 von 50 Gramm Richtwert, über dem Richtwert", z.satz)
        // Genau am Richtwert ist noch nicht darüber.
        assertFalse(Zuckerstand(50, 50).ueber)
    }

    @Test
    fun nichtsUndUngueltigerRichtwert() {
        assertEquals(0f, Zuckerstand(0, 50).anteil)
        assertEquals("0 / 50 g", Zuckerstand(0, 50).stand)
        assertEquals(0f, Zuckerstand(10, 0).anteil)
        assertFalse(Zuckerstand(10, 0).ueber)
    }

    @Test
    fun grosseZahlenDeutsch() {
        assertEquals("1.200 / 75 g", Zuckerstand(1200, 75).stand)
    }

    @Test
    fun antippenErklaertDenRichtwert() {
        compose.setContent {
            FoodyTheme { ZuckerInfo(Zuckerstand(32, 50)) { androidx.compose.material3.Text("Zucker") } }
        }
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Zucker 32 von 50 Gramm Richtwert")))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText(ZUCKER_INFO).assertExists()
        compose.onNodeWithText("Verstanden").performClick()
        compose.onNodeWithText(ZUCKER_INFO).assertDoesNotExist()
    }

    @Test
    fun hinweisZumZiel() {
        assertEquals("Zucker-Richtwert: 50 g (10 % des Ziels; Obst und Milch zählen mit)", zuckerHinweis(50))
    }
}
