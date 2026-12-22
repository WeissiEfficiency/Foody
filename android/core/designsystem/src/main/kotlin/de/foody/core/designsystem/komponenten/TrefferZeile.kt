package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.token.FoodyAbstaende

/**
 * Zeile einer Trefferliste, gleich im Zutatenkatalog und in der Suche beim Eintragen: [titel], rechts [wert] (etwa
 * „359 kcal“), darüber klein [ueber], darunter [neben] (meist [TrefferNebenzeile]). Ein Knopf, mindestens 56 dp hoch;
 * [rand] rückt den Inhalt ein. In den ruhenden Stilen steht stattdessen [WahlZeile] ([zeilenImStil]).
 */
@Composable
fun TrefferZeile(
    titel: String,
    wert: String?,
    onKlick: () -> Unit,
    modifier: Modifier = Modifier,
    ueber: String? = null,
    rand: Dp = 0.dp,
    neben: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onKlick).padding(horizontal = rand, vertical = 10.dp),
    ) {
        ueber?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = FoodyTheme.farben.nebentext) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(titel, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
            wert?.let {
                Text(it, Modifier.padding(start = FoodyAbstaende.s2), style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.text)
            }
        }
        neben?.invoke()
    }
}

/** Zweite Zeile unter einem Treffer („Zutat · je 100 g“). */
@Composable
fun TrefferNebenzeile(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.nebentext)
}

/** Feine Linie zwischen zwei Treffern, mit [rand] eingerückt. */
@Composable
fun TrefferLinie(rand: Dp = 0.dp) {
    HorizontalDivider(Modifier.padding(horizontal = rand), color = FoodyTheme.farben.nebentext.copy(alpha = 0.2f))
}
