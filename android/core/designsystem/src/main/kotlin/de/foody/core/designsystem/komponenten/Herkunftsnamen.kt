package de.foody.core.designsystem.komponenten

import de.foody.domain.NaehrwertHerkunft

/** Anzeigename der Herkunft von Nährwerten („BLS“, „Open Food Facts“). Gespeichert wird der Enum-Name. */
fun NaehrwertHerkunft.anzeigename(): String = when (this) {
    NaehrwertHerkunft.EIGENE_ANGABE -> "Eigene Angabe"
    NaehrwertHerkunft.STARTDATEN -> "Startdaten"
    NaehrwertHerkunft.BLS -> "BLS"
    NaehrwertHerkunft.OPEN_FOOD_FACTS -> "Open Food Facts"
    NaehrwertHerkunft.NAEHRWERTTABELLE -> "Nährwerttabelle"
    NaehrwertHerkunft.KI_SCHAETZUNG -> "Foto-Schätzung"
    NaehrwertHerkunft.REZEPT -> "Rezept"
}
