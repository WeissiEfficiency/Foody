package de.foody.feature.zutaten

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.FoodyMenue
import de.foody.core.designsystem.komponenten.FoodyMenuePunkt
import de.foody.core.designsystem.komponenten.RunderKnopf
import de.foody.core.designsystem.komponenten.Seitenkopf
import de.foody.core.designsystem.komponenten.VerwerfenFrage
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.stil.stilText
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.core.scan.PackungScanKnopf
import de.foody.domain.ZutatArt
import kotlinx.coroutines.launch

/** Offene Rückfrage des Editors. */
private sealed interface Frage {
    data object Loeschen : Frage

    data class InVerwendung(val rezepte: Int) : Frage

    data class NameVergeben(val id: String, val name: String) : Frage

    data class StrichcodeGehoert(val id: String, val name: String) : Frage

    data class Zusammenfuehren(val nachId: String, val nachName: String) : Frage

    data class WerteAuffaellig(val hinweise: List<String>) : Frage
}

/**
 * Editor einer Zutat: Name, Kategorie, Nährwerte, Umrechnung, Strichcode; „Speichern“ unten fest. Menü:
 * „Zusammenführen mit …“ (Blatt mit Zielwahl, dann Rückfrage) und „Löschen“. [onFertig] schließt den Editor – nach dem
 * Speichern, Löschen, Zusammenführen oder Zurück ohne (oder mit verworfenen) Änderungen.
 */
@Composable
fun ZutatEditorRoute(id: String, onFertig: () -> Unit, vm: ZutatEditorViewModel = hiltViewModel()) {
    LaunchedEffect(id) { vm.laden(id) }
    val z by vm.zustand.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var frage by remember { mutableStateOf<Frage?>(null) }
    var zielwahl by rememberSaveable { mutableStateOf(false) }
    var verwerfen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm) {
        vm.ereignisse.collect { e ->
            when (e) {
                EditorEreignis.Fertig -> onFertig()
                is EditorEreignis.NameVergeben -> frage = Frage.NameVergeben(e.id, e.name)
                is EditorEreignis.InVerwendung -> frage = Frage.InVerwendung(e.rezepte)
                is EditorEreignis.StrichcodeGehoert -> frage = Frage.StrichcodeGehoert(e.id, e.name)
                is EditorEreignis.Meldung -> scope.launch { snackbar.showSnackbar(e.text) }
                is EditorEreignis.WerteAuffaellig -> frage = Frage.WerteAuffaellig(e.hinweise)
            }
        }
    }
    val zurueck = { if (z.geaendert) verwerfen = true else onFertig() }
    BackHandler(enabled = z.geaendert) { verwerfen = true }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = FoodyBreiten.inhalt).fillMaxSize().safeDrawingPadding()) {
            Kopf(
                z.vorher?.name.orEmpty(), z.angaben?.art ?: ZutatArt.ZUTAT, zurueck,
                onZusammenfuehren = { zielwahl = true }, onLoeschen = { frage = Frage.Loeschen },
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(FoodyAbstaende.s4),
                verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s4),
            ) {
                z.entwurf?.let { entwurf ->
                    EditorFelder(
                        entwurf, z.fehler, z.synonyme, z.verwendetIn, onAendern = vm::aendern, onFeldFertig = vm::feldFertig,
                        markiert = z.markiert, scanQuelle = z.scanQuelle,
                        onOnlineAbrufen = if (z.imKatalogSelbst != null && !z.laeuft) vm::onlineAbrufen else null,
                        scanKnopf = { PackungScanKnopf(vm.scanLauf) }, hinweise = z.hinweise,
                        angaben = z.angaben,
                    )
                }
            }
            FoodyKnopf(
                "Speichern", { vm.speichern() },
                Modifier.fillMaxWidth()
                    .padding(start = FoodyAbstaende.s4, end = FoodyAbstaende.s4, top = FoodyAbstaende.s2, bottom = RAND_UNTEN),
                aktiv = z.geladen && !z.laeuft,
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = RAND_UNTEN + 64.dp))
    }

    val name = z.vorher?.name.orEmpty()
    when (val f = frage) {
        Frage.Loeschen -> LoeschenFrage(name, onLoeschen = { frage = null; vm.loeschen() }, onAbbrechen = { frage = null })
        is Frage.InVerwendung -> InVerwendungDialog(
            f.rezepte, onZusammenfuehren = { frage = null; zielwahl = true }, onAbbrechen = { frage = null },
        )
        is Frage.NameVergeben -> NameVergebenDialog(
            f.name, onZusammenfuehren = { frage = Frage.Zusammenfuehren(f.id, f.name) }, onAbbrechen = { frage = null },
        )
        is Frage.StrichcodeGehoert -> StrichcodeGehoertDialog(
            f.name, onZusammenfuehren = { frage = Frage.Zusammenfuehren(f.id, f.name) }, onAbbrechen = { frage = null },
        )
        is Frage.Zusammenfuehren -> ZusammenfuehrenFrage(
            zusammenfuehrenFrage(name, f.nachName, z.rezepte),
            onJa = { frage = null; vm.zusammenfuehren(f.nachId) }, onNein = { frage = null },
        )
        is Frage.WerteAuffaellig -> WerteAuffaelligFrage(
            f.hinweise, onSpeichern = { frage = null; vm.speichern(trotzdem = true) }, onPruefen = { frage = null },
        )
        null -> Unit
    }
    if (zielwahl) {
        ZielwahlBlatt(
            z.ziele, onGewaehlt = { ziel -> zielwahl = false; frage = Frage.Zusammenfuehren(ziel.id, ziel.name) },
            onSchliessen = { zielwahl = false },
        )
    }
    if (verwerfen) VerwerfenFrage(onVerwerfen = { verwerfen = false; onFertig() }, onWeiter = { verwerfen = false })
}

@Composable
private fun Kopf(titel: String, art: ZutatArt, onZurueck: () -> Unit, onZusammenfuehren: () -> Unit, onLoeschen: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Seitenkopf(
        titel,
        Modifier.padding(start = FoodyAbstaende.s3, end = FoodyAbstaende.s4, top = FoodyAbstaende.s2),
        ueberzeile = stilText(art.anzeigename(), sage = "Verzeichnis"),
        onZurueck = onZurueck,
    ) {
        Box {
            RunderKnopf(Icons.Outlined.MoreVert, "Mehr", { menu = true })
            FoodyMenue(menu, onSchliessen = { menu = false }) {
                FoodyMenuePunkt("Zusammenführen mit …", { menu = false; onZusammenfuehren() })
                FoodyMenuePunkt("Löschen", { menu = false; onLoeschen() })
            }
        }
    }
}
