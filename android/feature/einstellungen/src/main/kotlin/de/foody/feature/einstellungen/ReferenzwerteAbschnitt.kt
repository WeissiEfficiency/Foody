package de.foody.feature.einstellungen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.domain.Altersgruppe
import de.foody.domain.Geschlecht
import de.foody.domain.Profil

/** Texte des Abschnitts „Für die Referenzwerte (DGE)“ (ADR 0029). */
internal object ReferenzwerteTexte {
    const val TITEL = "Für die Referenzwerte (DGE)"
    const val GESCHLECHT = "Geschlecht"
    const val ALTER = "Alter"
    const val KEINE_ANGABE = "Keine Angabe"
    const val HINWEIS = "Mit Server auf beiden Geräten gleich. Nur mit Geschlecht und Alter vergleicht der Wochenüberblick mit den " +
        "Referenzwerten, sonst zeigt er nur Mengen."

    /** Geschlecht zur Wahl, „Keine Angabe“ zuerst. */
    val geschlechter: List<Pair<Geschlecht?, String>> = listOf(null to KEINE_ANGABE, Geschlecht.MANN to "Mann", Geschlecht.FRAU to "Frau")

    /** Altersgruppen der DGE für Erwachsene zur Wahl, „Keine Angabe“ zuerst. */
    val altersgruppen: List<Altersgruppe?> = listOf(null) + Altersgruppe.entries

    fun text(a: Altersgruppe?): String = when (a) {
        null -> KEINE_ANGABE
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
internal fun ReferenzwerteAbschnitt(profil: Profil, onGeschlecht: (Geschlecht?) -> Unit, onAltersgruppe: (Altersgruppe?) -> Unit) =
    Abschnitt(ReferenzwerteTexte.TITEL) {
        Text(ReferenzwerteTexte.GESCHLECHT, style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text)
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
        ) {
            ReferenzwerteTexte.geschlechter.forEach { (g, text) ->
                FoodyChip(
                    text, ausgewaehlt = g == profil.geschlecht, onKlick = { onGeschlecht(g) },
                    beschreibung = geschlechtBeschreibung(g), rolle = Role.RadioButton,
                )
            }
        }
        Text(
            ReferenzwerteTexte.ALTER, style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text,
            modifier = Modifier.padding(top = FoodyAbstaende.s1),
        )
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
        ) {
            ReferenzwerteTexte.altersgruppen.forEach { a ->
                FoodyChip(
                    ReferenzwerteTexte.text(a), ausgewaehlt = a == profil.altersgruppe, onKlick = { onAltersgruppe(a) },
                    beschreibung = alterBeschreibung(a), rolle = Role.RadioButton,
                )
            }
        }
        Klein(ReferenzwerteTexte.HINWEIS)
    }

/** Für TalkBack: „Keine Angabe“ gibt es zweimal, die Beschreibung sagt, wozu; „Mann“ und „Frau“ sprechen für sich. */
private fun geschlechtBeschreibung(g: Geschlecht?): String? = if (g == null) "Geschlecht: keine Angabe" else null

/** Für TalkBack: „19 bis 24 Jahre“ statt des Gedankenstrichs. */
private fun alterBeschreibung(a: Altersgruppe?): String = when (a) {
    null -> "Alter: keine Angabe"
    Altersgruppe.AB_19 -> "19 bis 24 Jahre"
    Altersgruppe.AB_25 -> "25 bis 50 Jahre"
    Altersgruppe.AB_51 -> "51 bis 64 Jahre"
    Altersgruppe.AB_65 -> "ab 65 Jahren"
}
