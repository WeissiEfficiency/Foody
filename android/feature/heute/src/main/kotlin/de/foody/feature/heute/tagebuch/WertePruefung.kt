package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.token.FoodyAbstaende

internal const val DUBLETTE_NEHMEN = "dubletteNehmen"

/**
 * Rückfrage vor dem Speichern (Regel 40, V9): Fallen die Werte von [e] auf ([werteHinweise]) und soll [fragen], fragt der
 * zurückgegebene Klick erst „[titel]“ mit den Hinweisen; „[ja]“ löst dann [aktion] aus, „Prüfen“ schließt. Sonst gleich
 * [aktion]. Die offene Frage übersteht Drehen und Prozessende; passen die Werte inzwischen (Open Food Facts kam an),
 * schließt sie.
 */
@Composable
internal fun wertePruefung(e: Eingaben, titel: String, ja: String, fragen: Boolean = true, aktion: () -> Unit): () -> Unit {
    var offen by rememberSaveable { mutableStateOf(false) }
    val hinweise = if (fragen) werteHinweise(e) else emptyList()
    LaunchedEffect(hinweise.isEmpty()) { if (hinweise.isEmpty()) offen = false }
    if (offen && hinweise.isNotEmpty()) {
        FoodyFrage(
            titel, hinweise.joinToString("\n"), ja,
            onJa = {
                offen = false
                aktion()
            },
            onNein = { offen = false }, nein = "Prüfen",
        )
    }
    return { if (hinweise.isEmpty()) aktion() else offen = true }
}

/** „Gibt es schon: Skyr natur“ mit „Nehmen“ (V9): wechselt zur vorhandenen Zutat statt ein Produkt anzulegen. */
@Composable
internal fun DubletteZeile(d: ZutatKurz, onNehmen: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        Text(
            "Gibt es schon: ${d.name}", Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.text,
        )
        FoodyKnopf("Nehmen", onNehmen, Modifier.testTag(DUBLETTE_NEHMEN).semantics { contentDescription = "${d.name} nehmen" }, art = KnopfArt.TEXT)
    }
}
