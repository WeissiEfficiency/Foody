package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.zahlAus
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.VorausgefuelltHinweis
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.scan.ScanTexte
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.NutritionResult

/** kcal für die eingegebene Menge, so wie gespeichert (kJ nach der Energie-Regel); `null` ohne Menge > 0 oder kcal. */
internal fun vorschauKcal(e: Eingaben): Int? {
    val p = e.packung ?: return null
    val menge = zahlAus(e.pMenge)?.takeIf { it.signum() > 0 } ?: return null
    val kj = p.kjFuer(e.pKcal) ?: return null
    return NutritionResult.kcal(kj.multiply(menge).movePointLeft(2))
}

/** Markiert, solange das Feld dem Scanwert gleicht (und die Packung den Wert hatte). */
private fun wieGescannt(feld: String, scan: String) = scan.isNotEmpty() && feld.trim() == scan

/** „bitte prüfen“, solange noch ein Feld dem Scan gleicht (wie [fotoHinweis]). */
private fun scanHinweis(e: Eingaben, p: Packungswerte): Boolean = wieGescannt(e.pKcal, p.kcalText) || listOf(
    e.pEiweiss to Nutrient.PROTEIN_G, e.pKh to Nutrient.CARBS_G, e.pFett to Nutrient.FAT_G, e.pZucker to Nutrient.SUGAR_G,
).any { (feld, n) -> wieGescannt(feld, p.feldText(n)) }

/**
 * Bestätigen mit gescannter Packung (Spec 6e3, 3.): Herkunft (nur mit Werten; eine leere Packung ist noch nichts zum
 * Prüfen; „bitte prüfen“ nur, solange ein Feld markiert ist – die Quelle behält der Eintrag auch danach), Name, Menge
 * mit Einheit nach der Basis und den Größen der Packung zum Antippen (ohne Basis Chips g/ml), bei je 100 g das Gewicht eines Stücks, Werte je 100 g/ml –
 * markiert, solange sie dem Scan gleichen – und die Vorschau. Leere Felder, die nur das Produkt braucht, sagen „Zum
 * Anlegen nötig“; den Knopf zeigt Bestätigen unter der Mahlzeit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PackungEingabe(e: Eingaben, packungsMengen: List<PackungsMenge>, vm: EintragenViewModel) {
    val p = e.packung ?: return
    val farben = FoodyTheme.farben
    val einheit = packungsEinheit(e.pBasis).symbol
    if (scanHinweis(e, p)) {
        VorausgefuelltHinweis(ScanTexte.bittePruefen(p.quelle), angesagt = true)
    } else if (p.werte.isNotEmpty()) {
        Text(ScanTexte.werteAus(p.quelle), style = MaterialTheme.typography.labelLarge, color = farben.nebentext)
    }
    FoodyTextfeld("Name", e.pName, onWert = vm::pName)
    Zahlfeld("Menge", e.pMenge, einheit = einheit, onWert = vm::pMenge)
    PackungsMengen(packungsMengen, e.pMenge, packungsEinheit(e.pBasis), vm::packungsMenge)
    if (p.basis == null) {
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
        ) {
            listOf(NutrientBasis.PER_100_G, NutrientBasis.PER_100_ML).forEach { b ->
                val u = packungsEinheit(b)
                FoodyChip(u.symbol, b == e.pBasis, { vm.pBasis(b) }, beschreibung = u.gesprochen(), rolle = Role.RadioButton)
            }
        }
    }
    if (e.pBasis == NutrientBasis.PER_100_G) Zahlfeld(STUECK_FELD, e.pStueckG, einheit = "g", onWert = vm::pStueckG)
    Text("je 100 $einheit", style = MaterialTheme.typography.labelLarge, color = farben.text)
    fun ausScan(wert: String, scan: String) = ScanTexte.vorausgefuellt(p.quelle).takeIf { wieGescannt(wert, scan) }
    Zahlfeld("kcal", e.pKcal, vorausgefuellt = ausScan(e.pKcal, p.kcalText), onWert = vm::pKcal)
    @Composable
    fun Wert(name: String, wert: String, n: Nutrient, onWert: (String) -> Unit) =
        Zahlfeld(name, wert, vorausgefuellt = ausScan(wert, p.feldText(n)), hinweis = zumAnlegen(wert), onWert = onWert)
    Wert("Eiweiß (g)", e.pEiweiss, Nutrient.PROTEIN_G, vm::pEiweiss)
    Wert("Kohlenhydrate (g)", e.pKh, Nutrient.CARBS_G, vm::pKh)
    Wert("Fett (g)", e.pFett, Nutrient.FAT_G, vm::pFett)
    Wert("Zucker (g)", e.pZucker, Nutrient.SUGAR_G, vm::pZucker)
    WerteHinweis(e)
    vorschauKcal(e)?.let {
        Text("= ${ganzzahlDeutsch(it)} kcal", style = MaterialTheme.typography.titleMedium, color = farben.primaer)
    }
}

/** Gewicht eines Stücks fürs Produkt; das nächste Mal startet es dann mit „1 Stück“. */
internal const val STUECK_FELD = "1 Stück = … g (optional)"
