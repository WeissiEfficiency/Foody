package de.foody.feature.heute

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.domain.Mahlzeit
import de.foody.domain.Summe
import de.foody.feature.heute.tagebuch.TagAbschnitt
import de.foody.feature.heute.tagebuch.TagZustand
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/**
 * Heute auf dem Tablet quer: links die Szene, rechts der Tag (Einträge zum Ändern, Gegessen?, Einkauf, Eintragen).
 * Kein Eintrag steht doppelt, unter 840 dp bleibt eine Spalte.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w1170dp-h731dp")
class HeuteTabletTest {
    @get:Rule
    val compose = createComposeRule()

    private val geaendert = mutableListOf<String>()
    private val geloescht = mutableListOf<String>()
    private val gegessen = mutableListOf<String>()
    private val einkauf = mutableListOf<String>()
    private val eintragen = mutableListOf<Mahlzeit?>()
    private var alleEintraege = 0

    private val aktionen = HeuteAktionen(
        { _, _ -> }, {}, { einkauf += it }, { alleEintraege++ }, {}, { eintragen += it }, {}, { gegessen += it }, {},
    )

    private fun tag(zustand: TagZustand? = beispielTagZustand()) = HeuteTag(
        zustand,
        onAendern = { e: TagebuchEintragEntity -> geaendert += e.id },
        onLoeschen = { e: TagebuchEintragEntity -> geloescht += e.id },
    )

    private fun zeigen(
        stil: FoodyStil = FoodyStil.MILCHGLAS,
        variante: StilVariante = StilVariante.IMMERSIV,
        zustand: HeuteZustand? = beispielZustand(),
        tag: HeuteTag = tag(),
        wiederherstellen: StateRestorationTester? = null,
    ) {
        val inhalt: @Composable () -> Unit = {
            FoodyTheme(stil = stil, variante = variante, dunkel = false, unschaerfe = false) {
                HeuteScreen(zustand, aktionen, tag = tag)
            }
        }
        if (wiederherstellen == null) compose.setContent(inhalt) else wiederherstellen.setContent(inhalt)
        compose.waitForIdle()
    }

    private val rechts = hasAnyAncestor(hasTestTag(HEUTE_RECHTS))

    /** Beide Spalten da; die Einträge stehen nur rechts (mit Uhrzeit), die Bilanz nur links. */
    private fun zweiSpalten(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV) {
        zeigen(stil, variante)
        compose.onNodeWithTag(HEUTE_LINKS).assertExists()
        compose.onNodeWithTag(HEUTE_RECHTS).assertExists()
        // Bayrisch hängt die Mahlzeiten links als Schilder an den Maibaum (gewollt doppelt: Bild und Liste)
        val imBild = if (stil == FoodyStil.BAYRISCH) 1 else 0
        compose.onAllNodes(hasText("Linsensuppe", substring = true), useUnmergedTree = true).assertCountEquals(1 + imBild)
        compose.onAllNodes(hasText("Linsensuppe", substring = true) and rechts, useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodes(hasText("12:40", substring = true) and rechts, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun milchglasZweiSpalten() {
        zweiSpalten(FoodyStil.MILCHGLAS)
        // Bilanz einmal, und zwar links
        compose.onAllNodesWithText("860 / 2.000 kcal").assertCountEquals(1)
        compose.onAllNodes(hasText("860 / 2.000 kcal") and rechts).assertCountEquals(0)
    }

    @Test
    fun aendernUndLoeschen() {
        zeigen()
        compose.onNodeWithText("Linsensuppe").performScrollTo().performClick()
        assertEquals(listOf("e2"), geaendert)
        compose.onNodeWithContentDescription("Linsensuppe löschen").performScrollTo().performClick()
        assertEquals(listOf("e2"), geloescht)
    }

    @Test
    fun gegessenFragt() {
        zeigen()
        compose.onNodeWithText("Gegessen?").performScrollTo().performClick()
        compose.onNodeWithText("Ja").performClick()
        assertEquals(listOf("p1"), gegessen)
    }

    @Test
    fun einkaufUndEintragen() {
        zeigen()
        compose.onNodeWithText("9 offen").performScrollTo().performClick()
        assertEquals(listOf("l1"), einkauf)
        compose.onNodeWithTag(HEUTE_EINTRAGEN).performScrollTo().performClick()
        assertEquals(listOf<Mahlzeit?>(null), eintragen)
        compose.onNodeWithText("Alle Einträge").performScrollTo().performClick()
        assertEquals(1, alleEintraege)
    }

    /** Tag ohne Einträge und ohne Plan: rechts vier leere Mahlzeiten mit „Eintragen“. */
    @Test
    fun leererTag() {
        val leer = beispielZustand().let { z ->
            z.copy(
                naechste = null,
                tagebuch = z.tagebuch.copy(
                    summe = Summe(kcal = 0, eiweiss = 0, kohlenhydrate = 0, fett = 0, vollstaendig = true),
                    mahlzeiten = z.tagebuch.mahlzeiten.map { it.copy(eintraege = emptyList(), vorschlaege = emptyList()) },
                ),
            )
        }
        val tagLeer = beispielTagZustand().let { t -> t.copy(abschnitte = t.abschnitte.map { TagAbschnitt(it.mahlzeit, emptyList()) }) }
        zeigen(zustand = leer, tag = tag(tagLeer))
        // Vier leere Mahlzeiten und der Knopf darunter
        compose.onAllNodes(hasText("Eintragen") and rechts).assertCountEquals(5)
        compose.onAllNodesWithText("Gegessen?").assertCountEquals(0)
    }

    /** Solange der Tag lädt, bleibt die rechte Spalte leer; ohne HeuteZustand stürzt nichts ab. */
    @Test
    fun ladenOhneTag() {
        zeigen(tag = tag(null))
        compose.onNodeWithTag(HEUTE_RECHTS).assertExists()
        compose.onAllNodes(hasText("Linsensuppe", substring = true), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun ladenOhneZustand() {
        zeigen(zustand = null, tag = tag(null))
        compose.onNodeWithTag(HEUTE_LINKS).assertExists()
    }

    /** Hochformat bzw. Handy: auch mit Tag eine Spalte wie bisher. */
    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun schmalEineSpalte() {
        zeigen()
        compose.onNodeWithTag(HEUTE_INHALT).assertExists()
        compose.onNodeWithTag(HEUTE_RECHTS).assertDoesNotExist()
    }

    /** Die Rückfrage „Gegessen?“ rechts übersteht einen Neuaufbau, in Milchglas und im Stil. */
    private fun gegessenFrageUebersteht(stil: FoodyStil) {
        val wiederherstellen = StateRestorationTester(compose)
        zeigen(stil, wiederherstellen = wiederherstellen)
        val knopf = (hasText("Gegessen?") or hasContentDescription("Gegessen?", substring = true)) and rechts
        compose.onNode(knopf).performScrollTo().performClick()
        compose.onNodeWithText("Ja").assertExists()
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Ja").assertExists()
    }

    @Test fun gegessenFrageUeberstehtNeuaufbau() = gegessenFrageUebersteht(FoodyStil.MILCHGLAS)
}
