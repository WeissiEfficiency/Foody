package de.foody.feature.einstellungen

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.Darstellung
import de.foody.core.data.db.MahlzeitVorlageEntity
import de.foody.core.data.db.RezeptEntity
import de.foody.core.data.db.SyncProblemMitName
import de.foody.core.data.sanitas.SanitasAntwort
import de.foody.core.data.sanitas.SanitasLage
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.zuckerHinweis
import de.foody.domain.Mahlzeit
import de.foody.domain.Wochenziel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class EinstellungenScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var u: EinstellungenTestUmgebung
    private var server = 0
    private var zutatenGeoeffnet = 0
    private var importGeoeffnet = 0
    private lateinit var zip: File
    private lateinit var sicherung: File
    private lateinit var csv: File

    @Before
    fun setUp() {
        u = EinstellungenTestUmgebung()
        zip = File(u.kontext.cacheDir, "test.zip").also { it.delete() }
        csv = File(u.kontext.cacheDir, "tabelle.csv").also { it.delete() }
        sicherung = File(u.kontext.cacheDir, "sicherung.zip").also { it.writeBytes(sicherungZip()) }
        runBlocking {
            u.db.rezeptDao().upsert(
                RezeptEntity(
                    id = "r1", name = "Reispfanne", defaultServings = 2, prepMinutes = null, cookMinutes = null, imageUri = null,
                    notes = null, tags = "", archivedAt = null, createdAt = 1, updatedAt = 1,
                ),
            )
        }
    }

    @After
    fun tearDown() = u.schliessen()

    /** Dateidialoge durch feste Dateien ersetzt: „erstellen“ schreibt nach [zip], „öffnen“ wählt [sicherung]. */
    private val dateien: @Composable ((Uri) -> Unit, (Uri) -> Unit) -> Dateiwahl = { erstellt, gewaehlt ->
        remember { Dateiwahl(erstellen = { erstellt(Uri.fromFile(zip)) }, oeffnen = { gewaehlt(Uri.fromFile(sicherung)) }) }
    }

    /** Dateien, die der Modell-Dialog „wählt“. */
    private var modellDateien = emptyList<File>()

    private val modellwahl: @Composable ((List<Uri>) -> Unit) -> () -> Unit = { gewaehlt ->
        remember { { gewaehlt(modellDateien.map(Uri::fromFile)) } }
    }

    private fun zeigen(): EinstellungenViewModel {
        val vm = u.vm()
        compose.setContent {
            FoodyTheme {
                val inhalt = @Composable {
                    EinstellungenRoute(
                        onServer = { server++ }, onZutaten = { zutatenGeoeffnet++ }, onZurueck = {}, onRezepteImport = { importGeoeffnet++ },
                        vm = vm, dateiwahl = dateien, modellwahl = modellwahl,
                        tabellenwahl = { erstellt -> { erstellt(Uri.fromFile(csv)) } },
                    )
                }
                inhalt()
            }
        }
        return vm
    }

    private fun knopf(text: String) = compose.onNodeWithText(text).performScrollTo()

    @Test
    fun zutatenZeile() {
        runBlocking {
            for (n in listOf("Reis", "Salz", "Zucker")) {
                u.db.zutatDao().upsert(de.foody.core.data.db.ZutatEntity(id = n, canonicalName = n, createdAt = 1, updatedAt = 1))
            }
        }
        zeigen()
        compose.onNodeWithText("ZUTATEN").assertExists()
        compose.warteAufText("3")
        compose.onNodeWithText("Zutatenkatalog").performScrollTo().performClick()
        assertEquals(1, zutatenGeoeffnet)
    }

    /** Der Markdown-Import der Rezepte steht in den Einstellungen (aus „+ Neu“ der Liste gezogen). */
    @Test
    fun rezepteImportieren() {
        zeigen()
        compose.onNodeWithText("Markdown importieren").performScrollTo().performClick()
        assertEquals(1, importGeoeffnet)
    }

    @Test
    fun onlineSchalter() {
        zeigen()
        compose.warteAufText("Online-Produktsuche")
        compose.onNodeWithText("Open Food Facts; gesendet werden Produktnummer und Suchtext", useUnmergedTree = true).assertExists()
        val schalter = compose.onNodeWithText("Online-Produktsuche").performScrollTo()
        schalter.assertIsOn()
        schalter.performClick()
        compose.waitUntil(5_000) { !u.scan.onlineSuche.value }
        schalter.assertIsOff()
        schalter.performClick()
        compose.waitUntil(5_000) { u.scan.onlineSuche.value }
        schalter.assertIsOn()
    }

    @Test
    fun abschnitteSichtbar() {
        zeigen()
        compose.warteAufText("KONTO")
        for (a in listOf("DARSTELLUNG", "TAGESZIEL", "FOTOERKENNUNG", "SICHERUNG", "DATEN", "HINWEISE")) compose.onNodeWithText(a).performScrollTo()
    }

    @Test
    fun kontoNichtVerbunden() {
        zeigen()
        compose.warteAufText("Nicht verbunden")
        compose.onNodeWithText("Server verbinden").performClick()
        assertEquals(1, server)
    }

    @Test
    fun kontoVerbunden() {
        u.verbinden()
        zeigen()
        compose.warteAufText("Verbunden mit http://10.0.2.2:8081")
    }

    @Test
    fun kontoNichtVerbundenOhneKnoepfe() {
        zeigen()
        compose.warteAufText("Nicht verbunden")
        compose.onNodeWithText(Konto.JETZT).assertDoesNotExist()
        compose.onNodeWithText(Konto.TRENNEN).assertDoesNotExist()
    }

    @Test
    fun kontoVerbundenJetztAbgleichen() {
        u.verbinden()
        zeigen()
        compose.warteAufText("Verbunden mit http://10.0.2.2:8081")
        knopf(Konto.JETZT).performClick()
        compose.waitForIdle()
        assertEquals(listOf("jetzt"), u.konto.aufrufe)
    }

    @Test
    fun kontoTrennenFragtErst() {
        u.verbinden()
        zeigen()
        compose.warteAufText("Verbunden mit http://10.0.2.2:8081")
        knopf(Konto.TRENNEN).performClick()
        compose.onNodeWithText("Sync trennen?").assertExists()
        assertEquals(emptyList<String>(), u.konto.aufrufe)
        compose.onNodeWithText(Verbinden.TRENNEN_BESTAETIGEN).performClick()
        compose.waitUntil(5_000) { u.konto.aufrufe == listOf("trennen") }
        compose.warteAufText("Nicht verbunden")
    }

    @Test
    fun kontoZeigtNichtUebertragene() {
        u.konto.stand.value = VerbindungsZustand(
            verbunden = true, adresse = "http://10.0.2.2:8081", letzterSync = null, letzterFehler = null,
            nichtUebertragen = (1..7).map { SyncProblemMitName("recipe", "r$it", "photo_unsyncable", it.toLong(), "Rezept $it") },
        )
        zeigen()
        compose.warteAufText("7 Einträge nicht vollständig übertragen")
        compose.onNodeWithText("Rezept „Rezept 1“: ohne Foto übertragen (zu groß oder kein JPEG)").assertExists()
        compose.onNodeWithText("… und 2 weitere").assertExists()
    }

    /** V15: System, Hell und Dunkel sind für TalkBack eine Gruppe, aus der genau eins gilt. */
    @Test
    fun modusAlsAuswahlgruppe() {
        zeigen()
        compose.warteAufText("Dunkel")
        val option = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val gruppe = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        for (t in listOf("System", "Hell", "Dunkel")) compose.onNode(hasText(t) and option and gruppe).assertExists()
    }

    @Test
    fun chipsSetzenDarstellung() {
        zeigen()
        compose.warteAufText("Dunkel")
        compose.onNodeWithText("Dunkel").performClick()
        compose.waitUntil(5_000) { runBlocking { u.darstellung.darstellung().first() } == Darstellung.DUNKEL }
    }

    @Test
    fun farbmusterSetztFarbwelt() {
        zeigen()
        compose.warteAufText("Pflaume")
        compose.onNodeWithText("Mango").assertIsSelected()
        compose.onNodeWithText("Pflaume").performScrollTo().performClick()
        compose.waitUntil(5_000) { u.darstellung.farbweltAktuell() == "PFLAUME" }
        compose.onNodeWithText("Pflaume").assertIsSelected()
    }

    /** Die übrigen Stile ruhen (ADR 0024): keine Stilwahl, nur Farbe und Modus von Milchglas. */
    @Test
    fun nurMilchglasOhneStilwahl() {
        zeigen()
        compose.warteAufText("Modus")
        compose.onNodeWithText("Mango").assertExists()
        compose.onNodeWithText("Stil").assertDoesNotExist()
        compose.onNodeWithText("Milchglas").assertDoesNotExist()
        compose.onNodeWithText("Alter Geschmack").assertDoesNotExist()
        compose.onNodeWithText("Sternenkreuzer").assertDoesNotExist()
    }

    @Test
    fun tageszielZeigtGespeichertenWert() {
        u.ziel.setzen(2000)
        zeigen()
        compose.warteAufText("TAGESZIEL")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().any {
                it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText)?.text == "2000"
            }
        }
    }

    @Test
    fun tageszielFehlerAmFeld() {
        zeigen()
        compose.warteAufText("TAGESZIEL")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("99")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.warteAufText("500 bis 10.000 kcal")
        assertNull(runBlocking { u.ziel.tagesziel().first() })
        compose.onNode(hasSetTextAction()).performTextReplacement("2000")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitUntil(5_000) { runBlocking { u.ziel.tagesziel().first() } == 2000 }
    }

    /** Sanitas 0.1.0 kann noch nichts liefern: Satz statt Fehler, das eigene Feld bleibt bedienbar (Regel 61). */
    @Test
    fun sanitasOhneTageszielLaesstDasEigeneBedienbar() {
        u.ziel.setzen(2000)
        zeigen()
        compose.warteAufText("TAGESZIEL")
        compose.onNodeWithText(SanitasTexte.SCHALTER).performScrollTo().assertIsOff().performClick()
        compose.warteAufText(SanitasTexte.VERALTET)
        compose.onNodeWithText(SanitasTexte.SCHALTER).assertIsOn()
        compose.onNode(hasSetTextAction()).assertIsEnabled().performTextReplacement("1900")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitUntil(5_000) { u.ziel.aktuell() == 1900 }
    }

    /** Liefert Sanitas ein Ziel, ist das Feld gesperrt und zeigt es; ausgeschaltet steht das eigene wieder da. */
    @Test
    fun tageszielAusSanitasSperrtDasFeld() {
        u.ziel.setzen(2000)
        u.sanitasAntwort = SanitasAntwort(SanitasLage.GELESEN, listOf(Wochenziel(LocalDate.of(2026, 10, 26), 2150)))
        zeigen()
        compose.warteAufText("TAGESZIEL")
        compose.onNodeWithText(SanitasTexte.SCHALTER).performScrollTo().performClick()
        compose.warteAufText(SanitasTexte.AM_FELD)
        compose.onNode(hasText("2150")).assertIsNotEnabled()
        compose.onNodeWithText(zuckerHinweis(54)).assertExists()
        assertEquals(2000, u.ziel.aktuell())
        compose.onNodeWithText(SanitasTexte.SCHALTER).performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("2000").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction()).assertIsEnabled()
    }

    /** Beim Tippen wird nichts gespeichert, erst mit „Fertig“ (E3: keine Zwischenstände wie „500“ auf dem Weg zu „5000“). */
    @Test
    fun tageszielErstMitFertigGespeichert() {
        zeigen()
        compose.warteAufText("TAGESZIEL")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("500")
        compose.waitForIdle()
        assertNull(runBlocking { u.ziel.tagesziel().first() })
        compose.onNode(hasSetTextAction()).performTextInput("0")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitUntil(5_000) { runBlocking { u.ziel.tagesziel().first() } == 5000 }
    }

    @Test
    fun tageszielFehlerErstNachFertig() {
        // Beim Tippen von „2000“ blinkt nach „2“, „20“, „200“ kein Fehler – erst „Fertig“ zeigt ihn
        zeigen()
        compose.warteAufText("TAGESZIEL")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("2")
        compose.waitForIdle()
        compose.onNodeWithText("500 bis 10.000 kcal").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.warteAufText("500 bis 10.000 kcal")
    }

    /** Unter dem Ziel steht der Zucker-Richtwert (Regel 36), beim Tippen schon zum neuen Ziel; ungültig keiner. */
    @Test
    fun tageszielNenntDenZuckerRichtwert() {
        u.ziel.setzen(2000)
        zeigen()
        compose.warteAufText("TAGESZIEL")
        compose.onNodeWithText(zuckerHinweis(50)).performScrollTo().assertExists()
        compose.onNode(hasSetTextAction()).performTextReplacement("2.500")
        compose.onNodeWithText(zuckerHinweis(63)).assertExists()
        compose.onNode(hasSetTextAction()).performTextReplacement("")
        compose.onNodeWithText(zuckerHinweis(50)).assertExists()
        compose.onNode(hasSetTextAction()).performTextReplacement("99")
        compose.onAllNodes(hasText("Zucker-Richtwert", substring = true)).assertCountEquals(0)
    }

    @Test
    fun erstellenMeldet() {
        zeigen()
        compose.warteAufText("Sicherung erstellen")
        knopf("Sicherung erstellen").performClick()
        compose.warteAufText("Sicherung gespeichert")
    }

    /** Regel 59: Zeitraum und Umfang stehen da, die Datei entsteht, und die Seite sagt, dass sie keine Sicherung ist. */
    @Test
    fun tabelleSpeichern() {
        val tag = java.time.LocalDate.of(2026, 10, 3)
        runBlocking { u.tagebuch.frei(tag, de.foody.domain.Mahlzeit.SNACK, "Apfel", 52, null, null, null) }
        zeigen()
        compose.warteAufText("Von 3.10.2026")
        compose.onNodeWithText("Bis 3.10.2026").assertExists()
        compose.onNodeWithText("1 Eintrag · das ganze Tagebuch").assertExists()
        compose.onNodeWithText("Ersetzt die Sicherung nicht: Foody kann die Tabelle nicht wieder einlesen.").assertExists()
        knopf("Als CSV speichern").performClick()
        compose.warteAufText("Tabelle gespeichert: 1 Eintrag")
        assertTrue(csv.readText().contains(";Apfel;"))
    }

    @Test
    fun tabelleOhneEintraege() {
        zeigen()
        compose.warteAufText("Noch nichts im Tagebuch.")
        knopf("Als CSV speichern").assertIsNotEnabled()
    }

    @Test
    fun wiederherstellenMitRueckfrage() {
        zeigen()
        compose.warteAufText("Wiederherstellen")
        knopf("Wiederherstellen").performClick()
        compose.warteAufText("Alle Daten ersetzen?")
        compose.onNodeWithText("Ersetzen").performClick()
        compose.warteAufText("1 Rezept, 1 Zutat, 0 Fotos wiederhergestellt")
    }

    @Test
    fun loeschenMitRueckfrage() {
        zeigen()
        compose.warteAufText("Alle Daten löschen")
        knopf("Alle Daten löschen").performClick()
        compose.warteAufText(
            "Alle Rezepte, Pläne, Einkaufslisten, Tagebuch, Fotos und die Angaben für die Referenzwerte auf diesem Gerät löschen? " +
                "Der Startkatalog wird neu eingespielt.",
        )
        compose.onNodeWithText("Löschen").performClick()
        compose.warteAufText("Alle Daten gelöscht")
        assertNull(runBlocking { u.db.rezeptDao().nachId("r1") })
    }

    /** V10: Die Lücken-Liste zeigt Begriff, Anzahl und Tag; „Liste leeren“ leert sie. */
    @Test
    fun erfolgloseSuchenZeigenUndLeeren() {
        runBlocking { repeat(2) { u.luecken.merken("Müsli") } }
        zeigen()
        compose.warteAufText("müsli")
        compose.onNodeWithText("2× · 28.10.").assertExists()
        knopf("Liste leeren").performClick()
        compose.warteAufText("Noch keine. Hier steht, wonach du beim Eintragen gesucht und nichts davon gewählt hast.")
    }

    /** Regel 52: Vorlagen stehen mit Mahlzeit und Anzahl da und lassen sich umbenennen und (nach Rückfrage) löschen. */
    @Test
    fun vorlagenUmbenennenUndLoeschen() {
        runBlocking {
            val tag = LocalDate.of(2026, 10, 28)
            TagebuchRepository(u.db) { 1L }.frei(tag, Mahlzeit.FRUEHSTUECK, "Müsli", 400, null, null, null)
            u.vorlagen.ausMahlzeit(tag, Mahlzeit.FRUEHSTUECK, "Mein Frühstück")
            // Eine unbekannte Mahlzeit (neuere App) gilt als Snack, wie in der Anzeige des Tagebuchs
            u.db.mahlzeitVorlageDao().upsert(
                MahlzeitVorlageEntity(id = "v-neu", name = "Von später", mahlzeit = "BRUNCH", positionen = emptyList(), createdAt = 1, updatedAt = 1),
            )
        }
        zeigen()
        compose.warteAufText("Mein Frühstück")
        compose.onNodeWithText("Frühstück · 1 Lebensmittel").assertExists()
        compose.onNodeWithText("Snack · 0 Lebensmittel").assertExists()
        compose.onNodeWithContentDescription("Mein Frühstück umbenennen").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Mein Frühstück")).performTextReplacement("Sonntagsfrühstück")
        compose.onNodeWithText("Speichern").performClick()
        compose.warteAufText("Sonntagsfrühstück")
        compose.onNodeWithContentDescription("Sonntagsfrühstück löschen").performScrollTo().performClick()
        compose.onNodeWithText("Löschen").performClick()
        compose.warteAufText("Vorlage „Sonntagsfrühstück“ gelöscht")
        assertEquals(listOf("v-neu"), runBlocking { u.vorlagen.alle().first() }.map { it.id })
    }

    @Test
    fun gesperrtBeiSync() {
        u.verbinden()
        zeigen()
        compose.warteAufText("Verbunden mit http://10.0.2.2:8081")
        knopf("Wiederherstellen").assertIsNotEnabled()
        knopf("Alle Daten löschen").assertIsNotEnabled()
        // Unter beiden gesperrten Knöpfen
        assertEquals(2, compose.onAllNodesWithText(ERST_TRENNEN).fetchSemanticsNodes().size)
        knopf("Sicherung erstellen").assertIsEnabled()
    }

    @Test
    fun fotoErkennungSchalter() {
        zeigen()
        compose.warteAufText("Foto erkennen")
        compose.onNodeWithText("Läuft nur auf diesem Gerät; das Foto verlässt es nicht.", useUnmergedTree = true).assertExists()
        val schalter = compose.onNodeWithText("Foto erkennen").performScrollTo()
        schalter.assertIsOn()
        schalter.performClick()
        compose.waitUntil(5_000) { !u.erkennung.an.value }
        schalter.assertIsOff()
    }

    @Test
    fun modellInstallierenUndEntfernen() {
        modellDateien = listOf(
            ggufDatei(File(u.kontext.cacheDir, "qwen.gguf"), "qwen3vl"),
            ggufDatei(File(u.kontext.cacheDir, "mmproj.gguf"), "clip"),
        )
        zeigen()
        compose.warteAufText("Kein Modell installiert")
        assertEquals(0, compose.onAllNodesWithText("Modell entfernen").fetchSemanticsNodes().size)
        knopf("Modell installieren").performClick()
        compose.warteAufText("Modell installiert (unbekannte Dateien, ohne Gewähr)")
        compose.warteAufText("Modell installiert · 0 MB")
        knopf("Modell ersetzen").assertExists()
        // Die Meldung „Modell installiert …“ steht 4 s (Testuhr); „Modell entfernt“ käme erst danach. Unter Last läuft die
        // Testuhr langsamer als die 5 s von warteAufText, daher die erste Meldung hier ablaufen lassen.
        compose.mainClock.advanceTimeBy(SNACKBAR_KURZ_MS)

        knopf("Modell entfernen").performClick()
        compose.warteAufText("Modell entfernen?")
        compose.onNodeWithText("Entfernen").performClick()
        compose.warteAufText("Modell entfernt")
        compose.warteAufText("Kein Modell installiert")
    }

    @Test
    fun modellMitFalschenDateien() {
        modellDateien = listOf(
            ggufDatei(File(u.kontext.cacheDir, "a.gguf"), "qwen3vl"),
            ggufDatei(File(u.kontext.cacheDir, "b.gguf"), "qwen3vl"),
        )
        zeigen()
        knopf("Modell installieren").performClick()
        compose.warteAufText("Bitte beide Dateien wählen: Sprachteil und Bildteil (mmproj).")
        compose.onNodeWithText("Kein Modell installiert").assertExists()
    }

    @Test
    fun ueberstehtDrehen() {
        val vm = u.vm()
        val tester = StateRestorationTester(compose)
        tester.setContent { FoodyTheme { EinstellungenRoute({}, {}, {}, vm = vm, dateiwahl = dateien) } }
        compose.warteAufText("TAGESZIEL")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("99")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.warteAufText("500 bis 10.000 kcal")
        tester.emulateSavedInstanceStateRestore()
        compose.warteAufText("500 bis 10.000 kcal")
    }
}

/** Etwas länger als `SnackbarDuration.Short` (4 s). */
private const val SNACKBAR_KURZ_MS = 4_500L
