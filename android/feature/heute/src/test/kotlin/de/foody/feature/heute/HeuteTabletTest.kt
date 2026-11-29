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
        schrift: Float = 1f,
        wiederherstellen: StateRestorationTester? = null,
    ) {
        val inhalt: @Composable () -> Unit = {
            FoodyTheme(stil = stil, variante = variante, dunkel = false, unschaerfe = false) {
                MitSchrift(schrift) { HeuteScreen(zustand, aktionen, tag = tag) }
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
        compose.onNodeWithText("+ Eintragen").performScrollTo().performClick()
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
        compose.onAllNodes(hasText("Eintragen") and rechts).assertCountEquals(4)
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

    private fun schrift130(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV) {
        zeigen(stil, variante, schrift = 1.3f)
        compose.onNodeWithTag(HEUTE_RECHTS).assertExists()
        compose.pruefeNichtsAbgeschnitten()
    }

    @Test fun schrift130Milchglas() = schrift130(FoodyStil.MILCHGLAS)

    /** In den Stilen öffnet Antippen den Eintrag wie in „Alle Einträge“, dort führt „Ändern“ weiter. */
    private fun aendernImStil(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV) {
        zweiSpalten(stil, variante)
        compose.onNode(hasText("Linsensuppe") and rechts).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Linsensuppe ändern").performScrollTo().performClick()
        assertEquals(listOf("e2"), geaendert)
    }

    /** Gegessen? steht rechts unter der Mahlzeit und fragt nach. */
    private fun gegessenImStil(stil: FoodyStil) {
        zeigen(stil)
        compose.onNode(hasContentDescription("Gegessen?", substring = true) and rechts).performScrollTo().performClick()
        compose.onNodeWithText("Ja").performClick()
        assertEquals(listOf("p1"), gegessen)
    }

    /** Die offene Gruppe (Edo) übersteht einen Neuaufbau bei gleicher Breite. */
    @Test
    fun offeneGruppeUeberstehtNeuaufbau() {
        val wiederherstellen = StateRestorationTester(compose)
        zeigen(FoodyStil.EDO, wiederherstellen = wiederherstellen)
        compose.onNode(hasText("Linsensuppe") and rechts).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Linsensuppe ändern").assertExists()
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("Linsensuppe ändern").assertExists()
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

    @Test fun kreuzerGegessenFrageUeberstehtNeuaufbau() = gegessenFrageUebersteht(FoodyStil.KREUZER)

    @Test fun edoZweiSpalten() = aendernImStil(FoodyStil.EDO)

    @Test fun edoRuhigZweiSpalten() = aendernImStil(FoodyStil.EDO, StilVariante.RUHIG)

    @Test fun animeZweiSpalten() = aendernImStil(FoodyStil.ANIME)

    @Test fun sageZweiSpalten() = aendernImStil(FoodyStil.SAGE)

    @Test fun sageRuhigZweiSpalten() = aendernImStil(FoodyStil.SAGE, StilVariante.RUHIG)

    @Test fun edoGegessen() = gegessenImStil(FoodyStil.EDO)

    @Test fun animeGegessen() = gegessenImStil(FoodyStil.ANIME)

    @Test fun sageGegessen() = gegessenImStil(FoodyStil.SAGE)

    /** Einkauf und Eintragen stehen rechts. */
    @Test
    fun edoEinkaufRechts() {
        zeigen(FoodyStil.EDO)
        compose.onAllNodes(hasText("Einkaufszettel · 9 offen ›") and rechts, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun sageHaendlerRechts() {
        zeigen(FoodyStil.SAGE)
        compose.onAllNodes(hasText("BEIM HÄNDLER") and rechts, useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodes(hasText("CHRONIK DES TAGES"), useUnmergedTree = true).assertCountEquals(1)
    }

    @Test fun schrift130Edo() = schrift130(FoodyStil.EDO)

    @Test fun schrift130Anime() = schrift130(FoodyStil.ANIME)

    @Test fun schrift130Sage() = schrift130(FoodyStil.SAGE)

    @Test fun bayrischZweiSpalten() = aendernImStil(FoodyStil.BAYRISCH)

    @Test fun bayrischRuhigZweiSpalten() = aendernImStil(FoodyStil.BAYRISCH, StilVariante.RUHIG)

    @Test fun grauenZweiSpalten() = aendernImStil(FoodyStil.GRAUEN)

    @Test fun grauenRuhigZweiSpalten() = aendernImStil(FoodyStil.GRAUEN, StilVariante.RUHIG)

    @Test fun kreuzerZweiSpalten() = aendernImStil(FoodyStil.KREUZER)

    @Test fun kreuzerRuhigZweiSpalten() = aendernImStil(FoodyStil.KREUZER, StilVariante.RUHIG)

    @Test fun bayrischGegessen() = gegessenImStil(FoodyStil.BAYRISCH)

    @Test fun grauenGegessen() = gegessenImStil(FoodyStil.GRAUEN)

    @Test fun kreuzerGegessen() = gegessenImStil(FoodyStil.KREUZER)

    @Test
    fun bayrischEinkaufRechts() {
        zeigen(FoodyStil.BAYRISCH)
        compose.onAllNodes(hasText("Eikaufszettl · no 9 offn ›") and rechts, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun grauenExpeditionRechts() {
        zeigen(FoodyStil.GRAUEN)
        compose.onAllNodes(hasText("Expeditionsliste · 9 offen ›") and rechts, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun kreuzerFrachtraumRechts() {
        zeigen(FoodyStil.KREUZER)
        compose.onAllNodes(hasText("FRACHTRAUM · 9 OFFEN ›") and rechts, useUnmergedTree = true).assertCountEquals(1)
    }

    /** Das Auge bleibt links und öffnet „Alle Einträge“ (mit dem Übergang). */
    @Test
    fun grauenAugeBleibtLinks() {
        zeigen(FoodyStil.GRAUEN)
        compose.onNode(hasContentDescription("860 von 2.000 kcal", substring = true) and hasAnyAncestor(hasTestTag(HEUTE_LINKS)))
            .performScrollTo().performClick()
        compose.waitUntil(5_000) { alleEintraege == 1 }
    }

    @Test fun schrift130Bayrisch() = schrift130(FoodyStil.BAYRISCH)

    @Test fun schrift130Grauen() = schrift130(FoodyStil.GRAUEN)

    @Test fun schrift130Kreuzer() = schrift130(FoodyStil.KREUZER)
}
