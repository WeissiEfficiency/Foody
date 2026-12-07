package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.foody.core.data.zutaten.zahlAus
import de.foody.core.data.zutaten.zahlText
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.vorausgefuelltFarben
import de.foody.core.designsystem.stil.stilText
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.erkennung.ErkennungTexte
import de.foody.domain.BlsTreffer
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutritionResult

// Teile der Seite Eintragen, die Erfassen und Bestätigen nutzen

/** Titel von Eintragen im Stil („Mahl eintragen“, „Eintragen!“ …). */
@Composable
internal fun eintragenTitel() = stilText("Eintragen", sage = "Mahl eintragen", anime = "Eintragen!", bayrisch = "Eitragn", grauen = "Notieren")

/** Die eine Suche in Erfassen über Rezepte, Zutaten und den BLS. */
@Composable
internal fun Suche(text: String, onText: (String) -> Unit) {
    FoodyTextfeld("Rezept oder Zutat suchen", text, onWert = onText)
}

/** Portionen des gewählten Rezepts: − / Feld / + in Schritten von 0,5. */
@Composable
internal fun PortionenZeile(e: Eingaben, vm: EintragenViewModel) {
    // Zeichen in der Textfarbe: Auf den dunklen Seiten der Stile wären sie sonst schwarz
    val farbe = FoodyTheme.farben.text
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vm.portionenSchritt(mehr = false) }) { Icon(Icons.Outlined.Remove, contentDescription = "Weniger Portionen", tint = farbe) }
        OutlinedTextField(
            e.portionen, vm::portionen, Modifier.width(120.dp), label = { Text("Portionen") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        IconButton(onClick = { vm.portionenSchritt(mehr = true) }) { Icon(Icons.Outlined.Add, contentDescription = "Mehr Portionen", tint = farbe) }
    }
}

/**
 * Menge und Einheit einer Zutat, nur Einheiten, die sich rechnen lassen; nach „im Katalog“ (Scan) und einem BLS-Treffer
 * geht der Fokus auf die Menge. In Stück darunter das Gewicht je Stück, geschätzt, solange die Zutat keines kennt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MengeEingabe(z: EintragenZustand, vm: EintragenViewModel) {
    val e = z.eingaben
    val mengeFokus = remember { FocusRequester() }
    LaunchedEffect(vm) { vm.mengeFokus.collect { mengeFokus.requestFocus() } }
    Zahlfeld("Menge", e.menge, focusRequester = mengeFokus, onWert = vm::menge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        z.einheiten.forEach { u -> FoodyChip(u.symbol, u == e.einheit, { vm.einheit(u) }) }
    }
    if (e.einheit == MeasureUnit.PIECE) {
        Zahlfeld("1 Stück wiegt", e.stueckG, einheit = "g", onWert = vm::stueckG)
        if (z.stueckGeschaetzt) {
            Text(
                if (e.stueckG.isBlank()) {
                    "Wie viel wiegt ein Stück? Foody merkt es sich."
                } else {
                    "Geschätzt – anpassen, wenn dein Stück anders ist. Foody merkt es sich."
                },
                style = MaterialTheme.typography.bodySmall,
                color = FoodyTheme.farben.nebentext,
            )
        }
    }
}

/** Nebenzeile eines BLS-Treffers: voller Name (wenn anders), kcal je 100 g, Stückgewicht. */
internal fun blsInfo(t: BlsTreffer): String? {
    val kcal = t.lebensmittel.werte[Nutrient.ENERGY_KJ]?.let(NutritionResult::kcal)
    return listOfNotNull(
        t.lebensmittel.name.takeIf { it != t.vorschlagName },
        kcal?.let { "$it kcal je 100 g" },
        t.stueckG?.let { "Stück ≈ ${it.toPlainString()} g" },
    ).joinToString(" · ").ifEmpty { null }
}

/**
 * Die freien Felder: Name, Menge (nach einem Foto geschätzt; eine neue Menge rechnet um), Gewicht eines Stücks,
 * „für die … g“, kcal, Eiweiß, Kohlenhydrate, Fett und Zucker (nie aus dem Foto). Nach einem Foto darüber der Hinweis
 * („bitte prüfen“ bzw. „wie beim letzten Mal“); Werte aus dem Foto sind markiert, solange sie dem Vorschlag gleichen.
 * Leere Felder, die nur das Produkt braucht, sagen „Zum Anlegen nötig“.
 */
@Composable
internal fun FreieFelder(e: Eingaben, vm: EintragenViewModel) {
    e.foto?.let { stand ->
        if (fotoHinweis(e)) {
            Text(
                if (stand.ausGedaechtnis) ErkennungTexte.WIE_LETZTES_MAL else ErkennungTexte.BITTE_PRUEFEN,
                style = MaterialTheme.typography.labelLarge, color = FoodyTheme.farben.primaer,
            )
        }
    }
    val f = e.foto?.angezeigt
    val mengeGeschaetzt = wieImFoto(e.freiMenge, f?.menge)
    FoodyTextfeld("Name", e.freiName, farben = vorausgefuelltFarben(wieImFoto(e.freiName, f?.name)), onWert = vm::freiName)
    Zahlfeld(
        if (mengeGeschaetzt) "Menge (geschätzt)" else "Menge", e.freiMenge, einheit = "g", markiert = mengeGeschaetzt,
        hinweis = zumAnlegen(e.freiMenge), onWert = vm::freiMenge,
    )
    Zahlfeld(STUECK_FELD, e.freiStueckG, einheit = "g", onWert = vm::freiStueckG)
    zahlAus(e.freiMenge)?.takeIf { it.signum() > 0 }?.let {
        Text("für die ${zahlText(it)} g", style = MaterialTheme.typography.labelLarge, color = FoodyTheme.farben.text)
    }
    Zahlfeld("kcal", e.freiKcal, ganzzahlig = true, markiert = wieImFoto(e.freiKcal, f?.kcal), onWert = vm::freiKcal)
    Zahlfeld("Eiweiß (g)", e.freiEiweiss, markiert = wieImFoto(e.freiEiweiss, f?.eiweiss), hinweis = zumAnlegen(e.freiEiweiss), onWert = vm::freiEiweiss)
    Zahlfeld("Kohlenhydrate (g)", e.freiKh, markiert = wieImFoto(e.freiKh, f?.kh), hinweis = zumAnlegen(e.freiKh), onWert = vm::freiKh)
    Zahlfeld("Fett (g)", e.freiFett, markiert = wieImFoto(e.freiFett, f?.fett), hinweis = zumAnlegen(e.freiFett), onWert = vm::freiFett)
    Zahlfeld("Zucker (g)", e.freiZucker, hinweis = zumAnlegen(e.freiZucker), onWert = vm::freiZucker)
    WerteHinweis(e)
}

/** Passen die Werte nicht zusammen, ein Hinweis in der Fehlerfarbe unter den Feldern (Regel 40, [werteHinweis]). */
@Composable
internal fun WerteHinweis(e: Eingaben) {
    werteHinweis(e)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
}
