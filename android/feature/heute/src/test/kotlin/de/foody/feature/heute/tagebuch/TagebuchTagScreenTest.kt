package de.foody.feature.heute.tagebuch

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.feature.heute.bestand
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import de.foody.feature.heute.tagebuchEintrag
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
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h891dp")
class TagebuchTagScreenTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val heute = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private lateinit var tagebuch: TagebuchRepository
    private var aktuell = heute

    /** Was „Eintragen“ geöffnet hätte (in der App: die Seite Eintragen). */
    private val eintragen = mutableListOf<EintragenStart>()

    /** Die Montage, mit denen der Wochenüberblick geöffnet wurde. */
    private val wochen = mutableListOf<LocalDate>()

    @Before
    fun setUp() {
        db = testDatenbank()
        tagebuch = TagebuchRepository(db) { 1L }
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    private fun zeigen(stil: FoodyStil = FoodyStil.MILCHGLAS) {
        val kontext = RuntimeEnvironment.getApplication()
        val vm = halter.behalten(TagebuchTagViewModel(tagebuch, TageszielSpeicher(kontext), VorlagenRepository(db) { 1L }, Clock.fixed(heute.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())))
        compose.setContent {
            FoodyTheme(stil = stil) {
                var datum by remember { mutableStateOf(heute) }
                val inhalt = @androidx.compose.runtime.Composable {
                    TagebuchTagRoute(datum, onDatum = { datum = it; aktuell = it }, onEintragen = { eintragen += it }, onWochenueberblick = { wochen += it }, vm = vm)
                }
                inhalt()
            }
        }
    }

    /** Je Eintrag die Uhrzeit des Eintragens; nachgetragen (am Folgetag angelegt) ohne Uhrzeit. */
    private fun uhrzeiten(stil: FoodyStil) {
        runBlocking {
            db.tagebuchDao().upsert(tagebuchEintrag("e1", "Linsensuppe", heute, angelegt = LocalDateTime.of(heute, LocalTime.of(12, 40))))
            db.tagebuchDao().upsert(tagebuchEintrag("e2", "Apfel", heute, angelegt = LocalDateTime.of(heute.plusDays(1), LocalTime.of(9, 15)), mahlzeit = "SNACK"))
        }
        zeigen(stil)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("12:40", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodes(hasText("9:15", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun uhrzeitMilchglas() = uhrzeiten(FoodyStil.MILCHGLAS)

    /** Der Knopf unter der Tagesleiste öffnet den Wochenüberblick mit dem Montag der gezeigten Woche (Regel 55). */
    @Test
    fun wochenueberblickMitDerWocheDesTags() {
        zeigen()
        compose.onNodeWithText("Wochenüberblick").performClick()
        assertEquals(listOf(LocalDate.of(2026, 10, 19)), wochen)
    }

    /** Regel 51: Eine leere Mahlzeit übernimmt mit einem Tipp die Einträge vom letzten Mal; „Rückgängig“ nimmt sie zurück. */
    @Test
    fun wieGesternMitEinemTippUndRueckgaengig() {
        runBlocking {
            tagebuch.frei(heute.minusDays(1), Mahlzeit.FRUEHSTUECK, "Müsli", 400, null, null, null)
            tagebuch.frei(heute.minusDays(1), Mahlzeit.FRUEHSTUECK, "Kaffee", 5, null, null, null)
            tagebuch.frei(heute.minusDays(3), Mahlzeit.SNACK, "Apfel", 52, null, null, null)
        }
        zeigen()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Frühstück wie gestern übernehmen").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Snack wie am Mittwoch, 21. Oktober übernehmen").assertExists()
        compose.onNodeWithText("Wie am Mi 21.10.").assertExists()

        compose.onNodeWithContentDescription("Frühstück wie gestern übernehmen").performScrollTo().performClick()
        compose.warteAufText("2 Einträge übernommen")
        compose.onNodeWithText("Müsli").assertExists()
        compose.onNodeWithText("Kaffee").assertExists()
        assertTrue(compose.onAllNodesWithContentDescription("Frühstück wie gestern übernehmen").fetchSemanticsNodes().isEmpty())

        compose.onNodeWithText("Rückgängig").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Müsli").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithContentDescription("Frühstück wie gestern übernehmen").assertExists()
        assertEquals(emptyList(), runBlocking { db.tagebuchDao().amTagEinmal(heute) })
    }

    /** Regel 52: Eine Mahlzeit als Vorlage speichern und an einem anderen Tag mit einem Tipp eintragen, mit „Rückgängig“. */
    // Ohne Breitenangabe wie bei eintragAendernSkaliert (Textfeld im Dialog)
    @Test
    @Config(qualifiers = "h891dp")
    fun vorlageSpeichernUndEintragen() {
        runBlocking {
            tagebuch.frei(heute, Mahlzeit.FRUEHSTUECK, "Müsli", 400, null, null, null)
            tagebuch.frei(heute, Mahlzeit.FRUEHSTUECK, "Kaffee", 5, null, null, null)
        }
        zeigen()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Weitere Aktionen für Frühstück").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Weitere Aktionen für Frühstück").performScrollTo().performClick()
        compose.onNodeWithText("Als Vorlage speichern").performClick()
        compose.onNode(hasSetTextAction() and hasText("Frühstück")).performTextReplacement("Mein Frühstück")
        compose.onNodeWithText("Speichern").performClick()
        compose.warteAufText("Vorlage „Mein Frühstück“ gespeichert")

        compose.onNodeWithContentDescription("Vorheriger Tag").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("Vorlage Mein Frühstück als Frühstück eintragen").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Vorlage Mein Frühstück als Frühstück eintragen").performScrollTo().performClick()
        compose.warteAufText("„Mein Frühstück“ eingetragen")
        assertEquals(setOf("Müsli", "Kaffee"), runBlocking { db.tagebuchDao().amTagEinmal(heute.minusDays(1)) }.map { it.name }.toSet())

        compose.onNodeWithText("Rückgängig").performClick()
        compose.waitUntil(5_000) { runBlocking { db.tagebuchDao().amTagEinmal(heute.minusDays(1)) }.isEmpty() }
    }

    @Test
    fun blaetternVorUndZurueck() {
        zeigen()
        compose.warteAufText("SAMSTAG, 24. OKTOBER 2026")
        compose.onNodeWithContentDescription("Vorheriger Tag").performClick()
        compose.warteAufText("FREITAG, 23. OKTOBER 2026")
        compose.onNodeWithContentDescription("Nächster Tag").performClick()
        compose.onNodeWithContentDescription("Nächster Tag").performClick()
        compose.warteAufText("SONNTAG, 25. OKTOBER 2026")
        assertEquals(heute.plusDays(1), aktuell)
    }

    @Test
    fun bilanzUndBalken() {
        RuntimeEnvironment.getApplication().getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE)
            .edit().putInt(Einstellungsschluessel.TAGESZIEL, 2000).commit()
        runBlocking { tagebuch.frei(heute, Mahlzeit.SNACK, "Apfel", 500, null, null, null) }
        zeigen()
        compose.warteAufText("von 2.000 kcal")
        compose.onNodeWithText("Apfel").assertExists()
    }

    /** Beim Blättern gilt das Ziel des gezeigten Tages (Regel 61): gestern noch das eigene, ab heute das aus Sanitas. */
    @Test
    fun zielDesGezeigtenTages() {
        RuntimeEnvironment.getApplication().getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE).edit()
            .putInt(Einstellungsschluessel.TAGESZIEL, 2000).putBoolean(Einstellungsschluessel.TAGESZIEL_AUS_SANITAS, true)
            .putString(Einstellungsschluessel.SANITAS_ZIELE, "$heute=2150").commit()
        zeigen()
        compose.warteAufText("von 2.150 kcal")
        compose.onNodeWithContentDescription("Vorheriger Tag").performClick()
        compose.warteAufText("von 2.000 kcal")
    }

    // Ohne Breitenangabe: Unter Robolectric läuft ein Textfeld in einem Dialog mit `w…dp`-Qualifier endlos (Testumgebung,
    // nicht die App – Prüfung auf dem Emulator in der Sichtprüfung)
    @Test
    @Config(qualifiers = "h891dp")
    fun eintragAendernSkaliert() {
        runBlocking { db.bestand(); tagebuch.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE) }
        zeigen()
        compose.warteAufText("717 kcal")
        compose.onNodeWithContentDescription("Reispfanne ändern").performScrollTo().performClick()
        compose.warteAufText("Portionen")
        // V15: Aus den Mahlzeiten gilt genau eine
        compose.onNode(hasText("Abendessen") and hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        compose.onNode(hasSetTextAction() and hasText("1")).performTextReplacement("2")
        compose.onNodeWithText("Speichern").performClick()
        compose.warteAufText("1.434 kcal")
    }

    // Ohne Breitenangabe wie bei eintragAendernSkaliert (Textfeld im Dialog)
    @Test
    @Config(qualifiers = "h891dp")
    fun freiAendernMitZucker() {
        val id = runBlocking { tagebuch.frei(heute, Mahlzeit.SNACK, "Kakao", 180, null, null, null) }
        zeigen()
        compose.onNodeWithContentDescription("Kakao ändern").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Zucker (g)")).performTextReplacement("9,5")
        compose.onNodeWithText("Speichern").performClick()
        compose.waitUntil { runBlocking { db.tagebuchDao().nachId(id)?.zucker } != null }
        assertEquals(0, BigDecimal("9.5").compareTo(runBlocking { db.tagebuchDao().nachId(id)?.zucker }))
    }

    /** Regel 39: Frei mit Menge zeigt sie in der Zeile; eine neue Menge im Dialog rechnet die Werte um. */
    @Test
    @Config(qualifiers = "h891dp")
    fun freiMitMengeAendern() {
        val id = runBlocking { tagebuch.frei(heute, Mahlzeit.SNACK, "Shake", 178, BigDecimal("44"), null, null, mengeG = BigDecimal("50")) }
        zeigen()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("50 g", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Shake ändern").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Menge (g)")).performTextReplacement("100")
        compose.onNode(hasSetTextAction() and hasText("356")).assertExists()
        compose.onNode(hasSetTextAction() and hasText("88")).assertExists()
        compose.onNodeWithText("Speichern").performClick()
        compose.waitUntil { runBlocking { db.tagebuchDao().nachId(id)?.menge }?.compareTo(BigDecimal("100")) == 0 }
        val e = assertNotNull(runBlocking { db.tagebuchDao().nachId(id) })
        assertEquals(0, BigDecimal("88").compareTo(e.eiweiss))
    }

    /** Regel 43: Herkunft in der Zeile; neue Menge rechnet die übrigen Werte mit um, getippte Werte gelten allein. */
    @Test
    @Config(qualifiers = "h891dp")
    fun packungAendernBehaeltUebrigeWerteBisZumTippen() {
        val p = Packungswerte(
            name = null, basis = NutrientBasis.PER_100_G, strichcode = "4000000000001", quelle = "Open Food Facts",
            werte = mapOf(Nutrient.ENERGY_KJ to BigDecimal("1673.6"), Nutrient.FIBER_G to BigDecimal("6")),
        )
        val id = assertNotNull(runBlocking { tagebuch.ausPackung(heute, Mahlzeit.SNACK, "Müsli", BigDecimal("50"), MeasureUnit.GRAM, p) })
        zeigen()
        compose.warteAufText("Open Food Facts · 50 g")
        compose.onNodeWithContentDescription("Müsli ändern").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Menge (g)")).performTextReplacement("100")
        compose.onNodeWithText("Speichern").performClick()
        compose.waitUntil { runBlocking { db.tagebuchDao().nachId(id)?.menge }?.compareTo(BigDecimal("100")) == 0 }
        val umgerechnet = assertNotNull(runBlocking { db.tagebuchDao().nachId(id) })
        assertEquals(0, BigDecimal("6").compareTo(umgerechnet.ballaststoffe))
        assertEquals(NaehrwertHerkunft.OPEN_FOOD_FACTS, umgerechnet.herkunft)

        compose.warteAufText("Open Food Facts · 100 g")
        compose.onNodeWithContentDescription("Müsli ändern").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("400")).performTextReplacement("350")
        compose.onNodeWithText("Speichern").performClick()
        compose.waitUntil { runBlocking { db.tagebuchDao().nachId(id)?.herkunft } == NaehrwertHerkunft.EIGENE_ANGABE }
        assertNull(runBlocking { db.tagebuchDao().nachId(id) }?.ballaststoffe)
    }

    /** Der Snack steht weit unten: Bis ans Ende gewischt liegt sein Papierkorb nicht unter „+ Eintragen“. */
    @Test
    fun loeschenMitRueckgaengig() {
        runBlocking { tagebuch.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null) }
        zeigen()
        compose.warteAufText("Apfel")
        repeat(3) { compose.onNode(hasScrollAction()).performTouchInput { swipeUp() } }
        compose.onNodeWithContentDescription("Apfel löschen").performClick()
        compose.warteAufText("Eintrag gelöscht")
        compose.waitUntil(5_000) { runBlocking { db.tagebuchDao().alle().isEmpty() } }
        compose.onNodeWithText("Rückgängig").performClick()
        compose.warteAufText("Apfel")
        assertEquals(1, runBlocking { db.tagebuchDao().alle().size })
    }

    @Test
    fun geloeschtesRezeptEintragBleibtSichtbar() {
        runBlocking {
            db.bestand()
            tagebuch.ausRezept(heute, Mahlzeit.ABENDESSEN, "r1", BigDecimal.ONE)
            db.rezeptDao().loeschen("r1")
        }
        zeigen()
        compose.warteAufText("Reispfanne")
        compose.warteAufText("717 kcal")
    }

    // Ohne Breitenangabe wie bei eintragAendernSkaliert (Textfeld im Dialog)
    @Test
    @Config(qualifiers = "h891dp")
    fun aendernUeberstehtNeuaufbau() {
        runBlocking { tagebuch.frei(heute, Mahlzeit.SNACK, "Apfel", 52, null, null, null) }
        val vm = halter.behalten(TagebuchTagViewModel(tagebuch, TageszielSpeicher(RuntimeEnvironment.getApplication()), VorlagenRepository(db) { 1L }))
        val wiederherstellen = StateRestorationTester(compose)
        wiederherstellen.setContent { FoodyTheme { TagebuchTagRoute(heute, {}, onEintragen = {}, vm = vm) } }
        compose.warteAufText("Apfel")
        compose.onNodeWithContentDescription("Apfel ändern").performScrollTo().performClick()
        compose.warteAufText("Speichern")
        wiederherstellen.emulateSavedInstanceStateRestore()
        compose.warteAufText("Speichern")
    }
}
