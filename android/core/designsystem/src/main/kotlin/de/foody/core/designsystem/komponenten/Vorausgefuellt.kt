package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.token.FoodyAbstaende

/** Test-Tag des Symbols in einem vorausgefüllten Feld. */
const val VORAUSGEFUELLT_SYMBOL = "vorausgefuellt-symbol"

/**
 * Farben eines Textfelds, das ein Scan oder Foto vorausgefüllt hat: [an] → Rahmen und Beschriftung in der Akzentfarbe,
 * bis der Nutzer das Feld ändert; sonst die üblichen Farben. Dazu gehört immer das [VorausgefuelltSymbol]
 * ([FoodyTextfeld] setzt beides).
 */
@Composable
internal fun vorausgefuelltFarben(an: Boolean): TextFieldColors {
    if (!an) return OutlinedTextFieldDefaults.colors()
    val akzent = FoodyTheme.farben.primaer
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = akzent,
        unfocusedBorderColor = akzent,
        focusedLabelColor = akzent,
        unfocusedLabelColor = akzent,
    )
}

/**
 * Funkeln am Ende eines vorausgefüllten Felds. [beschreibung] ist dort die Herkunft: TalkBack liest sie mit dem Feld,
 * das Symbol ist kein eigener Halt. In der Legende `null`, der Text daneben sagt es schon.
 */
@Composable
internal fun VorausgefuelltSymbol(modifier: Modifier = Modifier, beschreibung: String? = null) {
    Icon(Icons.Outlined.AutoAwesome, contentDescription = beschreibung, modifier = modifier.size(18.dp), tint = FoodyTheme.farben.primaer)
}

/**
 * Zeile über vorausgefüllten Feldern („Werte aus dem Foto – bitte prüfen“) mit dem Symbol, das diese Felder tragen; nur
 * zeigen, solange es eines gibt. [angesagt]: TalkBack liest sie von selbst vor, sobald sie erscheint ([meldung]).
 */
@Composable
fun VorausgefuelltHinweis(text: String, modifier: Modifier = Modifier, angesagt: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        VorausgefuelltSymbol()
        // Die Meldung gehört an den Text: Von dort kommt das Ereignis, wenn er sich ändert
        Text(
            text, if (angesagt) Modifier.meldung() else Modifier,
            style = MaterialTheme.typography.labelLarge, color = FoodyTheme.farben.primaer,
        )
    }
}
