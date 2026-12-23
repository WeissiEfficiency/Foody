package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.grauen.GrauenWahlwort
import de.foody.core.designsystem.stil.sage.Sage
import de.foody.core.designsystem.stil.sage.SageText
import de.foody.core.designsystem.stil.sage.sageHell
import de.foody.core.designsystem.stil.stilChip
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyMasse

/**
 * Filter-Chip (an/aus) wie im Entwurf: gewählt in Primär gefüllt, sonst mit feinem Rahmen. Meldet „ausgewählt“ an
 * TalkBack; sichtbar 36 dp hoch, die Berührfläche darum 48 dp. In den Stilen R–V (Immersiv) gewählt wie der volle
 * Knopf des Stils, sonst wie sein Umriss ([stilChip]).
 *
 * [rolle] für TalkBack: `Role.RadioButton`, wenn aus einer Gruppe genau einer gilt (die Gruppe trägt dann
 * `Modifier.selectableGroup()`); Filter, die man einzeln an- und ausschaltet, bleiben ohne.
 */
@Composable
fun FoodyChip(
    text: String,
    ausgewaehlt: Boolean,
    onKlick: () -> Unit,
    modifier: Modifier = Modifier,
    beschreibung: String? = null,
    rolle: Role? = null,
) {
    // Grauen: ein Wahlwort mit Schwung statt eines Kastens (Plan „Zwei Gesichter“, Schritt 2)
    if (FoodyTheme.stil.immersiv(FoodyStil.GRAUEN)) {
        GrauenWahlwort(text, ausgewaehlt, onKlick, modifier, beschreibung)
        return
    }
    val farben = FoodyTheme.farben
    val druck = remember { MutableInteractionSource() }
    // Alter Geschmack, Immersiv: eckig, gewählt mit Rahmen im Akzent und leichtem Schimmer statt gefüllt
    val sage = FoodyTheme.stil.immersiv(FoodyStil.SAGE)
    val zier = FoodyTheme.stil.zier
    val eigen = stilChip(ausgewaehlt)
    Box(
        modifier.heightIn(min = FoodyMasse.tippflaeche)
            .selectable(selected = ausgewaehlt, onClick = onKlick, role = rolle, interactionSource = druck, indication = null)
            .then(if (beschreibung != null) Modifier.semantics { contentDescription = beschreibung } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val chip = if (eigen != null) {
            Modifier.heightIn(min = 36.dp).clip(eigen.form).background(eigen.flaeche).border(eigen.randBreite, eigen.rand, eigen.form)
        } else {
            Modifier
                .heightIn(min = 36.dp)
                .clip(FoodyTheme.formen.knopf)
                .background(
                    when {
                        !ausgewaehlt -> Color.Transparent
                        sage -> zier.copy(alpha = 0.16f)
                        else -> farben.primaer
                    },
                )
                .border(
                    1.dp,
                    when {
                        sage && ausgewaehlt -> zier
                        ausgewaehlt -> Color.Transparent
                        sage -> farben.lichtkante
                        else -> farben.nebentext.copy(alpha = 0.55f)
                    },
                    FoodyTheme.formen.knopf,
                )
        }
        Box(
            chip
                .indication(druck, ripple())
                .padding(horizontal = FoodyAbstaende.s4, vertical = FoodyAbstaende.s2),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = eigen?.schrift ?: if (sage) Sage.text(SageText.TEXT) else MaterialTheme.typography.labelLarge,
                color = when {
                    eigen != null -> eigen.schriftFarbe
                    sage && ausgewaehlt -> sageHell()
                    ausgewaehlt -> farben.aufPrimaer
                    else -> farben.text
                },
            )
        }
    }
}
