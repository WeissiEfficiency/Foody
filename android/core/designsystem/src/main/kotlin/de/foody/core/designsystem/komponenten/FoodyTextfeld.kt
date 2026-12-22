package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType

/**
 * Eingabefeld mit [beschriftung]; mehrzeilig ([einzeilig] `false`) mindestens drei Zeilen hoch. [fehler] steht als
 * Hinweis darunter, sonst [hinweis]; [einheit] steht hinter dem Wert. Mit [onFertig] trägt die Tastatur „Fertig“ und
 * meldet es; [satzanfangGross] schreibt den ersten Buchstaben groß.
 *
 * [vorausgefuellt] nennt die Herkunft, solange der Wert aus einem Scan oder Foto stammt („geschätzt aus dem Foto, bitte
 * prüfen“): Das Feld trägt dann Akzentfarbe und [VorausgefuelltSymbol], TalkBack liest den Text als Zustand. Ein [fehler]
 * geht vor.
 */
// Standard volle Breite statt `Modifier`: Fast alle Felder stehen allein in ihrer Zeile (16 von 19 Aufrufen ohne modifier)
@Suppress("ModifierParameter")
@Composable
fun FoodyTextfeld(
    beschriftung: String,
    wert: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    tastatur: KeyboardType = KeyboardType.Text,
    einzeilig: Boolean = true,
    fehler: String? = null,
    onFertig: (() -> Unit)? = null,
    satzanfangGross: Boolean = false,
    einheit: String? = null,
    hinweis: String? = null,
    vorausgefuellt: String? = null,
    onWert: (String) -> Unit,
) {
    val herkunft = vorausgefuellt.takeIf { fehler == null }
    OutlinedTextField(
        wert, onWert, modifier.semantics { if (herkunft != null) stateDescription = herkunft },
        label = { Text(beschriftung) },
        singleLine = einzeilig,
        minLines = if (einzeilig) 1 else 3,
        isError = fehler != null,
        supportingText = (fehler ?: hinweis)?.let { { Text(it) } },
        suffix = einheit?.let { { Text(it) } },
        trailingIcon = herkunft?.let { { VorausgefuelltSymbol(Modifier.testTag(VORAUSGEFUELLT_SYMBOL)) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = tastatur,
            imeAction = if (onFertig != null) ImeAction.Done else ImeAction.Default,
            capitalization = if (satzanfangGross) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
        keyboardActions = KeyboardActions(onDone = onFertig?.let { { it() } }),
        colors = vorausgefuelltFarben(herkunft != null),
    )
}
