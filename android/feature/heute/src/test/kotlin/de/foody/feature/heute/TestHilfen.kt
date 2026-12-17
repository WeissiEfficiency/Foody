package de.foody.feature.heute

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Density
import androidx.room.Room
import de.foody.core.data.bls.BlsNachschlag
import de.foody.core.data.db.EinkaufsartikelEntity
import de.foody.core.data.db.EinkaufslisteEntity
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.PlanEintragEntity
import de.foody.core.data.db.RezeptEntity
import de.foody.core.data.db.RezeptZutatEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.erkennung.ErkennungEinstellung
import de.foody.core.erkennung.ErkennungStatus
import de.foody.core.erkennung.FotoGedaechtnis
import de.foody.core.erkennung.MahlzeitErkenner
import de.foody.core.erkennung.ModellDateien
import de.foody.core.erkennung.ModellVerwaltung
import de.foody.core.scan.PackungScan
import de.foody.core.scan.ProduktSuche
import de.foody.core.scan.ScanStatus
import de.foody.core.scan.StrichcodeStatus
import de.foody.core.scan.ZutatTreffer
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertTrue

/** Room im Speicher; Abfragen laufen sofort im aufrufenden Thread, damit Flows im Test ohne Warten liefern. */
fun testDatenbank(): FoodyDatenbank =
    Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
        .addCallback(FoodyDatenbank.CALLBACK)
        .allowMainThreadQueries()
        .setQueryExecutor { it.run() }
        .setTransactionExecutor { it.run() }
        .build()

/** Reis (1500 kJ/100 g) und Rezept r1 „Reispfanne“ (400 g Reis, 2 Portionen, 30 Min.). */
suspend fun FoodyDatenbank.bestand() {
    zutatDao().upsert(
        ZutatEntity(
            id = "z-reis", canonicalName = "Reis", nutrientBasis = NutrientBasis.PER_100_G, energyKj = BigDecimal("1500"),
            protein = BigDecimal("7"), carbs = BigDecimal("78"), fat = BigDecimal("1"), createdAt = 1, updatedAt = 1,
        ),
    )
    rezeptDao().upsert(
        RezeptEntity(
            id = "r1", name = "Reispfanne", defaultServings = 2, prepMinutes = 10, cookMinutes = 20, imageUri = null,
            notes = null, tags = "", archivedAt = null, createdAt = 1, updatedAt = 1,
        ),
    )
    rezeptZutatDao().upsert(RezeptZutatEntity("l1", "r1", "z-reis", BigDecimal("400"), MeasureUnit.GRAM, 0, null, false))
}

suspend fun FoodyDatenbank.planen(id: String, datum: LocalDate, slot: String, portionen: Int = 2) =
    planEintragDao().upsert(PlanEintragEntity(id, datum, slot, "r1", portionen, createdAt = 1, updatedAt = 1))

suspend fun FoodyDatenbank.einkauf(vararg namen: String) {
    einkaufslisteDao().upsert(EinkaufslisteEntity(id = "l1", name = "Woche", createdAt = 1, updatedAt = 5))
    namen.forEachIndexed { i, n ->
        einkaufsartikelDao().upsert(
            EinkaufsartikelEntity(id = "a$i", listId = "l1", name = n, amount = BigDecimal("500"), unit = MeasureUnit.GRAM, sortOrder = i),
        )
    }
}

fun ComposeTestRule.warteAufText(text: String) =
    waitUntil(5_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

/**
 * Wie in :core:designsystem: zu viele Zeilen, gekürzte Zeile oder zu wenig Höhe; dazu bei Text ohne Umbruch zu wenig
 * Breite (er läuft sonst unbemerkt rechts über). Nur dort ist die Breite des Absatzes die des Textes; mit Umbruch ist
 * sie die verfügbare Breite. Außerdem ein Umbruch mitten im Wort ohne Silbentrennung (etwa „SCAN / NEN“);
 * mit [Hyphens.Auto] steht dort ein Bindestrich, das ist gewollt. [nur]: nur Texte, für die es `true` liefert.
 */
fun ComposeTestRule.pruefeNichtsAbgeschnitten(nur: (String) -> Boolean = { true }) {
    val abgeschnitten = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .mapNotNull { node ->
            val ergebnisse = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(ergebnisse)
            ergebnisse.firstOrNull()?.takeIf {
                it.multiParagraph.didExceedMaxLines || (0 until it.lineCount).any(it::isLineEllipsized) ||
                    it.multiParagraph.height > it.size.height + 0.5f ||
                    (!it.layoutInput.softWrap && it.multiParagraph.width > it.size.width + 0.5f) ||
                    it.brichtMittenImWort()
            }?.layoutInput?.text?.text
        }
        .filter(nur)
    assertTrue(abgeschnitten.isEmpty(), "abgeschnitten: $abgeschnitten")
}

/** Eine Zeile endet zwischen zwei Buchstaben, ohne dass Silbentrennung einen Bindestrich setzt. */
private fun TextLayoutResult.brichtMittenImWort(): Boolean {
    if (layoutInput.style.hyphens == Hyphens.Auto) return false
    val text = layoutInput.text.text
    return (0 until lineCount - 1).any { zeile ->
        val ende = getLineEnd(zeile)
        ende in 1 until text.length && text[ende - 1].isLetterOrDigit() && text[ende].isLetterOrDigit()
    }
}

/** Haferflocken je 100 g aus Open Food Facts: 1502 kJ (359 kcal), Eiweiß 13,5, KH 58,7, Zucker 1,2, Fett 7. */
fun haferflocken(name: String? = "Haferflocken", basis: NutrientBasis? = NutrientBasis.PER_100_G) = Packungswerte(
    name = name,
    basis = basis,
    werte = mapOf(
        Nutrient.ENERGY_KJ to BigDecimal("1502"), Nutrient.PROTEIN_G to BigDecimal("13.5"), Nutrient.CARBS_G to BigDecimal("58.7"),
        Nutrient.SUGAR_G to BigDecimal("1.2"), Nutrient.FAT_G to BigDecimal("7"),
    ),
    strichcode = "4000000000000",
    quelle = "Open Food Facts",
)

/**
 * Scan ohne Play-Dienste: Der Strichcode ist immer gelesen; trägt ihn [imKatalog], kommt „im Katalog“, sonst [packung]
 * (ohne: unbekannt). [lesen] und [suchen] ersetzen den Leser bzw. die Online-Suche (etwa abgebrochen oder hängend),
 * [tabelle] die Texterkennung der Nährwerttabelle (ohne: Fehler), [play] die Frage nach den Play-Diensten (etwa erst
 * da, dann weg).
 */
fun testScan(
    packung: Packungswerte? = null,
    imKatalog: ZutatTreffer? = null,
    beimLesen: () -> Unit = {},
    lesen: suspend () -> StrichcodeStatus = { StrichcodeStatus.Gelesen("4000000000000") },
    suchen: suspend () -> ProduktSuche.Antwort = { packung?.let { ProduktSuche.Antwort.Gefunden(it) } ?: ProduktSuche.Antwort.Unbekannt },
    tabelle: suspend () -> ScanStatus = { ScanStatus.Fehler },
    play: () -> Boolean = { true },
) = PackungScan(
    leser = {
        beimLesen()
        lesen()
    },
    tabelle = { tabelle() },
    suche = { suchen() },
    katalog = { imKatalog },
    play = { play() },
    online = { true },
)

/** Erkenner für Tests ohne Fotoerkennung (der Knopf fehlt dort ohnehin). */
val keinErkenner = MahlzeitErkenner { ErkennungStatus.KeinModell }

/**
 * Schalter „Foto erkennen“ mit eigenem Modellordner. [modell]: Die beiden Dateien liegen da; ihr Inhalt ist egal, der
 * Knopf fragt nur, ob sie da sind. Ohne Modell fehlt der Knopf (wie auf dem Tablet).
 */
fun testErkennung(modell: Boolean = false): ErkennungEinstellung {
    val kontext = RuntimeEnvironment.getApplication()
    val ordner = File(kontext.filesDir, "modell").apply { deleteRecursively(); mkdirs() }
    if (modell) listOf(ModellDateien.SPRACHE, ModellDateien.BILD).forEach { File(ordner, it).writeText("gguf") }
    return ErkennungEinstellung(kontext, ModellVerwaltung(ModellDateien(ordner), kontext))
}

/** Leeres Gedächtnis eigener Korrekturen; liest und schreibt im aufrufenden Thread (Tests prüfen sofort). */
fun testGedaechtnis(): FotoGedaechtnis =
    FotoGedaechtnis(File(RuntimeEnvironment.getApplication().filesDir, "fotoerkennung").apply { deleteRecursively() }, EmptyCoroutineContext)

/** BLS-Auszug aus [zeilen] (Format von `bls_4_0.tsv`: Code, Name, kJ, Eiweiß, KH, Zucker, Fett, Ballaststoffe, Salz). */
fun testBls(vararg zeilen: String) = BlsNachschlag({ zeilen.asSequence() }, EmptyCoroutineContext)

/** Ein freier Tagebuch-Eintrag, angelegt zur Ortszeit [angelegt] (für Uhrzeiten). */
fun tagebuchEintrag(id: String, name: String, datum: LocalDate, angelegt: LocalDateTime, mahlzeit: String = "MITTAGESSEN") = TagebuchEintragEntity(
    id = id, datum = datum, mahlzeit = mahlzeit, art = TagebuchArt.FREI, name = name, energieKj = BigDecimal("2000"),
    createdAt = angelegt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), updatedAt = 1,
)

/**
 * Wiederholt [aktion], bis [lesen] [erwartet] liefert (echte Zeit, höchstens 5 s). Room meldet Änderungen je Abfrage
 * einzeln: So wartet ein Test, bis etwa die Menge vom letzten Mal (Regel 47) im ViewModel angekommen ist.
 */
suspend fun <T> wiederholenBis(erwartet: T, lesen: () -> T, aktion: () -> Unit) = withContext(Dispatchers.Default) {
    withTimeout(5_000) {
        while (true) {
            aktion()
            delay(20)
            if (lesen() == erwartet) break
        }
    }
}
