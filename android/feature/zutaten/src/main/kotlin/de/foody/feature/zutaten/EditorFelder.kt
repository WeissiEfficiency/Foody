package de.foody.feature.zutaten

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import de.foody.core.data.zutaten.ZutatAngaben
import de.foody.core.data.zutaten.ZutatEntwurf
import de.foody.core.data.zutaten.ZutatFeld
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.GlasFlaeche
import de.foody.core.designsystem.komponenten.Augenbraue
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.VorausgefuelltHinweis
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.GlasStufe
import de.foody.core.scan.ScanTexte
import de.foody.domain.IngredientCatalog
import de.foody.domain.NutrientBasis

/** Ein Abschnitt des Editors: Glasfläche, optional mit Augenbraue. */
@Composable
private fun Bereich(titel: String?, inhalt: @Composable ColumnScope.() -> Unit) {
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth(), form = FoodyTheme.formen.gross) {
        Column(Modifier.fillMaxWidth().padding(FoodyAbstaende.s4), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
            titel?.let { Augenbraue(it) }
            inhalt()
        }
    }
}

@Composable
private fun Klein(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.nebentext)

/**
 * Eingabefeld; [fehler] als Hinweis darunter. „Fertig“ auf der Tastatur oder Verlassen des Feldes meldet [onFertig] –
 * erst dann zeigt der Editor einen Fehler. [vorausgefuellt]: Herkunft eines Werts aus einem Scan.
 */
@Composable
private fun Feld(
    beschriftung: String,
    wert: String,
    fehler: String?,
    onWert: (String) -> Unit,
    onFertig: () -> Unit,
    tastatur: KeyboardType = KeyboardType.Decimal,
    vorausgefuellt: String? = null,
) {
    var hatteFokus by remember { mutableStateOf(false) }
    FoodyTextfeld(
        beschriftung, wert,
        Modifier.fillMaxWidth().onFocusChanged {
            if (it.isFocused) hatteFokus = true else if (hatteFokus) onFertig()
        },
        tastatur = tastatur,
        fehler = fehler,
        onFertig = onFertig,
        satzanfangGross = tastatur == KeyboardType.Text,
        vorausgefuellt = vorausgefuellt,
        onWert = onWert,
    )
}

/**
 * Alle Abschnitte des Editors; jede Eingabe geht als neuer Entwurf an [onAendern]. Im Abschnitt „Nährwerte“ oben
 * [scanKnopf]; nach einem Scan die [markiert]en Felder und, solange es welche gibt, „Werte aus [scanQuelle] – bitte
 * prüfen“ (die Quelle steht auch im Feld „Quelle“); [onOnlineAbrufen] zeigt den Knopf „Online abrufen“; unter den
 * Nährwerten die [hinweise] der Werteprüfung (Regel 40) und über dem Feld „Quelle“ Art und Herkunft ([angaben], wie sie
 * gespeichert werden; Regel 42).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorFelder(
    e: ZutatEntwurf,
    fehler: Map<ZutatFeld, String>,
    synonyme: List<String>,
    verwendetIn: List<String>,
    onAendern: (ZutatEntwurf) -> Unit,
    onFeldFertig: (ZutatFeld) -> Unit,
    markiert: Set<ZutatFeld> = emptySet(),
    scanQuelle: String? = null,
    onOnlineAbrufen: (() -> Unit)? = null,
    scanKnopf: @Composable () -> Unit = {},
    hinweise: List<String> = emptyList(),
    angaben: ZutatAngaben? = null,
) {
    @Composable
    fun zahl(beschriftung: String, feld: ZutatFeld, wert: String, neu: (String) -> ZutatEntwurf, tastatur: KeyboardType = KeyboardType.Decimal) =
        Feld(
            beschriftung, wert, fehler[feld], { onAendern(neu(it)) }, { onFeldFertig(feld) }, tastatur,
            vorausgefuellt = scanQuelle?.takeIf { feld in markiert }?.let(ScanTexte::vorausgefuellt),
        )

    Bereich(null) {
        Feld("Name", e.name, fehler[ZutatFeld.NAME], { onAendern(e.copy(name = it)) }, { onFeldFertig(ZutatFeld.NAME) }, KeyboardType.Text)
        if (synonyme.isNotEmpty()) Klein("Auch: " + synonyme.joinToString(", "))
    }
    Bereich("Kategorie") {
        val frei = e.kategorie?.takeIf { it !in IngredientCatalog.categories }
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
        ) {
            (IngredientCatalog.categories + listOfNotNull(frei)).forEach { k ->
                FoodyChip(k, e.kategorie == k, { onAendern(e.copy(kategorie = k)) }, rolle = Role.RadioButton)
            }
            FoodyChip("Keine", e.kategorie == null, { onAendern(e.copy(kategorie = null)) }, rolle = Role.RadioButton)
        }
    }
    Bereich("Nährwerte") {
        scanKnopf()
        onOnlineAbrufen?.let { FoodyKnopf("Online abrufen", it, art = KnopfArt.TEXT) }
        // Ein Feld mit Fehler zeigt den Fehler statt des Symbols
        scanQuelle?.takeIf { (markiert - fehler.keys).isNotEmpty() }?.let { VorausgefuelltHinweis(ScanTexte.bittePruefen(it)) }
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            FoodyChip(
                "je 100 g", e.basis != NutrientBasis.PER_100_ML, { onAendern(e.copy(basis = NutrientBasis.PER_100_G)) }, rolle = Role.RadioButton,
            )
            FoodyChip(
                "je 100 ml", e.basis == NutrientBasis.PER_100_ML, { onAendern(e.copy(basis = NutrientBasis.PER_100_ML)) }, rolle = Role.RadioButton,
            )
        }
        zahl("kcal", ZutatFeld.KCAL, e.kcal, { e.copy(kcal = it) })
        zahl("Eiweiß", ZutatFeld.EIWEISS, e.eiweiss, { e.copy(eiweiss = it) })
        zahl("Kohlenhydrate", ZutatFeld.KOHLENHYDRATE, e.kohlenhydrate, { e.copy(kohlenhydrate = it) })
        zahl("davon Zucker", ZutatFeld.ZUCKER, e.zucker, { e.copy(zucker = it) })
        zahl("Fett", ZutatFeld.FETT, e.fett, { e.copy(fett = it) })
        zahl("Ballaststoffe", ZutatFeld.BALLASTSTOFFE, e.ballaststoffe, { e.copy(ballaststoffe = it) })
        zahl("Salz", ZutatFeld.SALZ, e.salz, { e.copy(salz = it) })
        // Werte, die nicht zusammenpassen (Regel 40); „Speichern“ fragt dann nach
        hinweise.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        angaben?.let { a ->
            Column(verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s1)) {
                Text(artText(a), style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
                Text(herkunftText(a), style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
            }
        }
        Feld("Quelle", e.quelle, null, { onAendern(e.copy(quelle = it)) }, {}, KeyboardType.Text)
    }
    Bereich("Umrechnung") {
        zahl("Dichte (g/ml)", ZutatFeld.DICHTE, e.dichte, { e.copy(dichte = it) })
        zahl("Stückgewicht (g)", ZutatFeld.STUECKGEWICHT, e.stueckgewicht, { e.copy(stueckgewicht = it) })
    }
    Bereich("Strichcode") {
        zahl("Strichcode", ZutatFeld.STRICHCODE, e.strichcode, { e.copy(strichcode = it) }, KeyboardType.Number)
    }
    Klein(verwendetInText(verwendetIn))
}
