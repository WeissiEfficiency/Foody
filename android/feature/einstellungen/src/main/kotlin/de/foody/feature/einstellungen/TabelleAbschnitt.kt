package de.foody.feature.einstellungen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.tagebuch.naehrwerte
import de.foody.core.designsystem.komponenten.FoodyDatumWahl
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.kurz
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.domain.CsvEintrag
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.TagebuchArt
import de.foody.domain.TagebuchCsv
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Was der Abschnitt „Tagebuch als Tabelle“ zeigt: Zeitraum [von] bis [bis] (`null` = Tagebuch leer) und wie viele
 * Einträge darin stehen; [gewaehlt]: der Zeitraum ist selbst gewählt, sonst reicht er vom ersten bis zum letzten Eintrag.
 */
data class TabelleZustand(val von: LocalDate? = null, val bis: LocalDate? = null, val eintraege: Int = 0, val gewaehlt: Boolean = false)

/** Dateidialog für die Tabelle (SAF): CSV anlegen mit dem Namen aus [dateiname]; Abbrechen tut nichts. */
@Composable
fun rememberTabellenwahl(dateiname: () -> String, onErstellt: (Uri) -> Unit): () -> Unit {
    val anlegen = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(onErstellt) }
    val name by rememberUpdatedState(dateiname)
    return remember(anlegen) { { anlegen.launch(name()) } }
}

/** Tagebuch als CSV-Datei (Regel 59): Zeitraum wählen, Zahl der Einträge, speichern. Sie ersetzt die Sicherung nicht. */
@Composable
internal fun TabelleAbschnitt(
    z: EinstellungenZustand,
    onVon: (LocalDate) -> Unit,
    onBis: (LocalDate) -> Unit,
    onAlles: () -> Unit,
    onSpeichern: () -> Unit,
) = Abschnitt("Tagebuch als Tabelle") {
    val t = z.tabelle
    var vonWahl by rememberSaveable { mutableStateOf(false) }
    var bisWahl by rememberSaveable { mutableStateOf(false) }
    Klein("CSV-Datei für Excel, eine Zeile je Eintrag mit Menge und allen Nährwerten.")
    Klein("Ersetzt die Sicherung nicht: Foody kann die Tabelle nicht wieder einlesen.")
    if (t.von == null || t.bis == null) {
        Klein("Noch nichts im Tagebuch.")
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            FoodyKnopf("Von ${TAG.format(t.von)}", { vonWahl = true }, Modifier.weight(1f), art = KnopfArt.UMRISS)
            FoodyKnopf("Bis ${TAG.format(t.bis)}", { bisWahl = true }, Modifier.weight(1f), art = KnopfArt.UMRISS)
        }
        Klein(eintraegeText(t.eintraege) + if (t.gewaehlt) "" else " · das ganze Tagebuch")
        if (t.gewaehlt) FoodyKnopf("Ganzes Tagebuch", onAlles, Modifier.fillMaxWidth(), art = KnopfArt.TEXT)
        if (vonWahl) FoodyDatumWahl(t.von, onDatum = { vonWahl = false; onVon(it) }, onAbbrechen = { vonWahl = false })
        if (bisWahl) FoodyDatumWahl(t.bis, onDatum = { bisWahl = false; onBis(it) }, onAbbrechen = { bisWahl = false })
    }
    FoodyKnopf(
        if (z.laeuft == Aktion.TABELLE) "Läuft …" else "Als CSV speichern", onSpeichern, Modifier.fillMaxWidth(),
        aktiv = z.laeuft == null && t.eintraege > 0,
    )
}

private val TAG = DateTimeFormatter.ofPattern("d.M.yyyy")

/** „1 Eintrag“, „1.240 Einträge“. */
internal fun eintraegeText(n: Int): String = "${ganzzahlDeutsch(n)} ${if (n == 1) "Eintrag" else "Einträge"}"

/** Die Einträge als CSV-Text mit deutschen Überschriften („Eiweiß (g)“). */
internal fun tabelleText(eintraege: List<TagebuchEintragEntity>): String =
    TagebuchCsv.text(eintraege.map { it.alsCsvEintrag() }) { "${it.anzeigename()} (${it.einheit.kurz()})" }

/** Rezepte zählen in Portionen, alles andere in seiner Einheit; eine unbekannte Mahlzeit gilt als Snack wie im Tagebuch. */
private fun TagebuchEintragEntity.alsCsvEintrag(): CsvEintrag {
    val (wieviel, wovon) = if (art == TagebuchArt.REZEPT) portionen to portionen?.let(::portionenWort) else menge to einheit?.wort()
    return CsvEintrag(
        datum, (Mahlzeit.ausText(mahlzeit) ?: Mahlzeit.SNACK).anzeigename(), name, wieviel, wovon, naehrwerte(), herkunft?.anzeigename(), geschaetzt,
    )
}

private fun portionenWort(p: BigDecimal) = if (p.compareTo(BigDecimal.ONE) == 0) "Portion" else "Portionen"

private fun MeasureUnit.wort() = when (this) {
    MeasureUnit.PIECE -> "Stück"
    MeasureUnit.PACKAGE -> "Packung"
    else -> symbol
}
