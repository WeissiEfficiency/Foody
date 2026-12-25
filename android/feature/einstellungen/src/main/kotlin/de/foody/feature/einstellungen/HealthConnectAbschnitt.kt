package de.foody.feature.einstellungen

import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.Seitenkopf
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.core.gesundheit.ERLAUBNISSE
import de.foody.core.gesundheit.GesundheitStatus
import de.foody.core.healthconnect.erlaubnisVertrag
import de.foody.core.healthconnect.erlaubnisseOeffnen

/** Texte des Abschnitts „Health Connect“ (ADR 0028). */
object HealthConnect {
    const val SCHALTER = "Ernährung nach Health Connect schreiben"
    const val NUR_EIN_GERAET = "Nur auf einem Gerät einschalten, meist dem Handy. Einträge vom Tablet kommen über den Sync mit."
    const val OHNE_ERLAUBNIS = "Ohne Erlaubnis schreibt Foody nichts nach Health Connect"
    const val ERLAUBNIS_OEFFNEN = "Erlaubnis in Health Connect öffnen"
    const val LOESCHEN = "Foody-Daten aus Health Connect löschen"
    const val NICHT_VERFUEGBAR = "Health Connect ist auf diesem Gerät nicht verfügbar. Foody schreibt deshalb nichts dorthin."
    const val NICHT_ZU_OEFFNEN = "Health Connect lässt sich nicht öffnen. Öffne es über die Systemeinstellungen."
}

/** Erlaubnis-Anfrage von Health Connect (`PermissionController`); [onErgebnis] bekommt die erteilten Erlaubnisse. */
@Composable
fun rememberGesundheitErlaubnis(onErgebnis: (Set<String>) -> Unit): () -> Unit {
    val anfrage = rememberLauncherForActivityResult(erlaubnisVertrag(), onErgebnis)
    return remember(anfrage) { { anfrage.launch(ERLAUBNISSE) } }
}

/** Öffnet die Rechteverwaltung von Health Connect für Foody; `false`, wenn sich nichts öffnen ließ. */
@Composable
fun rememberGesundheitRechte(): () -> Boolean {
    val kontext = LocalContext.current
    return remember(kontext) { { erlaubnisseOeffnen(kontext) } }
}

/**
 * Health Connect: Schalter „Ernährung nach Health Connect schreiben“ (nur dieses Gerät), Statuszeile, kurze Erklärung
 * und „Foody-Daten aus Health Connect löschen“ (mit Rückfrage). Einschalten fragt erst die Erlaubnis an ([onEinschalten]);
 * abgelehnt oder später entzogen stehen darunter der Hinweis und der Weg zu Health Connect ([onRechte]; `false`: ließ
 * sich nicht öffnen, dann eine Meldung). Ohne Health Connect nur ein Hinweis, bei eingeschaltetem Schalter auch dieser,
 * damit er sich ausschalten lässt.
 */
@Composable
internal fun HealthConnectAbschnitt(
    z: EinstellungenZustand,
    onEinschalten: () -> Unit,
    onAusschalten: () -> Unit,
    onRechte: () -> Boolean,
    onLoeschen: () -> Unit,
) = Abschnitt("Health Connect") {
    val status = z.gesundheit
    if (status is GesundheitStatus.NichtVerfuegbar) {
        Klein(HealthConnect.NICHT_VERFUEGBAR)
        // Vorher eingeschaltet: Ausschalten muss auch ohne Health Connect gehen
        if (status.an) Schalter(HealthConnect.SCHALTER, HealthConnect.NUR_EIN_GERAET, true) { if (!it) onAusschalten() }
        return@Abschnitt
    }
    var loeschen by rememberSaveable { mutableStateOf(false) }
    var nichtGeoeffnet by rememberSaveable { mutableStateOf(false) }
    val an = z.gesundheit != GesundheitStatus.Aus
    Schalter(HealthConnect.SCHALTER, HealthConnect.NUR_EIN_GERAET, an) { if (it) onEinschalten() else onAusschalten() }
    Satz(z.gesundheitText, if (z.gesundheit is GesundheitStatus.Fehler) MaterialTheme.colorScheme.error else FoodyTheme.farben.text)
    if (z.gesundheitAbgelehnt || z.gesundheit == GesundheitStatus.ErlaubnisFehlt) {
        Klein(HealthConnect.OHNE_ERLAUBNIS)
        FoodyKnopf(HealthConnect.ERLAUBNIS_OEFFNEN, { nichtGeoeffnet = !onRechte() }, Modifier.fillMaxWidth(), art = KnopfArt.UMRISS)
        if (nichtGeoeffnet) Satz(HealthConnect.NICHT_ZU_OEFFNEN, MaterialTheme.colorScheme.error)
    }
    Klein(
        "Foody schreibt je Eintrag im Tagebuch Energie und die bekannten Nährstoffe, beim Einschalten auch die letzten " +
            "30 Tage. Änderungen an Tagen, die älter als 30 Tage sind, zieht Foody dort nicht mehr nach. „mind.“ und " +
            "„geschätzt“ kann Health Connect nicht zeigen, sie gehen dort verloren.",
    )
    Klein(
        "Als Uhrzeit stehen feste Mahlzeitzeiten: Frühstück 8:00, Mittagessen 12:30, Snack 15:30, Abendessen 19:00. " +
            "Was du heute früher einträgst, steht dort bis dahin mit der aktuellen Uhrzeit. Einträge für morgen " +
            "erscheinen erst nach ihrer Uhrzeit.",
    )
    Klein("Foody liest nichts aus Health Connect.")
    FoodyKnopf(HealthConnect.LOESCHEN, { loeschen = true }, Modifier.fillMaxWidth(), art = KnopfArt.UMRISS)
    if (loeschen) {
        FoodyFrage(
            "Foody-Daten löschen?",
            "Alle Ernährungsdaten, die Foody nach Health Connect geschrieben hat, werden dort gelöscht. Das Tagebuch bleibt. " +
                "Solange der Schalter an ist, schreibt Foody geänderte Tage wieder.",
            "Löschen",
            onJa = { loeschen = false; onLoeschen() }, onNein = { loeschen = false },
        )
    }
}

/**
 * Datenschutz zu Health Connect: Health Connect öffnet sie über „Datenschutzerklärung“ bei Foodys Erlaubnis
 * (`VIEW_PERMISSION_USAGE`, ADR 0028); was Foody schreibt, was nicht, und wie man es abschaltet.
 */
@Composable
fun HealthConnectDatenschutzRoute(onZurueck: () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = FoodyBreiten.inhalt).fillMaxWidth().safeDrawingPadding()
                .padding(start = FoodyAbstaende.s4, end = FoodyAbstaende.s4, top = FoodyAbstaende.s2, bottom = FoodyAbstaende.s4),
            verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s4),
        ) {
            Seitenkopf("Health Connect", onZurueck = onZurueck, beschreibung = "Health Connect und Datenschutz")
            Abschnitt("Datenschutz") {
                Satz("Foody schreibt nur Ernährung nach Health Connect und liest dort nichts.")
                Klein(
                    "Geschrieben wird je Eintrag im Tagebuch: Name, Mahlzeit, Energie und die bekannten Nährstoffe, mit einer " +
                        "festen Uhrzeit je Mahlzeit. Andere Daten aus Foody und andere Daten in Health Connect bleiben unberührt.",
                )
                Klein(
                    "Die Daten bleiben auf dem Gerät. Foody überträgt aus Health Connect nichts an seinen Server; Apps, denen du " +
                        "in Health Connect das Lesen erlaubst, sehen die Ernährung.",
                )
                Klein(
                    "Abschalten unter Einstellungen › Health Connect. Dort löscht „Foody-Daten aus Health Connect löschen“ alles, " +
                        "was Foody geschrieben hat; die Erlaubnis lässt sich in Health Connect entziehen.",
                )
            }
        }
    }
}
