package de.foody.feature.heute.tagebuch

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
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
import de.foody.domain.Altersgruppe
import de.foody.domain.EintragAmTag
import de.foody.domain.Geschlecht
import de.foody.domain.Profil
import de.foody.domain.Tagebuch
import de.foody.domain.Tagesziele
import de.foody.domain.Wochenueberblick
import de.foody.domain.Wochenziel
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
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
        assertTrue(gibtEs("Ø über 4 Tage mit Einträgen, heute mitgezählt"))
        assertTrue(gibtEs("${WochenueberblickTexte.WEITERE_VERGLEICH}\n${WochenueberblickTexte.HOECHSTWERT_STRICH}"))
        assertTrue(gibtEs(WochenueberblickTexte.QUELLE))
        // Jede Zeile ist ein Satz; alle vier Stände kommen vor
        for (anfang in listOf("Kalium: 2.260 Milligramm", "Eisen: mindestens", "Folat: mindestens", "Jod: unbekannt", "Salz: ", "Energie: mindestens",
            "Eiweiß: mindestens", "Heute, Freitag, 18. Dezember")) {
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
        assertTrue(compose.onAllNodes(hasText("%", substring = true) and !hasText("kcal", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(!gibtEs(WochenueberblickTexte.QUELLE))
        assertTrue(!gibtEs(WochenueberblickTexte.VERGLEICH) && !gibtEs(WochenueberblickTexte.WEITERE_VERGLEICH))
        assertTrue(compose.onAllNodes(hasText("Höchstwert", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.pruefeNichtsAbgeschnitten()
    }

    /** Der Zeitraum wird beim Blättern angesagt. */
    @Test
    fun zeitraumIstLiveRegion() {
        zeigen(beispielWoche())
        compose.onNodeWithText("14.–20. Dezember 2026").assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    /** Ab Donnerstag gilt ein anderes Ziel aus Sanitas (Regel 61): jeder Tag mit seinem, der Durchschnitt über die mit Einträgen. */
    @Test
    fun zielJeTag() {
        zeigen(beispielWoche().copy(ziele = Tagesziele(2000, listOf(Wochenziel(BEISPIEL_MONTAG.plusDays(3), 2200)))))
        compose.onNodeWithContentDescription("Dienstag, 15. Dezember: 2.170 kcal von 2.000 kcal Tagesziel").assertExists()
        compose.onNodeWithContentDescription("Donnerstag, 17. Dezember: mindestens 1.800 kcal von 2.200 kcal Tagesziel").assertExists()
        assertTrue(gibtEs("Strich im Balken: Tagesziel des Tages"))
        assertTrue(gibtEs("pro Tag, Tagesziel im Schnitt 2.100 kcal"))
        compose.pruefeNichtsAbgeschnitten()
    }

    /** Eine vergangene Woche: „heute mitgezählt“ gilt dort nie. */
    @Test
    fun vergangeneWocheOhneHeute() {
        zeigen(beispielWoche().copy(heute = BEISPIEL_FREITAG.plusWeeks(1)))
        assertTrue(gibtEs("Ø über 4 Tage mit Einträgen"))
        assertTrue(compose.onAllNodes(hasContentDescription("Heute", substring = true)).fetchSemanticsNodes().isEmpty())
    }

    /** Nur freie Einträge: ein Satz, woran es liegt, statt 18-mal „unbekannt“. */
    @Test
    fun wocheOhneVitamineUndMineralstoffe() {
        val eintrag = EintragAmTag(BEISPIEL_MONTAG, Tagebuch.freiWerte(500, BigDecimal("10"), null, null))
        val w = Wochenueberblick.berechnen(listOf(eintrag), BEISPIEL_MONTAG, BEISPIEL_FREITAG, Profil(Geschlecht.FRAU, Altersgruppe.AB_25))
        zeigen(WochenueberblickZustand(w, Tagesziele(null), BEISPIEL_FREITAG))
        assertTrue(gibtEs(WochenueberblickTexte.MIKROS))
        assertTrue(gibtEs(WochenueberblickTexte.KEINE_MIKROS))
        assertTrue(!gibtEs(WochenueberblickTexte.VERGLEICH))
        assertTrue(compose.onAllNodes(hasContentDescription("Eisen", substring = true)).fetchSemanticsNodes().isEmpty())
        // Ohne Prozent beim Salz gibt es auch keinen Strich zu erklären
        assertTrue(gibtEs(WochenueberblickTexte.WEITERE_VERGLEICH))
        compose.pruefeNichtsAbgeschnitten()
    }

    @Test
    fun leereWoche() {
        val montag = LocalDate.of(2026, 11, 30)
        zeigen(WochenueberblickZustand(Wochenueberblick.berechnen(emptyList(), montag, BEISPIEL_FREITAG, Profil()), Tagesziele(null), BEISPIEL_FREITAG))
        compose.onNodeWithText(WochenueberblickTexte.LEER_TITEL).assertExists()
        assertEquals(7, compose.onAllNodesWithText("keine Einträge", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertTrue(compose.onAllNodes(hasText("0 kcal", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithContentDescription("Nächste Woche").assertIsEnabled()
        compose.pruefeNichtsAbgeschnitten()
    }
}
