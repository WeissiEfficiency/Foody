package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.KnopfArt

/**
 * Knopf „Als Produkt anlegen“ in Bestätigen (Regel 37): [text] nach gleichnamiger Zutat bzw. „Angelegt“, [aktiv] mit
 * allen Pflichtfeldern und solange nicht angelegt.
 */
data class ProduktKnopf(val text: String, val aktiv: Boolean, val angelegt: Boolean)

/** Hinweis an einem leeren Feld, das nur das Produkt braucht. */
internal const val ZUM_ANLEGEN_NOETIG = "Zum Anlegen nötig"

internal const val PRODUKT_ANLEGEN = "produktAnlegen"

/**
 * „Als Produkt anlegen“, „Produkt aktualisieren“ (eine Zutat heißt schon so) oder nach dem Anlegen „✓ Angelegt“. Ohne
 * den Namen: Er steht darüber, und so passt der Text in jedem Stil in eine Zeile.
 */
internal fun produktText(vorhanden: String?, angelegt: Boolean): String = when {
    angelegt -> "✓ Angelegt"
    vorhanden != null -> "Produkt aktualisieren"
    else -> "Als Produkt anlegen"
}

/** Hinweis für ein Feld, das das Produkt braucht: solange es leer ist. */
internal fun zumAnlegen(wert: String): String? = ZUM_ANLEGEN_NOETIG.takeIf { wert.isBlank() }

/** Volle Breite, Text mittig in einer Zeile, über „Eintragen“. */
@Composable
internal fun ProduktAnlegenKnopf(knopf: ProduktKnopf, onAnlegen: () -> Unit) {
    // Ohne das Häkchen, das TalkBack sonst mitliest
    val gesprochen = Modifier.semantics { if (knopf.angelegt) contentDescription = "Angelegt" }
    FoodyKnopf(knopf.text, onAnlegen, Modifier.fillMaxWidth().testTag(PRODUKT_ANLEGEN).then(gesprochen), art = KnopfArt.UMRISS, aktiv = knopf.aktiv)
}
