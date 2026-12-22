package de.foody.feature.einstellungen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.domain.Altersgruppe
import de.foody.domain.Geschlecht
import de.foody.domain.Profil

/** Texte des Abschnitts „Für die Referenzwerte (DGE)“ (ADR 0029). */
internal object Referenzwerte {
    const val TITEL = "Für die Referenzwerte (DGE)"
    const val GESCHLECHT = "Geschlecht"
    const val ALTER = "Alter"
    const val KEINE_ANGABE = "Keine Angabe"
    const val HINWEIS = "Wird mit dem anderen Gerät abgeglichen. Ohne Angabe zeigt der Wochenüberblick nur Mengen."

    /** Geschlecht zur Wahl, „Keine Angabe“ zuerst. */
    val geschlechter: List<Pair<Geschlecht?, String>> = listOf(null to KEINE_ANGABE, Geschlecht.MANN to "Mann", Geschlecht.FRAU to "Frau")

    /** Die Altersgruppen der DGE für Erwachsene. */
    fun text(a: Altersgruppe): String = when (a) {
        Altersgruppe.AB_19 -> "19–24"
        Altersgruppe.AB_25 -> "25–50"
        Altersgruppe.AB_51 -> "51–64"
        Altersgruppe.AB_65 -> "ab 65"
    }
}

/**
 * Profil für die Referenzwerte unter dem Tagesziel: Geschlecht und Altersgruppe als Chips wie der Modus der
 * Darstellung; jede Wahl wird sofort gespeichert und mit dem anderen Gerät abgeglichen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReferenzwerteAbschnitt(profil: Profil, onGeschlecht: (Geschlecht?) -> Unit, onAltersgruppe: (Altersgruppe) -> Unit) =
    Abschnitt(Referenzwerte.TITEL) {
        Text(Referenzwerte.GESCHLECHT, style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            Referenzwerte.geschlechter.forEach { (g, text) ->
                FoodyChip(text, ausgewaehlt = g == profil.geschlecht, onKlick = { onGeschlecht(g) })
            }
        }
        Text(
            Referenzwerte.ALTER, style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text,
            modifier = Modifier.padding(top = FoodyAbstaende.s1),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            Altersgruppe.entries.forEach { a ->
                FoodyChip(Referenzwerte.text(a), ausgewaehlt = a == profil.altersgruppe, onKlick = { onAltersgruppe(a) }, beschreibung = alterBeschreibung(a))
            }
        }
        Klein(Referenzwerte.HINWEIS)
    }

/** Für TalkBack: „19 bis 24 Jahre“ statt des Gedankenstrichs. */
private fun alterBeschreibung(a: Altersgruppe): String = when (a) {
    Altersgruppe.AB_19 -> "19 bis 24 Jahre"
    Altersgruppe.AB_25 -> "25 bis 50 Jahre"
    Altersgruppe.AB_51 -> "51 bis 64 Jahre"
    Altersgruppe.AB_65 -> "ab 65 Jahren"
}
