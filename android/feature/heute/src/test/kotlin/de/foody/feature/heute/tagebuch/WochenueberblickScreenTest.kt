package de.foody.feature.heute.tagebuch

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.designsystem.FoodyTheme
import de.foody.domain.Profil
import de.foody.domain.Wochenueberblick
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Die Seite „Wochenüberblick“ (Regel 55): Karten, Wege und was der Bildschirmleser liest. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w360dp-h800dp")
class WochenueberblickScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val ausgeloest = mutableListOf<String>()

    private fun zeigen(z: WochenueberblickZustand) = compose.setContent {
        FoodyTheme {
            WochenueberblickInhalt(
                z,
                WochenueberblickAktionen(
                    onTag = { ausgeloest += "$it" }, onBlaettern = { ausgeloest += "blaettern $it" },
                    onEinstellungen = { ausgeloest += "einstellungen" }, onZurueck = { ausgeloest += "zurueck" },
                ),
            )
        }
    }

    private fun gibtEs(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun zeigtWocheMitVergleichUndLuecken() {
        zeigen(beispielWoche())
        compose.onNodeWithText("14.–20. Dezember 2026").assertExists()
        assertTrue(gibtEs("Ø über 4 Tage mit Einträgen"))
        assertTrue(gibtEs(WochenueberblickTexte.QUELLE))
        // Jede Zeile ist ein Satz; alle vier Stände kommen vor
        for (anfang in listOf("Kalium: 2.260 Milligramm", "Eisen: mindestens", "Folat: mindestens", "Jod: unbekannt", "Salz: ", "Energie: mindestens")) {
            compose.onNode(hasContentDescription(anfang, substring = true)).assertExists()
        }
        compose.onNode(hasContentDescription("Folat", substring = true) and hasContentDescription("zu wenig Daten", substring = true)).assertExists()
        compose.onNode(hasContentDescription("Salz", substring = true) and hasContentDescription("über dem Richtwert von höchstens 6 Gramm", substring = true)).assertExists()
        compose.pruefeNichtsAbgeschnitten()
    }

    @Test
    fun wege() {
        zeigen(beispielWoche())
        compose.onNodeWithContentDescription("Nächste Woche").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Vorige Woche").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("Dienstag, 15. Dezember: 2.170 kcal von 2.000 kcal Tagesziel").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Mittwoch, 16. Dezember: keine Einträge").performClick()
        compose.onNodeWithContentDescription("Zurück").performScrollTo().performClick()
        assertEquals(listOf("blaettern -1", "2026-12-15", "2026-12-16", "zurueck"), ausgeloest)
    }

    @Test
    fun ohneProfilHinweisStattVergleich() {
        zeigen(beispielWoche(Profil()))
        compose.onNodeWithText(WochenueberblickTexte.ZUM_PROFIL).performScrollTo().performClick()
        assertEquals(listOf("einstellungen"), ausgeloest)
        assertTrue(compose.onAllNodes(hasText("%", substring = true) and !hasText("der kcal", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(!gibtEs(WochenueberblickTexte.QUELLE))
        compose.pruefeNichtsAbgeschnitten()
    }

    @Test
    fun leereWoche() {
        val montag = LocalDate.of(2026, 11, 30)
        zeigen(WochenueberblickZustand(Wochenueberblick.berechnen(emptyList(), montag, BEISPIEL_FREITAG, Profil()), null, BEISPIEL_FREITAG))
        compose.onNodeWithText(WochenueberblickTexte.LEER_TITEL).assertExists()
        assertEquals(7, compose.onAllNodesWithText("keine Einträge", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertTrue(compose.onAllNodes(hasText("0 kcal", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithContentDescription("Nächste Woche").assertIsEnabled()
        compose.pruefeNichtsAbgeschnitten()
    }
}
