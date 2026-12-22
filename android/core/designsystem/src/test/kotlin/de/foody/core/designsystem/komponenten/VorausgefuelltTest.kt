package de.foody.core.designsystem.komponenten

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.token.FoodyFarben
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

/** Vorausgefüllte Felder (Scan, Foto): Akzentfarbe, Symbol und Zustand für TalkBack, bis der Wert sich ändert. */
@RunWith(AndroidJUnit4::class)
class VorausgefuelltTest {
    @get:Rule
    val compose = createComposeRule()

    private fun farben(an: Boolean, dunkel: Boolean = false): Pair<TextFieldColors, TextFieldColors> {
        lateinit var ergebnis: Pair<TextFieldColors, TextFieldColors>
        compose.setContent {
            FoodyTheme(dunkel = dunkel) { ergebnis = vorausgefuelltFarben(an) to OutlinedTextFieldDefaults.colors() }
        }
        compose.waitForIdle()
        return ergebnis
    }

    @Test
    fun anInAkzentfarbe() {
        val (f, _) = farben(an = true)
        val akzent = FoodyFarben.Hell.primaer
        assertEquals(akzent, f.unfocusedIndicatorColor)
        assertEquals(akzent, f.focusedIndicatorColor)
        assertEquals(akzent, f.unfocusedLabelColor)
        assertEquals(akzent, f.focusedLabelColor)
    }

    @Test
    fun anDunkel() {
        val (f, _) = farben(an = true, dunkel = true)
        assertEquals(FoodyFarben.Dunkel.primaer, f.unfocusedIndicatorColor)
    }

    @Test
    fun ausWieStandard() {
        val (f, standard) = farben(an = false)
        assertEquals(standard, f)
    }

    private val hatZustand = SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)

    private fun symbole() = compose.onAllNodesWithTag(VORAUSGEFUELLT_SYMBOL, useUnmergedTree = true).fetchSemanticsNodes().size

    /** Nicht nur die Farbe: Symbol im Feld und Zustand für TalkBack; beides geht mit der Änderung, das Feld behält den Fokus. */
    @Test
    fun symbolUndZustandBisZurAenderung() {
        var wert by mutableStateOf("480")
        compose.setContent {
            FoodyTheme { FoodyTextfeld("kcal", wert, vorausgefuellt = HERKUNFT.takeIf { wert == "480" }) { wert = it } }
        }
        val feld = compose.onNode(hasSetTextAction())
        feld.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, HERKUNFT)).performClick()
        assertEquals(1, symbole())

        feld.performTextReplacement("300")
        feld.assert(!hatZustand).assertIsFocused().assertTextContains("300")
        assertEquals(0, symbole())
    }

    /** Ein Fehler geht vor: sein Text und Rahmen, weder Symbol noch Zustand. */
    @Test
    fun fehlerGehtVor() {
        compose.setContent { FoodyTheme { FoodyTextfeld("kcal", "5000", fehler = "0 bis 1.000", hinweis = "Zum Anlegen nötig", vorausgefuellt = HERKUNFT) {} } }
        compose.onNode(hasSetTextAction()).assert(!hatZustand).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        compose.onNodeWithText("0 bis 1.000", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Zum Anlegen nötig", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(0, symbole())
    }

    private companion object {
        const val HERKUNFT = "geschätzt aus dem Foto, bitte prüfen"
    }
}
