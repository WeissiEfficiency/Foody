package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.sage.SageKnopf
import de.foody.core.designsystem.stil.stilKnopf
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyMasse

/** Primär (gefüllt), Umriss (sekundäre Aktion) oder Text (Link-artig). */
enum class KnopfArt { PRIMAER, UMRISS, TEXT }

/**
 * Knopf mit mindestens 48 dp Höhe; langer Text bricht um, statt abgeschnitten zu werden. [kompakt]: weniger Innenabstand
 * (mehrere Knöpfe nebeneinander). In der
 * Düsteren Sage (Immersiv) eckig mit Rahmen und Goldschimmer ([SageKnopf]), in den Stilen R–V (Immersiv) der Knopf
 * des Stils ([StilKnopf]).
 */
@Composable
fun FoodyKnopf(
    text: String,
    onKlick: () -> Unit,
    modifier: Modifier = Modifier,
    art: KnopfArt = KnopfArt.PRIMAER,
    aktiv: Boolean = true,
    kompakt: Boolean = false,
) {
    if (FoodyTheme.stil.immersiv(FoodyStil.SAGE)) {
        SageKnopf(text, onKlick, modifier, art, aktiv)
        return
    }
    if (stilKnopf(text, onKlick, modifier, art, aktiv)) return
    val m = modifier.heightIn(min = FoodyMasse.tippflaeche)
    val farben = FoodyTheme.farben
    val innen = if (kompakt) PaddingValues(horizontal = FoodyAbstaende.s2, vertical = FoodyAbstaende.s2) else ButtonDefaults.ContentPadding
    when (art) {
        KnopfArt.PRIMAER -> Button(
            onClick = onKlick,
            modifier = m,
            enabled = aktiv,
            shape = FoodyTheme.formen.knopf,
            colors = ButtonDefaults.buttonColors(containerColor = farben.primaer, contentColor = farben.aufPrimaer),
            contentPadding = innen,
        ) { Text(text) }
        KnopfArt.UMRISS -> OutlinedButton(
            onClick = onKlick,
            modifier = m,
            enabled = aktiv,
            shape = FoodyTheme.formen.knopf,
            border = BorderStroke(1.dp, farben.primaer),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = farben.primaer),
            contentPadding = innen,
        ) { Text(text) }
        KnopfArt.TEXT -> TextButton(
            onClick = onKlick,
            modifier = m,
            enabled = aktiv,
            colors = ButtonDefaults.textButtonColors(contentColor = farben.primaer),
            contentPadding = if (kompakt) innen else ButtonDefaults.TextButtonContentPadding,
        ) { Text(text) }
    }
}
