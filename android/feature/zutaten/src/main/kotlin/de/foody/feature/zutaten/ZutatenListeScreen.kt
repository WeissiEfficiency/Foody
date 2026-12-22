package de.foody.feature.zutaten

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.foody.core.data.zutaten.ZutatFilter
import de.foody.core.data.zutaten.ZutatKurz
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyFab
import de.foody.core.designsystem.komponenten.FoodyMenue
import de.foody.core.designsystem.komponenten.FoodyMenuePunkt
import de.foody.core.designsystem.komponenten.RunderKnopf
import de.foody.core.designsystem.komponenten.Seitenkopf
import de.foody.core.designsystem.komponenten.Suchfeld
import de.foody.core.designsystem.komponenten.WahlZeile
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.zeilenImStil
import de.foody.core.designsystem.stil.stilText
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.core.scan.PackungScanKnopf
import de.foody.core.scan.ScanTexte
import kotlinx.coroutines.launch

/** Abstand zum unteren Rand für Knöpfe und Snackbars. */
internal val RAND_UNTEN = 16.dp

private val FILTER = listOf(
    ZutatFilter.OHNE_NAEHRWERTE to "Ohne Nährwerte", ZutatFilter.EIGENE to "Eigene",
    ZutatFilter.UNBENUTZT to "Unbenutzt", ZutatFilter.MIT_STRICHCODE to "Mit Strichcode",
)

/**
 * Zutatenkatalog: Suche, Filterchips, Zählzeile und Liste; „+“ legt eine Zutat an, das Menü bietet „Namen
 * vereinheitlichen“ mit Vorschau. Meldungen des Editors erscheinen hier als Snackbar.
 */
@Composable
fun ZutatenListeRoute(onZutat: (String) -> Unit, onZurueck: () -> Unit, vm: ZutatenListeViewModel = hiltViewModel()) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    val vorschau by vm.vorschau.collectAsStateWithLifecycle()
    val packung by vm.neuPackung.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var suche by rememberSaveable { mutableStateOf(z.suche) }
    // Nach einem Prozessende stellt das Feld den Text wieder her, das ViewModel beginnt leer
    LaunchedEffect(Unit) { if (suche != z.suche) vm.suchen(suche) }
    var neu by rememberSaveable { mutableStateOf(false) }
    var gibtEsSchon by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(vm) {
        vm.ereignisse.collect { e ->
            when (e) {
                is ListeEreignis.Oeffnen -> {
                    neu = false
                    onZutat(e.id)
                }
                is ListeEreignis.GibtEsSchon -> gibtEsSchon = e.id to e.name
                is ListeEreignis.Meldung -> scope.launch { snackbar.showSnackbar(e.text) }
            }
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = FoodyBreiten.inhalt).fillMaxSize().safeDrawingPadding()) {
            Kopf(onZurueck, onVereinheitlichen = vm::vorschauLaden)
            Suchfeld(
                suche, { suche = it; vm.suchen(it) }, "Zutaten suchen",
                Modifier.fillMaxWidth().padding(horizontal = FoodyAbstaende.s4, vertical = FoodyAbstaende.s2),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = FoodyAbstaende.s4), horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
                items(FILTER) { (f, text) -> FoodyChip(text, f in z.filter, { vm.filterUmschalten(f) }) }
            }
            if (z.geladen) {
                Text(
                    zaehlzeile(z.treffer), Modifier.padding(horizontal = FoodyAbstaende.s4, vertical = FoodyAbstaende.s2),
                    style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.nebentext,
                )
            }
            if (z.geladen && z.treffer.isEmpty()) {
                Text(
                    "Keine Zutat gefunden", Modifier.padding(FoodyAbstaende.s4),
                    style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.nebentext,
                )
            }
            LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = RAND_UNTEN + 72.dp)) {
                items(z.treffer, key = { it.id }) { zutat ->
                    ZutatZeile(zutat) { onZutat(zutat.id) }
                    HorizontalDivider(Modifier.padding(horizontal = FoodyAbstaende.s4), color = FoodyTheme.farben.nebentext.copy(alpha = 0.2f))
                }
            }
        }
        FoodyFab(
            "Zutat", Icons.Outlined.Add, { gibtEsSchon = null; neu = true },
            Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(end = FoodyAbstaende.s4, bottom = RAND_UNTEN)
                .semantics { contentDescription = "Neue Zutat" },
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = RAND_UNTEN + 72.dp))
    }

    if (neu) {
        NeueZutatDialog(
            gibtEsSchon = gibtEsSchon?.second,
            onAnlegen = vm::anlegen,
            onOeffnen = { gibtEsSchon?.first?.let(vm::vorhandeneOeffnen) },
            onAbbrechen = { neu = false; gibtEsSchon = null; vm.neuVerwerfen() },
            knopf = { PackungScanKnopf(vm.scanLauf) },
            packungHinweis = packung?.let { ScanTexte.werdenUebernommen(it.quelle) },
            namensVorschlag = packung?.let(::nameAusPackung),
        )
    }
    vorschau?.let { VereinheitlichenDialog(it, onAnwenden = vm::anwenden, onAbbrechen = vm::vorschauSchliessen) }
}

/** Kopf wie im Entwurf: runder Zurück-Knopf, „Einstellungen“ über dem Titel, rechts das Menü. */
@Composable
private fun Kopf(onZurueck: () -> Unit, onVereinheitlichen: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Seitenkopf(
        stilText("Zutatenkatalog", sage = "Verzeichnis", bayrisch = "Zuadatn", grauen = "Verzeichnis der Substanzen", kreuzer = "Ressourcen-Datenbank"),
        Modifier.padding(start = FoodyAbstaende.s3, end = FoodyAbstaende.s4, top = FoodyAbstaende.s2),
        ueberzeile = stilText("Einstellungen", sage = "Das Lager"),
        onZurueck = onZurueck,
        beschreibung = "Zutatenkatalog",
    ) {
        Box {
            RunderKnopf(Icons.Outlined.MoreVert, "Mehr", { menu = true })
            FoodyMenue(menu, onSchliessen = { menu = false }) {
                FoodyMenuePunkt("Namen vereinheitlichen", { menu = false; onVereinheitlichen() })
            }
        }
    }
}

@Composable
private fun ZutatZeile(z: ZutatKurz, onKlick: () -> Unit) {
    if (zeilenImStil()) {
        WahlZeile(
            z.name, gewaehlt = false, onKlick, Modifier.padding(horizontal = FoodyAbstaende.s4),
            info = listOfNotNull(z.kategorie, verwendungText(z.rezepte)).joinToString(" · "), wert = kcalText(z.kcal), knopf = true,
        )
        return
    }
    Column(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onKlick)
            .padding(horizontal = FoodyAbstaende.s4, vertical = 10.dp),
    ) {
        z.kategorie?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = FoodyTheme.farben.nebentext) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(z.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
            Text(kcalText(z.kcal), style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.text)
        }
        Nebenzeile(katalogZeile(z))
    }
}

/** Weniger Platz lohnt für eine gekürzte Marke nicht: Es bliebe nur „Fe…“. */
private val MARKE_MIN = 72.dp

private enum class Teil { ART, MARKE, HERKUNFT, VERWENDUNG }

/**
 * [zeile] in einer Zeile. Wird es eng, kürzt erst die Marke und entfällt, wenn weniger als [MARKE_MIN] bliebe; dann kürzt
 * die Herkunft. Art und Verwendung stehen immer ganz da. Vorgelesen wird immer der ganze Text.
 */
@Composable
private fun Nebenzeile(zeile: KatalogZeile) {
    @Composable
    fun teil(teil: Teil, text: String) = Text(
        text, Modifier.layoutId(teil), style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.nebentext, maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Layout(
        content = {
            teil(Teil.ART, zeile.art)
            zeile.marke?.let { teil(Teil.MARKE, TRENNER + it) }
            zeile.herkunft?.let { teil(Teil.HERKUNFT, TRENNER + it) }
            teil(Teil.VERWENDUNG, TRENNER + zeile.verwendung)
        },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { text = AnnotatedString(zeile.text) },
    ) { teile, grenzen ->
        var frei = grenzen.maxWidth
        fun messen(teil: Teil, passt: (Measurable) -> Boolean = { true }): Placeable? =
            teile.firstOrNull { it.layoutId == teil }?.takeIf(passt)?.measure(Constraints(maxWidth = frei))?.also { frei -= it.width }
        // Zuerst, was ganz dastehen muss; die Marke bekommt den Rest
        val art = messen(Teil.ART)
        val verwendung = messen(Teil.VERWENDUNG)
        val herkunft = messen(Teil.HERKUNFT)
        val marke = messen(Teil.MARKE) { frei >= MARKE_MIN.roundToPx() || it.maxIntrinsicWidth(Constraints.Infinity) <= frei }
        val reihe = listOfNotNull(art, marke, herkunft, verwendung)
        layout(grenzen.maxWidth, reihe.maxOf { it.height }) {
            var x = 0
            for (p in reihe) {
                p.placeRelative(x, 0)
                x += p.width
            }
        }
    }
}
