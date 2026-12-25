package de.foody.feature.einstellungen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.Seitenkopf
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.stilText
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyBreiten

/** Dateidialoge der Seite: Sicherung anlegen und Datei zum Wiederherstellen wählen (in Tests ersetzbar). */
class Dateiwahl(val erstellen: () -> Unit, val oeffnen: () -> Unit)

/** Die Dateidialoge des Systems (SAF): ZIP anlegen mit [dateiname], ZIP oder JSON öffnen; Abbrechen tut nichts. */
@Composable
fun rememberDateiwahl(dateiname: String, onErstellt: (Uri) -> Unit, onGewaehlt: (Uri) -> Unit): Dateiwahl {
    val anlegen = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(onErstellt) }
    val oeffnen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(onGewaehlt) }
    return remember(anlegen, oeffnen, dateiname) {
        Dateiwahl(
            erstellen = { anlegen.launch(dateiname) },
            oeffnen = { oeffnen.launch(arrayOf("application/zip", "application/json", "application/octet-stream")) },
        )
    }
}

/** Dateidialog für die beiden Modelldateien der Fotoerkennung (SAF, mehrere Dateien); Abbrechen tut nichts. */
@Composable
fun rememberModellwahl(onGewaehlt: (List<Uri>) -> Unit): () -> Unit {
    val oeffnen = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) onGewaehlt(it) }
    // GGUF hat keinen eigenen MIME-Typ; Cloud-Anbieter melden die Dateien unterschiedlich
    return remember(oeffnen) { { oeffnen.launch(arrayOf("*/*")) } }
}

/**
 * Einstellungen: Konto (→ „Server verbinden“), Darstellung mit Stil und Farbwelt, Tagesziel, Zutatenkatalog und Online-Produktsuche,
 * Fotoerkennung, Health Connect, Rezepte importieren ([onRezepteImport]), Sicherung, Tagebuch als CSV-Tabelle, alle Daten löschen, Hinweise. In den Stilen Q–V steht das Konto (der Abgleich) wie in den
 * Entwürfen erst nach der Fotoerkennung.
 * Wiederherstellen, Löschen und „Modell entfernen“ fragen nach; bei verbundenem Sync sind die ersten beiden gesperrt.
 * [gesundheitErlaubnis] fragt die Erlaubnis von Health Connect an, [gesundheitRechte] öffnet dessen Rechteverwaltung (`false`: ließ sich nicht öffnen; in
 * Tests ersetzbar); kommt die Seite nach vorn, werden die Erlaubnis neu geprüft und das Tagesziel aus Sanitas neu
 * gelesen.
 */
@Composable
fun EinstellungenRoute(
    onServer: () -> Unit,
    onZutaten: () -> Unit,
    onZurueck: () -> Unit,
    onRezepteImport: () -> Unit = {},
    vm: EinstellungenViewModel = hiltViewModel(),
    dateiwahl: @Composable (onErstellt: (Uri) -> Unit, onGewaehlt: (Uri) -> Unit) -> Dateiwahl = { erstellt, gewaehlt ->
        rememberDateiwahl(vm.dateiname(), erstellt, gewaehlt)
    },
    modellwahl: @Composable (onGewaehlt: (List<Uri>) -> Unit) -> () -> Unit = { rememberModellwahl(it) },
    tabellenwahl: @Composable (onErstellt: (Uri) -> Unit) -> () -> Unit = { rememberTabellenwahl(vm::tabelleDateiname, it) },
    gesundheitErlaubnis: @Composable (onErgebnis: (Set<String>) -> Unit) -> () -> Unit = { rememberGesundheitErlaubnis(it) },
    gesundheitRechte: @Composable () -> () -> Boolean = { rememberGesundheitRechte() },
) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.meldungen.collect { snackbar.showSnackbar(it) } }
    // Datei, die nach der Rückfrage wiederhergestellt wird; als Text, damit sie Drehen übersteht
    var ersetzen by rememberSaveable { mutableStateOf<String?>(null) }
    var loeschen by rememberSaveable { mutableStateOf(false) }
    var modellEntfernen by rememberSaveable { mutableStateOf(false) }
    // Eigene Eingabe; bis zur ersten Eingabe zeigt das Feld das gespeicherte Ziel (schon im ersten Bild)
    var zielText by rememberSaveable { mutableStateOf<String?>(null) }
    // Ungültig ist sofort bekannt; gezeigt wird der Fehler erst nach „Fertig“ oder beim Verlassen des Feldes
    var zielUngueltig by rememberSaveable { mutableStateOf(false) }
    var zielFehler by rememberSaveable { mutableStateOf(false) }
    val dateien = dateiwahl({ vm.sicherungErstellen(it) }, { ersetzen = it.toString() })
    val tabelleAnlegen = tabellenwahl { vm.tabelleErstellen(it) }
    val modellDialog = modellwahl { vm.modellInstallieren(it) }
    val erlaubnisAnfragen = gesundheitErlaubnis { vm.gesundheitErlaubnis(it) }
    val rechteOeffnen = gesundheitRechte()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.gesundheitPruefen()
        vm.sanitasAuffrischen()
    }
    // Ohne „Fertig“ verlassen: die letzte gültige Eingabe trotzdem speichern
    val letzteEingabe by rememberUpdatedState(zielText)
    DisposableEffect(vm) { onDispose { letzteEingabe?.let(vm::tageszielSpeichern) } }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = FoodyBreiten.inhalt).fillMaxWidth().safeDrawingPadding()
                    .padding(start = FoodyAbstaende.s4, end = FoodyAbstaende.s4, top = FoodyAbstaende.s2, bottom = FoodyAbstaende.s4),
                verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s4),
            ) {
                Seitenkopf(
                    stilText("Einstellungen", sage = "Das Lager", anime = "EINSTELLUNGEN", bayrisch = "Eistellunga"),
                    onZurueck = onZurueck,
                    beschreibung = "Einstellungen",
                    // Grauen und Kreuzer: Überzeile wie im Entwurf
                    ueberzeile = stilText("", grauen = "Die Instrumente justieren", kreuzer = "Bordsysteme").ifEmpty { null },
                )
                // Milchglas: Konto zuerst; die Stile Q–V wie in den Entwürfen nach Darstellung, Tagesziel und Daten
                val kontoOben = FoodyTheme.stil.stil == FoodyStil.MILCHGLAS
                if (kontoOben) KontoAbschnitt(z.konto, System.currentTimeMillis(), onServer, vm::jetztAbgleichen, vm::trennen)
                DarstellungAbschnitt(
                    z, vm::darstellungSetzen, vm::farbweltSetzen, vm::stilSetzen, vm::stilVarianteSetzen, vm::stilAkzentSetzen,
                    vm::shamisenSetzen,
                )
                TageszielAbschnitt(
                    zielText ?: z.tagesziel?.toString().orEmpty(), zielFehler, z.sanitas, vm::sanitasSetzen,
                    onFertig = {
                        zielFehler = zielUngueltig
                        zielText?.let(vm::tageszielSpeichern)
                    },
                ) { neu ->
                    zielText = neu
                    zielUngueltig = !vm.tageszielEingabe(neu)
                    if (!zielUngueltig) zielFehler = false
                }
                ReferenzwerteAbschnitt(z.profil, vm::geschlechtSetzen, vm::altersgruppeSetzen)
                ZutatenAbschnitt(z.zutaten, z.onlineSuche, onZutaten, vm::onlineSucheSetzen)
                FotoErkennungAbschnitt(z, vm::fotoErkennungSetzen, onInstallieren = modellDialog, onEntfernen = { modellEntfernen = true })
                HealthConnectAbschnitt(z, erlaubnisAnfragen, vm::gesundheitAusschalten, rechteOeffnen, vm::gesundheitLoeschen)
                if (!kontoOben) KontoAbschnitt(z.konto, System.currentTimeMillis(), onServer, vm::jetztAbgleichen, vm::trennen)
                RezepteAbschnitt(onRezepteImport)
                VorlagenAbschnitt(z.vorlagen, vm::vorlageUmbenennen, vm::vorlageLoeschen)
                SicherungAbschnitt(z, onErstellen = dateien.erstellen, onWiederherstellen = dateien.oeffnen)
                TabelleAbschnitt(z, vm::tabelleVonSetzen, vm::tabelleBisSetzen, vm::tabelleAlles, tabelleAnlegen)
                DatenAbschnitt(z, onLoeschen = { loeschen = true }, onSuchenLeeren = vm::erfolgloseSuchenLeeren)
                HinweiseAbschnitt()
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }

    ersetzen?.let { uri ->
        FoodyFrage(
            "Alle Daten ersetzen?", "Alle Daten auf diesem Gerät werden durch den Inhalt der Datei ersetzt.", "Ersetzen",
            onJa = { ersetzen = null; vm.wiederherstellen(uri.toUri()) }, onNein = { ersetzen = null },
        )
    }
    if (modellEntfernen) {
        FoodyFrage(
            "Modell entfernen?", "Ohne Modell gibt es auf diesem Gerät keine Fotoerkennung, bis es wieder installiert ist.", "Entfernen",
            onJa = { modellEntfernen = false; vm.modellEntfernen() }, onNein = { modellEntfernen = false },
        )
    }
    if (loeschen) {
        FoodyFrage(
            "Alle Daten löschen?",
            "Alle Rezepte, Pläne, Einkaufslisten, Tagebuch, Fotos und die Angaben für die Referenzwerte auf diesem Gerät löschen? " +
                "Der Startkatalog wird neu eingespielt.",
            "Löschen",
            onJa = { loeschen = false; vm.allesLoeschen() }, onNein = { loeschen = false },
        )
    }
}
