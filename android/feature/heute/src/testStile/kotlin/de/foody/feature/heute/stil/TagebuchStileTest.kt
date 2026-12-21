package de.foody.feature.heute.stil

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.kurzname
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.Mahlzeit
import de.foody.domain.Summe
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import de.foody.feature.heute.tagebuch.EintragenStart
import de.foody.feature.heute.tagebuch.TagAbschnitt
import de.foody.feature.heute.tagebuch.TagZustand
import de.foody.feature.heute.tagebuch.TagebuchTagRoute
import de.foody.feature.heute.tagebuch.TagebuchTagViewModel
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.warteAufText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.test.assertEquals

/**
 * Tagebuch-Szenen der Stile R–V in Immersiv: Titel für TalkBack „Tagebuch“, Tag blättern, Eintrag öffnen und
 * löschen, „+“ und leere Mahlzeit öffnen Eintragen (mit der Mahlzeit der Zeile).
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h891dp")
class TagebuchStileTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val heute = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private lateinit var tagebuch: TagebuchRepository
    private var aktuell = heute
    private var zurueck = 0

    /** Was „Eintragen“ geöffnet hätte (in der App: die Seite Eintragen). */
    private val eintragen = mutableListOf<EintragenStart>()

    @Before
    fun setUp() {
        db = testDatenbank()
        tagebuch = TagebuchRepository(db) { 1L }
        runBlocking { tagebuch.frei(heute, Mahlzeit.SNACK, "Apfel", 500, null, null, null) }
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    private fun zeigen(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV) {
        val kontext = RuntimeEnvironment.getApplication()
        val vm = halter.behalten(TagebuchTagViewModel(tagebuch, TageszielSpeicher(kontext), VorlagenRepository(db) { 1L }))
        compose.setContent {
            FoodyTheme(stil = stil, variante = variante) {
                var datum by remember { mutableStateOf(heute) }
                val inhalt = @Composable {
                    TagebuchTagRoute(datum, onDatum = { datum = it; aktuell = it }, onZurueck = { zurueck++ }, onEintragen = { eintragen += it }, vm = vm)
                }
                inhalt()
            }
        }
        compose.warteAufText("Apfel")
    }

    private fun oeffnenUndLoeschen(stil: FoodyStil) {
        zeigen(stil)
        compose.onAllNodes(hasContentDescription("Tagebuch") and isHeading()).onFirst().assertExists()
        compose.onNodeWithText("Apfel").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Apfel löschen").performScrollTo().performClick()
        compose.warteAufText("Eintrag gelöscht")
        compose.onNodeWithText("Apfel").assertDoesNotExist()
    }

    private fun blaetternUndEintragen(stil: FoodyStil) {
        zeigen(stil)
        compose.onNodeWithContentDescription("Vorheriger Tag").performClick()
        compose.waitUntil(5_000) { aktuell == heute.minusDays(1) }
        // Die Stile ordnen die Mahlzeiten verschieden (Bayrisch: Brotzeit oben); gewählt wird die Zeile des Snacks
        compose.onNodeWithContentDescription("Noch nichts eingetragen. ${Mahlzeit.SNACK.anzeigename()} eintragen").performScrollTo().performClick()
        // Für den gezeigten Tag, mit der Mahlzeit der Zeile
        compose.runOnIdle { assertEquals(listOf(EintragenStart(heute.minusDays(1), Mahlzeit.SNACK)), eintragen) }
    }

    private fun plus(stil: FoodyStil) {
        zeigen(stil)
        compose.onAllNodes(hasContentDescription("Eintragen") and !isHeading()).onFirst().performClick()
        compose.runOnIdle { assertEquals(listOf(EintragenStart(heute, null)), eintragen) }
    }

    /** Wie in den Entwürfen: „‹“ im Kopf führt zurück zu Heute (Canvas-Abgleich 2026-11-17). */
    private fun zurueckImKopf(stil: FoodyStil, variante: StilVariante = StilVariante.IMMERSIV) {
        zeigen(stil, variante = variante)
        compose.onNodeWithContentDescription("Zurück").performClick()
        compose.waitForIdle()
        assertEquals(1, zurueck)
    }

    @Test fun sageZurueck() = zurueckImKopf(FoodyStil.SAGE)

    @Test fun animeZurueck() = zurueckImKopf(FoodyStil.ANIME)

    @Test fun edoZurueck() = zurueckImKopf(FoodyStil.EDO)

    @Test fun bayrischZurueck() = zurueckImKopf(FoodyStil.BAYRISCH)

    @Test fun grauenZurueck() = zurueckImKopf(FoodyStil.GRAUEN)

    @Test fun kreuzerZurueck() = zurueckImKopf(FoodyStil.KREUZER)

    @Test fun ruhigZurueck() = zurueckImKopf(FoodyStil.EDO, StilVariante.RUHIG)

    @Test
    fun milchglasOhneZurueck() {
        zeigen(FoodyStil.MILCHGLAS)
        compose.onNodeWithContentDescription("Zurück").assertDoesNotExist()
    }

    @Test fun anime() = oeffnenUndLoeschen(FoodyStil.ANIME)

    @Test fun edo() = oeffnenUndLoeschen(FoodyStil.EDO)

    @Test fun bayrisch() = oeffnenUndLoeschen(FoodyStil.BAYRISCH)

    @Test fun grauen() = oeffnenUndLoeschen(FoodyStil.GRAUEN)

    @Test fun kreuzer() = oeffnenUndLoeschen(FoodyStil.KREUZER)

    @Test fun animeBlaettern() = blaetternUndEintragen(FoodyStil.ANIME)

    @Test fun bayrischBlaettern() = blaetternUndEintragen(FoodyStil.BAYRISCH)

    @Test fun kreuzerBlaettern() = blaetternUndEintragen(FoodyStil.KREUZER)

    /** Grauen in Immersiv: Das Logbuch ist ein Buch; „‹“ blättert weiterhin zum Vortag. */
    @Test fun grauenBlaettern() = blaetternUndEintragen(FoodyStil.GRAUEN)

    /** Grauen in Immersiv: Wischen nach links schlägt das Blatt des nächsten Tages auf. */
    @Test
    fun grauenLogbuchWischen() {
        zeigen(FoodyStil.GRAUEN)
        compose.onNodeWithText("Apfel").performTouchInput { swipe(center, center - Offset(250f, 0f), 300) }
        compose.waitUntil(5_000) { aktuell == heute.plusDays(1) }
        compose.waitForIdle()
        compose.onNodeWithText("Apfel").assertDoesNotExist()
    }

    @Test
    fun logbuchSeiteUndTag() {
        assertEquals(heute, logbuchTag(logbuchSeite(heute)))
        assertEquals(logbuchSeite(heute) + 1, logbuchSeite(heute.plusDays(1)))
    }

    @Test fun edoPlus() = plus(FoodyStil.EDO)

    @Test fun grauenPlus() = plus(FoodyStil.GRAUEN)

    @Test
    fun texte() {
        assertEquals("heute", tagZusatzKurz(heute, heute))
        assertEquals("vor 3 Tagen", tagZusatzKurz(heute.minusDays(3), heute))
        assertEquals(null, tagZusatzKurz(heute.minusDays(9), heute))
        assertEquals("heid", bayrischZusatz(heute, heute))
        assertEquals("vorgestern", bayrischZusatz(heute.minusDays(2), heute))
        assertEquals("HEUTE · LOGBUCH 297", logbuchZusatz(heute, heute))
        assertEquals("LOGBUCH 296", logbuchZusatz(heute.minusDays(1), heute))
        assertEquals("Brotzeit", mahlzeitBayrisch(Mahlzeit.SNACK))
        // Gruppen wie in den Entwürfen (Canvas-Abgleich 2026-11-17)
        assertEquals("Bei Tagesanbruch", tagebuchArt(FoodyStil.GRAUEN).mahlzeit(Mahlzeit.FRUEHSTUECK))
        assertEquals("Nach Einbruch der Nacht", tagebuchArt(FoodyStil.GRAUEN).mahlzeit(Mahlzeit.ABENDESSEN))
        assertEquals("ORBIT 1", tagebuchArt(FoodyStil.KREUZER).mahlzeit(Mahlzeit.FRUEHSTUECK))
        assertEquals("ORBIT 4", tagebuchArt(FoodyStil.KREUZER).mahlzeit(Mahlzeit.SNACK))
        assertEquals("Tagebuch", tagebuchArt(FoodyStil.BAYRISCH, inszeniert = false).titel)
        // Grauen hat zwei inszenierte Gesichter (ADR 0022): auch ohne Inszenierung bleiben die Wörter des Logbuchs
        assertEquals("Logbuch", tagebuchArt(FoodyStil.GRAUEN, inszeniert = false).titel)
        assertEquals("Bei Tagesanbruch", tagebuchArt(FoodyStil.GRAUEN, inszeniert = false).mahlzeit(Mahlzeit.FRUEHSTUECK))
        assertEquals("Tagebuch", tagebuchArt(FoodyStil.KREUZER, inszeniert = false).titel)
        assertEquals("FRÜHSTÜCK", tagebuchArt(FoodyStil.KREUZER, inszeniert = false).mahlzeit(Mahlzeit.FRUEHSTUECK))
        val folge = listOf(Mahlzeit.FRUEHSTUECK, Mahlzeit.MITTAGESSEN, Mahlzeit.SNACK, Mahlzeit.ABENDESSEN).map { TagAbschnitt(it, emptyList()) }
        assertEquals(
            listOf(Mahlzeit.FRUEHSTUECK, Mahlzeit.MITTAGESSEN, Mahlzeit.ABENDESSEN, Mahlzeit.SNACK),
            gruppenFolge(FoodyStil.KREUZER, folge).map { it.mahlzeit },
        )
        assertEquals(folge, gruppenFolge(FoodyStil.GRAUEN, folge))
        assertEquals("Mittag", Mahlzeit.MITTAGESSEN.kurzname())
        val tag = { kcal: Int, ziel: Int?, voll: Int ->
            TagZustand(
                heute, Summe(kcal, 0, 0, 0, true), ziel,
                listOf(Mahlzeit.FRUEHSTUECK, Mahlzeit.MITTAGESSEN, Mahlzeit.SNACK, Mahlzeit.ABENDESSEN).mapIndexed { i, m ->
                    TagAbschnitt(m, if (i < voll) listOf(apfel()) else emptyList())
                },
            )
        }
        assertEquals("Passt scho · no 1.140 frei", bayrischSpruch(tag(860, 2000, 1)))
        assertEquals("Gnua für heid · 100 drüber", bayrischSpruch(tag(2100, 2000, 1)))
        assertEquals(null, bayrischSpruch(tag(860, null, 1)))
        assertEquals("Passt scho · no ≤ 1.140 frei", bayrischSpruch(tag(860, 2000, 1).let { it.copy(summe = it.summe.copy(vollstaendig = false)) }))
        assertEquals("≥ 43 %", kreuzerAnteil(tag(860, 2000, 1).let { it.copy(summe = it.summe.copy(vollstaendig = false)) }))
        assertEquals("43 %", kreuzerAnteil(tag(860, 2000, 1)))
        assertEquals("Die Seite ist leer. Noch.", grauenNotiz(tag(0, 2000, 0), heute))
        assertEquals("Der Tag ist noch nicht vorüber. Etwas wartet auf den Abend.", grauenNotiz(tag(860, 2000, 2), heute))
        assertEquals("Drei Mahlzeiten. Keine davon wurde bereut.", grauenNotiz(tag(2100, 2000, 3), heute))
    }

    private fun apfel() = runBlocking { db.tagebuchDao().alle().first() }
}
