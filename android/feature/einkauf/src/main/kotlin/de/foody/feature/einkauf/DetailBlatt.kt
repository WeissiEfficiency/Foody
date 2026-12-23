package de.foody.feature.einkauf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import de.foody.core.data.einkauf.EinkaufsArtikel
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.Augenbraue
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.domain.ShoppingCatalog

/** Längster Artikelname (wie im Repository). */
private const val NAME_MAX = 60

/** Was am Namen nicht stimmt, als Hinweis unter dem Feld; `null` = gültig. */
internal fun nameFehler(name: String): String? = when {
    name.isBlank() -> "Name fehlt"
    name.trim().length > NAME_MAX -> "Höchstens $NAME_MAX Zeichen"
    else -> null
}

/**
 * Details eines Artikels: Name und Notiz ändern, Abteilung wählen; die Menge eines Plan-Artikels nur lesen (sie bestimmt
 * der Abgleich); Herkunft; „Speichern“ und „Löschen“.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailBlatt(
    a: EinkaufsArtikel,
    onSpeichern: (name: String, notiz: String, abteilung: String) -> Unit,
    onLoeschen: () -> Unit,
    onSchliessen: () -> Unit,
) {
    var name by rememberSaveable(a.id) { mutableStateOf(a.name) }
    var notiz by rememberSaveable(a.id) { mutableStateOf(a.notiz.orEmpty()) }
    var abteilung by rememberSaveable(a.id) { mutableStateOf(a.abteilung) }
    val fehler = nameFehler(name)
    BlattRahmen(
        "${a.emoji} ${a.name}", onSchliessen,
        knopf = {
            Row(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
                FoodyKnopf("Löschen", onLoeschen, Modifier.weight(1f), art = KnopfArt.UMRISS)
                FoodyKnopf("Speichern", { onSpeichern(name, notiz, abteilung) }, Modifier.weight(1f), aktiv = fehler == null)
            }
        },
    ) {
        FoodyTextfeld("Name", name, fehler = fehler) { name = it }
        FoodyTextfeld("Notiz", notiz) { notiz = it }
        if (a.plan && a.menge != null) {
            Text("Menge: ${a.menge} (aus dem Plan)", style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
        }
        a.herkunft?.let {
            Augenbraue("Herkunft")
            Text(it, style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.text)
        }
        Augenbraue("Abteilung")
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
            verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
        ) {
            ShoppingCatalog.sectionOrder.forEach { s ->
                FoodyChip(s, ausgewaehlt = s == abteilung, onKlick = { abteilung = s }, rolle = Role.RadioButton)
            }
        }
    }
}
