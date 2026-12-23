package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.foody.core.data.zutaten.zahlAus
import de.foody.core.data.zutaten.zahlText
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.OHNE_NAEHRWERTE
import de.foody.core.designsystem.komponenten.Suchfeld
import de.foody.core.designsystem.komponenten.VorausgefuelltHinweis
import de.foody.core.designsystem.stil.stilText
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.erkennung.ErkennungTexte
import de.foody.domain.BlsTreffer
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutritionResult
import de.foody.domain.StueckWort

// Teile der Seite Eintragen, die Erfassen und Bestätigen nutzen

/** Titel von Eintragen im Stil („Mahl eintragen“, „Eintragen!“ …). */
@Composable
internal fun eintragenTitel() = stilText("Eintragen", sage = "Mahl eintragen", anime = "Eintragen!", bayrisch = "Eitragn", grauen = "Notieren")

/** Die eine Suche in Erfassen über Rezepte, Zutaten und den BLS, im selben Feld wie im Zutatenkatalog. */
@Composable
internal fun Suche(text: String, onText: (String) -> Unit, fokus: FocusRequester? = null) {
    Suchfeld(text, onText, "Rezept oder Zutat suchen", if (fokus != null) Modifier.focusRequester(fokus) else Modifier)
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
 * Menge und Einheit einer Zutat, nur Einheiten, die sich rechnen lassen; vorbelegt (Regel 47), darum ohne Fokus.
 * Darunter bekannte Packungsgrößen und in Stück das Gewicht je Stück, geschätzt, solange die Zutat keines kennt. Ein
 * Stück heißt bei Brot „Scheibe“, bei Joghurt „Becher“ (Regel 57).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MengeEingabe(z: EintragenZustand, vm: EintragenViewModel) {
    val e = z.eingaben
    val stueck = StueckWort.fuer(z.auswahlName.orEmpty())
    Zahlfeld("Menge", e.menge, onWert = vm::menge)
    FlowRow(
        Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
    ) {
        z.einheiten.forEach { u ->
            val text = if (u == MeasureUnit.PIECE) stueck.einzahl else u.symbol
            FoodyChip(text, u == e.einheit, { vm.einheit(u) }, beschreibung = u.gesprochen(), rolle = Role.RadioButton)
        }
    }
    PackungsMengen(z.packungsMengen, e.menge, e.einheit, vm::packungsMenge)
    if (e.einheit == MeasureUnit.PIECE) {
        Zahlfeld("1 ${stueck.einzahl} wiegt", e.stueckG, einheit = "g", onWert = vm::stueckG)
        if (z.stueckGeschaetzt) {
            Text(
                if (e.stueckG.isBlank()) {
                    "Wie viel Gramm sind das? Foody merkt es sich."
                } else {
                    "Geschätzt – anpassen, wenn es bei dir anders ist. Foody merkt es sich."
                },
                style = MaterialTheme.typography.bodySmall,
                color = FoodyTheme.farben.nebentext,
            )
        }
    }
}

/** Knöpfe mit Packungsgrößen („½ Packung · 225 g“); gewählt ist, was gerade als Menge dasteht. Ohne Größen nichts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PackungsMengen(mengen: List<PackungsMenge>, menge: String, einheit: MeasureUnit, onWahl: (PackungsMenge) -> Unit) {
    if (mengen.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        mengen.forEach { p -> FoodyChip(p.text, einheit == p.einheit && menge.trim() == zahlText(p.menge), { onWahl(p) }, rolle = Role.Button) }
    }
}

/** Einheit ausgeschrieben für TalkBack, das „EL“ sonst buchstabiert; `null` = der sichtbare Text genügt. */
internal fun MeasureUnit.gesprochen(): String? = when (this) {
    MeasureUnit.GRAM -> "Gramm"
    MeasureUnit.KILOGRAM -> "Kilogramm"
    MeasureUnit.MILLILITER -> "Milliliter"
    MeasureUnit.LITER -> "Liter"
    MeasureUnit.TABLESPOON -> "Esslöffel"
    MeasureUnit.TEASPOON -> "Teelöffel"
    else -> null
}

/** Nebenzeile eines BLS-Treffers: Quelle, voller Name (wenn anders), „je 100 g“ zur kcal-Zahl rechts, Stückgewicht. */
internal fun blsInfo(t: BlsTreffer): String = listOfNotNull(
    "BLS",
    t.lebensmittel.name.takeIf { it != t.vorschlagName },
    if (blsKcal(t) != null) "je 100 g" else OHNE_NAEHRWERTE,
    t.stueckG?.let { "Stück ≈ ${it.toPlainString()} g" },
).joinToString(" · ")

/** kcal eines BLS-Treffers je 100 g. */
internal fun blsKcal(t: BlsTreffer): Int? = t.lebensmittel.werte[Nutrient.ENERGY_KJ]?.let(NutritionResult::kcal)

/**
 * Die freien Felder: Name, Menge (nach einem Foto „geschätzt“, außer sie ist vom letzten Mal gemerkt; eine neue Menge
 * rechnet um), Gewicht eines Stücks, „für die … g“, kcal, Eiweiß, Kohlenhydrate, Fett und Zucker (nie aus dem Foto).
 * Nach einem Foto darüber der Hinweis („bitte prüfen“ bzw. „wie beim letzten Mal“); Werte aus dem Foto sind markiert,
 * solange sie dem Vorschlag gleichen. Leere Felder, die nur das Produkt braucht, sagen „Zum Anlegen nötig“.
 */
@Composable
internal fun FreieFelder(e: Eingaben, vm: EintragenViewModel) {
    e.foto?.let { stand ->
        if (fotoHinweis(e)) {
            VorausgefuelltHinweis(if (stand.ausGedaechtnis) ErkennungTexte.WIE_LETZTES_MAL else ErkennungTexte.BITTE_PRUEFEN, angesagt = true)
        }
    }
    val f = e.foto?.angezeigt
    // Herkunft für Felder, die noch dem Vorschlag gleichen; sonst null
    val gemerkt = e.foto?.ausGedaechtnis == true
    val herkunft = if (gemerkt) ErkennungTexte.FELD_WIE_LETZTES_MAL else ErkennungTexte.FELD_GESCHAETZT
    fun ausFoto(wert: String, foto: String?) = herkunft.takeIf { wieImFoto(wert, foto) }
    val menge = ausFoto(e.freiMenge, f?.menge)
    FoodyTextfeld("Name", e.freiName, vorausgefuellt = ausFoto(e.freiName, f?.name), onWert = vm::freiName)
    Zahlfeld(
        if (menge != null && !gemerkt) "Menge (geschätzt)" else "Menge", e.freiMenge, einheit = "g", vorausgefuellt = menge,
        hinweis = if (menge != null && !gemerkt) ErkennungTexte.GEWOGEN else zumAnlegen(e.freiMenge), onWert = vm::freiMenge,
    )
    Zahlfeld(STUECK_FELD, e.freiStueckG, einheit = "g", onWert = vm::freiStueckG)
    zahlAus(e.freiMenge)?.takeIf { it.signum() > 0 }?.let {
        Text("für die ${zahlText(it)} g", style = MaterialTheme.typography.labelLarge, color = FoodyTheme.farben.text)
    }
    Zahlfeld("kcal", e.freiKcal, ganzzahlig = true, vorausgefuellt = ausFoto(e.freiKcal, f?.kcal), onWert = vm::freiKcal)
    Zahlfeld("Eiweiß (g)", e.freiEiweiss, vorausgefuellt = ausFoto(e.freiEiweiss, f?.eiweiss), hinweis = zumAnlegen(e.freiEiweiss), onWert = vm::freiEiweiss)
    Zahlfeld("Kohlenhydrate (g)", e.freiKh, vorausgefuellt = ausFoto(e.freiKh, f?.kh), hinweis = zumAnlegen(e.freiKh), onWert = vm::freiKh)
    Zahlfeld("Fett (g)", e.freiFett, vorausgefuellt = ausFoto(e.freiFett, f?.fett), hinweis = zumAnlegen(e.freiFett), onWert = vm::freiFett)
    Zahlfeld("Zucker (g)", e.freiZucker, hinweis = zumAnlegen(e.freiZucker), onWert = vm::freiZucker)
    WerteHinweis(e)
}

/** Passen die Werte nicht zusammen, je Auffälligkeit eine Zeile in der Fehlerfarbe unter den Feldern (Regel 40, [werteHinweise]). */
@Composable
internal fun WerteHinweis(e: Eingaben) {
    werteHinweise(e).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
}
