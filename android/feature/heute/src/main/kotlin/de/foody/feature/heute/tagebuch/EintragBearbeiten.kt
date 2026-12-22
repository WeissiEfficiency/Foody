package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.zutaten.zahlAus
import de.foody.core.data.zutaten.zahlText
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Naehrwerte
import de.foody.domain.StueckWort
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TAG_KURZ = DateTimeFormatter.ofPattern("EE, d. MMMM", Locale.GERMAN)

/**
 * Ändern eines Eintrags: Portionen (Rezept) bzw. Menge (Zutat) – die Werte skaliert das Repository –, Mahlzeit und Tag;
 * bei freien Einträgen die Werte selbst, mit Menge darüber auch sie: Eine neue Menge rechnet die Felder vom zuletzt
 * getippten Stand aus um ([FreiWerteText.fuer], Regel 39). „Speichern“ nur mit gültigen Eingaben. `getippt` sagt dem
 * Repository, ob jemand Werte getippt hat (dann gelten nur sie, Regel 43) oder sie nur umgerechnet wurden.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EintragBearbeiten(
    e: TagebuchEintragEntity,
    onSpeichern: (menge: BigDecimal?, mahlzeit: Mahlzeit, tag: LocalDate, freiWerte: Naehrwerte?, getippt: Boolean) -> Unit,
    onAbbrechen: () -> Unit,
) {
    var menge by rememberSaveable { mutableStateOf(zahlText(if (e.art == TagebuchArt.REZEPT) e.portionen else e.menge)) }
    val anfang = FreiWerteText(
        e.werte().kcal?.toString().orEmpty(), zahlText(e.eiweiss), zahlText(e.kohlenhydrate), zahlText(e.fett), zahlText(e.zucker),
    )
    var werte by rememberSaveable { mutableStateOf(anfang) }
    // Stand, von dem aus eine neue Menge umrechnet: die Werte nach dem letzten Tippen und die Menge dazu
    var basis by rememberSaveable { mutableStateOf(anfang) }
    var basisMenge by rememberSaveable { mutableStateOf(menge) }
    var getippt by rememberSaveable { mutableStateOf(false) }
    var mahlzeit by rememberSaveable { mutableStateOf(e.eintragMahlzeit()) }
    var tag by rememberSaveable { mutableStateOf(e.datum) }

    val frei = e.art == TagebuchArt.FREI
    val freiMitMenge = frei && e.menge != null
    fun makroOk(t: String) = t.isBlank() || zahlAus(t)?.let { it.signum() >= 0 } == true
    val mengeOk = zahlAus(menge)?.let { it.signum() > 0 } == true
    val gueltig = if (frei) {
        (werte.kcal.trim().toIntOrNull() ?: -1) >= 0 && makroOk(werte.eiweiss) && makroOk(werte.kh) && makroOk(werte.fett) &&
            makroOk(werte.zucker) && (!freiMitMenge || mengeOk)
    } else {
        mengeOk
    }
    fun wert(neu: FreiWerteText) {
        if (neu != werte) getippt = true
        werte = neu
        basis = neu
        basisMenge = menge
    }

    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(e.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
                when (e.art) {
                    TagebuchArt.REZEPT -> Zahlfeld("Portionen", menge) { menge = it }
                    TagebuchArt.ZUTAT -> {
                        val einheit = if (e.einheit == MeasureUnit.PIECE) StueckWort.fuer(e.name).mehrzahl else e.einheit?.symbol.orEmpty()
                        Zahlfeld("Menge ($einheit)", menge) { menge = it }
                    }
                    TagebuchArt.FREI -> {
                        if (freiMitMenge) {
                            Zahlfeld("Menge (${e.einheit?.symbol ?: "g"})", menge) {
                                menge = it
                                val von = zahlAus(basisMenge)?.takeIf { v -> v.signum() > 0 }
                                val nach = zahlAus(it)?.takeIf { n -> n.signum() > 0 }
                                if (von != null && nach != null) werte = basis.fuer(von, nach)
                            }
                        }
                        Zahlfeld("kcal", werte.kcal, ganzzahlig = true) { wert(werte.copy(kcal = it)) }
                        Zahlfeld("Eiweiß (g)", werte.eiweiss) { wert(werte.copy(eiweiss = it)) }
                        Zahlfeld("Kohlenhydrate (g)", werte.kh) { wert(werte.copy(kh = it)) }
                        Zahlfeld("Fett (g)", werte.fett) { wert(werte.copy(fett = it)) }
                        Zahlfeld("Zucker (g)", werte.zucker) { wert(werte.copy(zucker = it)) }
                    }
                }
                FlowRow(
                    Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
                    verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
                ) {
                    MAHLZEITEN.forEach { m -> FoodyChip(m.anzeigename(), m == mahlzeit, { mahlzeit = m }, rolle = Role.RadioButton) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { tag = tag.minusDays(1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Einen Tag früher")
                    }
                    Text(TAG_KURZ.format(tag), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    IconButton(onClick = { tag = tag.plusDays(1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Einen Tag später")
                    }
                }
            }
        },
        confirmButton = {
            FoodyKnopf("Speichern", {
                val neu = if (frei) {
                    Tagebuch.freiWerte(werte.kcal.trim().toInt(), zahlAus(werte.eiweiss), zahlAus(werte.kh), zahlAus(werte.fett), zahlAus(werte.zucker))
                } else {
                    null
                }
                onSpeichern(if (frei && !freiMitMenge) null else zahlAus(menge), mahlzeit, tag, neu, getippt)
            }, aktiv = gueltig)
        },
        dismissButton = { FoodyKnopf("Abbrechen", onAbbrechen, art = KnopfArt.TEXT) },
    )
}

/** Werte-Felder eines freien Eintrags beim Ändern, wie getippt (Regel 39). */
internal data class FreiWerteText(val kcal: String, val eiweiss: String, val kh: String, val fett: String, val zucker: String) :
    java.io.Serializable {
    /**
     * Die Felder für eine neue Menge: jeder lesbare Wert × [nach] ÷ [von], kaufmännisch – kcal ganz, sonst aufs Zehntel;
     * Leeres und Unlesbares bleiben stehen.
     */
    fun fuer(von: BigDecimal, nach: BigDecimal): FreiWerteText {
        fun um(t: String, stellen: Int) = zahlAus(t)?.let { zahlText(it.multiply(nach).divide(von, stellen, RoundingMode.HALF_UP)) } ?: t
        return FreiWerteText(um(kcal, 0), um(eiweiss, 1), um(kh, 1), um(fett, 1), um(zucker, 1))
    }
}

/**
 * Eingabefeld für Zahlen mit Ziffern-Tastatur. [vorausgefuellt]: Herkunft eines Werts aus Scan oder Foto (Symbol und
 * Akzentfarbe, [FoodyTextfeld]); [einheit] steht hinter der Zahl; [focusRequester] erlaubt, den Fokus von außen zu setzen.
 */
@Composable
internal fun Zahlfeld(
    beschriftung: String,
    wert: String,
    ganzzahlig: Boolean = false,
    vorausgefuellt: String? = null,
    einheit: String? = null,
    focusRequester: FocusRequester? = null,
    /** Text unter dem Feld, etwa „Zum Anlegen nötig“. */
    hinweis: String? = null,
    onWert: (String) -> Unit,
) {
    FoodyTextfeld(
        beschriftung, wert,
        Modifier.fillMaxWidth().then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier),
        tastatur = if (ganzzahlig) KeyboardType.Number else KeyboardType.Decimal,
        einheit = einheit,
        hinweis = hinweis,
        vorausgefuellt = vorausgefuellt,
        onWert = onWert,
    )
}
