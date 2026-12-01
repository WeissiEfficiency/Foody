package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme

/** Ein Kapitel der [Kapitelmarke]: Wort des Stils; [beschreibung] liest TalkBack, wenn das Wort anders lautet („Heid“). */
data class Kapitel(val text: String, val beschreibung: String? = null)

/**
 * Die Zeile oben über den vier Hauptseiten (ADR 0023): links die Kapitel als Reiter (antippen blättert dorthin), rechts
 * „Eintragen“ und das Zahnrad. Ersetzt die Leiste unten; passen die Kapitel nicht in die Breite (große Schrift), lassen
 * sie sich seitlich schieben, statt die Knöpfe zu verdrängen.
 */
@Composable
fun Kapitelmarke(
    kapitel: List<Kapitel>,
    aktiv: Int,
    onKapitel: (Int) -> Unit,
    onEintragen: () -> Unit,
    onEinstellungen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 8.dp, end = 4.dp)
            .testTag(KAPITELMARKE_TAG),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            kapitel.forEachIndexed { i, k -> Kapitelwort(k, i == aktiv) { onKapitel(i) } }
        }
        RunderKnopf(Icons.Outlined.AddCircleOutline, "Eintragen", onEintragen)
        EinstellungenKnopf(onEinstellungen)
    }
}

/** Test-Kennzeichen der [Kapitelmarke]. */
const val KAPITELMARKE_TAG = "kapitelmarke"

/** Ein Kapitelwort: das aktive fett in der Hauptfarbe mit einem kurzen Strich in der Zier des Stils darunter. */
@Composable
private fun Kapitelwort(k: Kapitel, gewaehlt: Boolean, onKlick: () -> Unit) {
    val farben = FoodyTheme.farben
    val strich = FoodyTheme.stil.zier
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .selectable(selected = gewaehlt, onClick = onKlick, role = Role.Tab)
            .then(if (k.beschreibung != null) Modifier.semantics { contentDescription = k.beschreibung } else Modifier)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            k.text,
            Modifier.drawBehind {
                if (gewaehlt) {
                    val y = size.height + 3.dp.toPx()
                    drawLine(strich, Offset(size.width * 0.15f, y), Offset(size.width * 0.85f, y), 2.dp.toPx(), StrokeCap.Round)
                }
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (gewaehlt) FontWeight.Bold else FontWeight.Medium,
            color = if (gewaehlt) farben.primaer else farben.nebentext,
            maxLines = 1,
        )
    }
}
